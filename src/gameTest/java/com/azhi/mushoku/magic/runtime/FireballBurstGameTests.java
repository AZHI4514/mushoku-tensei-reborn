package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FireballBurstGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 3);

    private static class Scene implements AutoCloseable {
        final GameTestHelper h;
        final ServerPlayer caster, observer;
        final List<FireballBurst> messages = new ArrayList<>();

        Scene(GameTestHelper h) {
            this.h = h;
            var level = h.getLevel();
            caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SkyCaster"));
            SpellTestContent.prepareCaster(caster);
            var eye = Vec3.atBottomCenterOf(h.absolutePos(FEET.above(2)));
            caster.setPos(eye.add(0, -caster.getEyeHeight(), 0));
            observer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SkyObserver"));
            observer.connection = new ServerGamePacketListenerImpl(level.getServer(),
                    observer.connection.getConnection(), observer, CommonListenerCookie.createInitial(observer.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof FireballBurst burst) messages.add(burst);
                }
            };
            observer.setPos(eye.add(4, 0, 0));
            level.addNewPlayer(observer);
        }

        FireballEntity launch(float pitch) {
            caster.setYRot(137);
            caster.setXRot(pitch);
            h.assertTrue(FireballEntity.launch(caster), "Fireball launch failed");
            return h.getLevel().getEntitiesOfClass(FireballEntity.class, caster.getBoundingBox().inflate(3),
                    b -> b.getOwner() == caster).getFirst();
        }

        void teach() {
            var catalog = SpellData.catalog();
            caster.setData(PlayerSpells.KNOWN, PlayerSpells.current(caster).grant(catalog.find(Spell.FIREBALL), catalog));
            PlayerMana.set(caster, 12);
            caster.setYRot(0);
            caster.setXRot(0);
        }

        void begin(SpellMode mode) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            try {
                var packet = new ChantPackets.Start(mode);
                ChantPackets.Start.CODEC.encode(buf, packet);
                var received = ChantPackets.Start.CODEC.decode(buf);
                h.assertTrue(received.equals(packet) && !buf.isReadable(), "Wrong spell mode in transit");
                PlayerChants.start(caster, received.mode());
            } finally { buf.release(); }
        }

        FireballEntity cast(SpellMode mode) {
            begin(mode);
            h.assertTrue(PlayerChants.active(caster), "Failed to start " + mode);
            for (int i = 0; i < 100; i++) {
                if (i == 50) begin(mode.alternate()); // Another start must not mutate a live session.
                PlayerChants.tick(new PlayerTickEvent.Post(caster));
            }
            var shots = h.getLevel().getEntitiesOfClass(FireballEntity.class, caster.getBoundingBox().inflate(3),
                    b -> b.getOwner() == caster);
            h.assertTrue(shots.size() == 1, "Expected exactly one " + mode + " shot");
            return shots.getFirst();
        }

        void fly(FireballEntity shot, int ticks) {
            for (int i = 0; i < ticks && !shot.isRemoved(); i++) h.getLevel().tickNonPassenger(shot);
        }

        @Override public void close() {
            h.getLevel().removePlayerImmediately(observer, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void selectedFireworksAreHarmlessAndNextAttackStillIgnites(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            scene.teach();
            var target = h.spawn(EntityType.VILLAGER, FEET.above(2).south(4));
            var display = scene.cast(SpellMode.FIREWORKS);
            // Start the next attack while the display projectile is still in flight.
            scene.begin(SpellMode.ATTACK);
            scene.fly(display, 8);
            h.assertTrue(target.getHealth() == target.getMaxHealth() && !target.isOnFire(),
                    "Fireworks damaged or ignited the target");
            h.assertTrue(display.isRemoved() && scene.messages.size() == 1
                    && scene.messages.getFirst().id().equals(display.getUUID())
                    && scene.messages.getFirst().centre().distanceTo(target.position()) < 1,
                    "Display shot did not burst once on the near side of the target");
            PlayerChants.interrupt(scene.caster, false);
            var attack = scene.cast(SpellMode.ATTACK);
            scene.fly(attack, 8);
            h.assertTrue(attack.impactTime() >= 0 && target.getHealth() == target.getMaxHealth() - 6
                    && target.getRemainingFireTicks() == 40 && scene.messages.size() == 1,
                    "Attack inherited fireworks or lost its hit");
            h.assertTrue(scene.caster.getData(PlayerMana.MANA) == 6
                    && PlayerSpells.current(scene.caster).practice(Spell.School.FIRE) == 2,
                    "Two finished shots and one cancel must spend 6 and train twice");
            attack.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void selectedFireworksRespectCoverAndWater(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            scene.teach();
            var pos = FEET.above(2).south(4);
            h.setBlock(pos, Blocks.OAK_PLANKS);
            var wood = scene.cast(SpellMode.FIREWORKS);
            scene.fly(wood, 7);
            h.assertTrue(wood.isRemoved() && scene.messages.size() == 1 && h.getBlockState(pos).is(Blocks.OAK_PLANKS)
                    && Math.abs(scene.messages.getFirst().centre().z - h.absolutePos(pos).getZ() + .25) < .001,
                    "Fireworks did not burst against the intact wall");
            h.setBlock(pos, Blocks.WATER);
            var wet = scene.cast(SpellMode.FIREWORKS);
            scene.fly(wet, 7);
            h.assertTrue(wet.isRemoved() && wet.impactTime() < 0 && scene.messages.size() == 1,
                    "Water must quench even an explicit display shot");
            h.setBlock(pos, Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void fireworksCanAimOffVerticalButRejectStaleRequests(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            scene.teach();
            for (var wrong : List.of(SpellMode.DEFAULT, SpellMode.WALL, SpellMode.FORTRESS)) {
                scene.begin(wrong);
                h.assertTrue(!PlayerChants.active(scene.caster), "Fireball accepted " + wrong);
            }
            scene.caster.setXRot(-80);
            var end = scene.caster.getEyePosition().add(scene.caster.getLookAngle().normalize().scale(23.75));
            var shot = scene.cast(SpellMode.FIREWORKS);
            scene.fly(shot, 22);
            h.assertTrue(!shot.isRemoved() && scene.messages.isEmpty(), "Early display burst");
            scene.fly(shot, 1);
            h.assertTrue(shot.isRemoved() && scene.messages.size() == 1
                    && scene.messages.getFirst().centre().distanceTo(end) < .001, "Oblique display shot missed its burst");
            var catalog = SpellData.catalog();
            var book = PlayerSpells.current(scene.caster).grant(catalog.find(Spell.FORTRESS), catalog);
            scene.caster.setData(PlayerSpells.KNOWN, book.setSlot(Spell.FORTRESS, true, catalog).select(Spell.FORTRESS, catalog));
            PlayerMana.set(scene.caster, 100);
            h.assertTrue(Spell.FORTRESS.equals(PlayerSpells.current(scene.caster).selected()), "Missing fortress selection");
            scene.begin(SpellMode.FIREWORKS);
            h.assertTrue(!PlayerChants.active(scene.caster), "Stale fireworks request started a fortress");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void straightUpSendsOneBurstAtTheOriginalEndpoint(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var origin = scene.caster.getEyePosition();
            for (int cast = 0; cast < 2; cast++) {
                var shot = scene.launch(-90);
                scene.caster.setXRot(0);
                scene.fly(shot, 22);
                h.assertTrue(!shot.isRemoved() && scene.messages.size() == cast, "Premature burst");
                scene.fly(shot, 1);
                h.assertTrue(shot.isRemoved() && shot.impactTime() < 0, "Burst must not prolong the projectile");
                h.assertTrue(scene.messages.size() == cast + 1,
                        "Expected one straight-up Fireball burst, got " + (scene.messages.size() - cast));
                var burst = scene.messages.getLast();
                h.assertTrue(burst.centre().distanceTo(origin.add(0, 23.75, 0)) < .001
                        && burst.id().equals(shot.getUUID()) && burst.tick() == h.getLevel().getGameTime()
                        && burst.dimension().equals(h.getLevel().dimension().location()), "Wrong burst anchor or clock");
            }
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            try {
                FireballBurst.CODEC.encode(buf, scene.messages.getLast());
                h.assertTrue(FireballBurst.CODEC.decode(buf).equals(scene.messages.getLast()) && !buf.isReadable(),
                        "Fireball burst changed in transit");
            } finally { buf.release(); }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void obliqueShotCannotBeSteeredIntoABurst(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var shot = scene.launch(-89.9f);
            scene.caster.setXRot(-90);
            scene.fly(shot, 23);
            h.assertTrue(shot.isRemoved() && shot.impactTime() < 0 && shot.getY() > scene.caster.getEyeY() + 23,
                    "Oblique shot did not reach open sky");
            h.assertTrue(scene.messages.isEmpty(), "Oblique Fireball triggered a burst");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void upwardContactsAndWaterTakePriorityOverFireworks(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var roof = FEET.above(26);
            var eye = scene.caster.getEyePosition();
            h.assertTrue(h.absolutePos(roof).getY() - eye.y == 24, "Roof is not exactly at the endpoint");
            h.setBlock(roof, Blocks.OAK_PLANKS);
            var blocked = scene.launch(-90);
            scene.fly(blocked, 23);
            h.assertTrue(blocked.impactTime() >= 0 && h.getBlockState(roof).is(Blocks.OAK_PLANKS)
                    && scene.messages.isEmpty(), "Endpoint ceiling failed to block the burst");
            blocked.discard();
            h.setBlock(roof, Blocks.AIR);
            var target = h.spawn(EntityType.VILLAGER, FEET.above(6));
            var hit = scene.launch(-90);
            scene.fly(hit, 8);
            h.assertTrue(hit.impactTime() >= 0 && target.getHealth() == target.getMaxHealth() - 6
                    && target.getRemainingFireTicks() == 40 && scene.messages.isEmpty(), "Upward direct hit changed");
            hit.discard();
            target.discard();
            h.setBlock(FEET.above(6), Blocks.WATER);
            var wet = scene.launch(-90);
            scene.fly(wet, 8);
            h.assertTrue(wet.isRemoved() && wet.impactTime() < 0 && scene.messages.isEmpty(), "Water did not quench");
            h.setBlock(FEET.above(6), Blocks.AIR);
        }
        h.succeed();
    }
}
