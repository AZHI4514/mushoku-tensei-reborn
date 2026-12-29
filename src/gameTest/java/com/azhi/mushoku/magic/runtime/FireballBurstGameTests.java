package com.azhi.mushoku.magic.runtime;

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

        void fly(FireballEntity shot, int ticks) {
            for (int i = 0; i < ticks && !shot.isRemoved(); i++) h.getLevel().tickNonPassenger(shot);
        }

        @Override public void close() {
            h.getLevel().removePlayerImmediately(observer, Entity.RemovalReason.DISCARDED);
        }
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
