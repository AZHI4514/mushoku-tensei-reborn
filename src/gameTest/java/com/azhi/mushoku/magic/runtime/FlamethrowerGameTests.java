package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FlamethrowerGameTests {
    private static final BlockPos FEET = new BlockPos(13, 5, 4);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.FLAMETHROWER);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SprayCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static LivingEntity target(GameTestHelper h, double x, double y, double z) {
        var v = h.spawn(EntityType.VILLAGER, FEET);
        v.setNoAi(true);
        v.setNoGravity(true);
        v.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)).add(x, y, z));
        return v;
    }

    private static List<FlamethrowerEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(FlamethrowerEntity.class, p.getBoundingBox().inflate(3),
                wave -> wave.getOwner() == p);
    }

    private static FlamethrowerEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.FLAMETHROWER), p), "No Flamethrower effect");
        h.assertTrue(shots(p).size() == 1, "Expected exactly one wave");
        return shots(p).getFirst();
    }

    private static void advance(FlamethrowerEntity wave) {
        for (int tick = 0; tick < 31 && !wave.isRemoved(); tick++) wave.tick();
    }

    @GameTest(template = "gametest_exodus")
    public static void grantCancelChargeAndOneWave(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.FIREBALL));
        SpellCommands.grant(p, SpellData.catalog().find(Spell.FLAMETHROWER));
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.FLAMETHROWER.equals(PlayerSpells.current(p).selected()), "Wrong V selection");
        PlayerMana.set(p, 11);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Underpaid cast");
        PlayerMana.fill(p);
        PlayerChants.start(p);
        for (int i = 0; i < 159; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        PlayerChants.interrupt(p);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0, "Cancellation settled");
        PlayerChants.start(p);
        for (int i = 0; i < 160; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1, "Wrong cost or practice");
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Bypassed intermediate cooldown");
        shots(p).forEach(FlamethrowerEntity::discard);
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void oneHitDuringTravelAndNoTrailingDamage(GameTestHelper h) {
        var p = caster(h);
        var close = target(h, 0, 0, 3);
        var left = target(h, -5, 0, 10);
        var right = target(h, 5, 0, 10);
        var high = target(h, 0, 5.7, 14);
        var far = target(h, 0, 0, 16.1);
        var last = target(h, 0, 0, 16.6);
        var outside = target(h, 6.5, 0, 10);
        var over = target(h, 0, 6.6, 14);
        var behind = target(h, 0, 0, -2);
        var resistant = target(h, 0, 0, 7);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
        var wave = launch(h, p);
        p.setYRot(90);
        for (int tick = 1; tick <= 24; tick++) {
            wave.tick();
            h.assertTrue(!wave.isRemoved() && wave.age() == tick, "Front stopped early");
            if (tick == 5) {
                h.assertTrue(close.getHealth() == 9 && left.getHealth() == 20, "Front did not travel progressively");
                var damage = close.getLastDamageSource();
                h.assertTrue(damage != null && damage.is(DamageTypeTags.IS_FIRE) && damage.getEntity() == p
                        && damage.getDirectEntity() == wave, "Lost fire attribution");
                // Put the same UUID in the path again. Do not rely on vanilla hurt cooldown.
                close.setPos(close.position().add(0, 0, 6));
            }
            if (tick >= 5) h.assertTrue(close.getHealth() == 9, "Repeated damage on the same cast");
            close.invulnerableTime = 0;
            if (tick == 23) h.assertTrue(far.getHealth() == 20, "Arrived before 1.2 s");
        }
        for (var victim : List.of(close, left, right, high, far))
            h.assertTrue(victim.getHealth() == 9 && !victim.isOnFire(), "Wrong fire hit " + victim.position());
        for (var safe : List.of(p, last, outside, over, behind, resistant))
            h.assertTrue(safe.getHealth() == safe.getMaxHealth() && !safe.isOnFire(), "Outside flame hit " + safe.position());
        var late = target(h, 0, 0, 15.9);
        advance(wave);
        h.assertTrue(wave.isRemoved() && late.getHealth() == 20, "Fade caused damage or leaked an entity");
        p.setYRot(0);
        advance(launch(h, p));
        h.assertTrue(close.getHealth() == 0, "Another cast inherited the first hit list");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void wallsAndWaterOnlyBlockTheirOwnRays(GameTestHelper h) {
        var p = caster(h);
        var central = target(h, 0, 0, 12);
        var wet = target(h, 4, 0, 12);
        var open = target(h, -5, 0, 12);
        var near = target(h, 0, 0, 3);
        for (int y = 0; y < 4; y++) {
            h.setBlock(FEET.south(6).above(y), Blocks.OAK_PLANKS);
            h.setBlock(FEET.south(6).east(2).above(y), Blocks.WATER);
        }
        try (var probe = new FlameExplosionProbe(h)) {
            advance(launch(h, p));
            probe.expectNone("Flamethrower travel or impact");
        }
        h.assertTrue(central.getHealth() == 20, "Solid wall leaked fire");
        h.assertTrue(wet.getHealth() == 20, "Water leaked fire");
        h.assertTrue(open.getHealth() == 9 && near.getHealth() == 9, "Cover stopped the entire wave");
        for (int y = 0; y < 4; y++) {
            h.assertTrue(h.getBlockState(FEET.south(6).above(y)).is(Blocks.OAK_PLANKS), "Removed wall");
            h.assertTrue(h.getBlockState(FEET.south(6).east(2).above(y)).is(Blocks.WATER), "Removed water");
        }
        for (var pos : BlockPos.betweenClosed(FEET.west(8).below(5), FEET.east(8).above(7).south(16)))
            h.assertTrue(!h.getBlockState(pos).is(Blocks.FIRE) && !h.getBlockState(pos).is(Blocks.SOUL_FIRE), "Placed fire");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void fireHitsInsideAndBeyondWithoutBreakingTheSeal(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h);
        var inside = target(h, 0, 0, 10);
        var beyond = target(h, 0, 0, 15);
        var origin = Vec3.atBottomCenterOf(h.absolutePos(FEET.south(10)));
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                origin, level.getGameTime(), ConfinementView.Stage.SEALED, -1, 0);
        ConfinementData.publish(level, seal);
        try {
            var wave = launch(h, p);
            h.assertTrue(Double.isInfinite(wave.obstruction(beyond.getBoundingBox().getCenter())),
                    "Flamethrower visibility clipped at seal");
            advance(wave);
            h.assertTrue(inside.getHealth() == 9 && beyond.getHealth() == 9,
                    "Fire did not hit inside and beyond the seal once");
            h.assertTrue(seal.equals(ConfinementData.get(level).find(seal.id())), "Fire removed seal");
        } finally {
            ConfinementData.publish(level, seal.stage(ConfinementView.Stage.REMOVE));
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void alliesAndImmuneEntitiesDoNotShieldEnemies(GameTestHelper h) {
        var p = caster(h);
        var ally = target(h, 0, 0, 4);
        var enemy = target(h, 0, 0, 9);
        var blaze = h.spawn(EntityType.BLAZE, FEET.south(6).east());
        var stand = h.spawn(EntityType.ARMOR_STAND, FEET.south(6).west());
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("spray" + p.getId());
        try {
            board.addPlayerToTeam(p.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            h.assertTrue(p.isAlliedTo(ally) && !p.isAlliedTo(enemy) && blaze.fireImmune(), "Invalid protected targets");
            advance(launch(h, p));
            h.assertTrue(ally.getHealth() == 20 && !ally.isOnFire(), "Friendly fire from Flamethrower");
            h.assertTrue(blaze.getHealth() == blaze.getMaxHealth() && stand.getHealth() == stand.getMaxHealth()
                    && !stand.isOnFire(), "Damaged a fire-immune or decorative entity");
            h.assertTrue(enemy.getHealth() == 9, "An exempt target shielded a hostile one");
        } finally {
            board.removePlayerTeam(team);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void verticalShotAndOwnerLoss(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var above = target(h, 0, 5, 0);
        var level = target(h, 0, 0, 5);
        var wave = launch(h, p);
        p.setXRot(0);
        advance(wave);
        h.assertTrue(above.getHealth() == 9 && level.getHealth() == 20, "Vertical aim drifted");
        var cancelled = launch(h, p);
        p.discard();
        advance(cancelled);
        h.assertTrue(cancelled.isRemoved() && level.getHealth() == 20, "Orphaned shot still active");
        h.succeed();
    }
}
