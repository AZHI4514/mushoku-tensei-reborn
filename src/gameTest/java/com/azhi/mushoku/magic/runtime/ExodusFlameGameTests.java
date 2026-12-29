package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ExodusFlameGameTests {
    private static final BlockPos FEET = new BlockPos(13, 5, 5);
    private static final BlockPos HEAD = FEET.above();

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ExodusCaster"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static ExodusFlameEntity projectile(GameTestHelper h, ServerPlayer p) {
        var shots = h.getLevel().getEntitiesOfClass(ExodusFlameEntity.class,
                p.getBoundingBox().inflate(3), f -> f.getOwner() == p);
        h.assertTrue(shots.size() == 1, "Expected one projectile, got " + shots.size());
        return shots.getFirst();
    }

    private static ExodusFlameEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(ExodusFlameEntity.launch(p), "Could not spawn flame");
        return projectile(h, p);
    }

    private static LivingEntity target(GameTestHelper h, BlockPos pos) {
        var pig = h.spawn(EntityType.PIG, pos);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        return pig;
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusBookBarCancelPaymentAndCooldown(GameTestHelper h) {
        var p = caster(h);
        var hand = InteractionHand.MAIN_HAND;
        var id = ResourceLocation.parse(Spell.EXODUS);
        var catalog = SpellData.catalog();
        var known = SpellProgress.EMPTY.grant(catalog.find(Spell.BURNING_PLACE), catalog);
        p.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        for (int n : new int[]{49, 50}) {
            p.setData(PlayerSpells.KNOWN, known.withMastery(Spell.School.FIRE, new ChantMastery(n, 0, 0)));
            var expected = n == 49 ? SpellUiPackets.Outcome.INSUFFICIENT : SpellUiPackets.Outcome.LEARNED;
            h.assertTrue(PlayerSpells.learnFromBook(p, hand, id) == expected, "Fire textbook threshold " + n);
        }
        PlayerSpells.editBar(p, id, true);
        PlayerSpells.select(p, Optional.of(id));
        var entry = SpellView.of(catalog, PlayerSpells.current(p)).find(Spell.EXODUS).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.FIRE && entry.rank() == Spell.Rank.ADVANCED && entry.learned()
                && entry.mana() == 50 && entry.chantTicks() == 240 && entry.recoveryTicks() == 20, "Wrong panel entry");
        PlayerChants.start(p);
        advance(p, 239);
        h.assertTrue(PlayerChants.active(p), "Finished before 12 seconds");
        PlayerChants.interrupt(p);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 50, "Cancelled cast settled");
        PlayerChants.start(p);
        advance(p, 240);
        var shot = projectile(h, p);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 50
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 51, "Payment or practice");
        shot.discard();
        h.runAfterDelay(19, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Cooldown shorter than 20 ticks");
        });
        h.runAfterDelay(20, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Cooldown longer than 20 ticks");
            PlayerChants.interrupt(p, false);
            h.succeed();
        });
    }

    // Exercise the opening sweep before a terminal explosion can change either block.
    private static double firstSweep(ServerPlayer player, BlockPos front) {
        var start = Vec3.atCenterOf(front.north());
        var delta = new Vec3(0, 0, ExodusFlame.SPEED);
        double radius = ExodusFlame.radius(ExodusFlame.SPEED);
        var sweep = new ExodusFlame.Sweep(delta.x, delta.y, delta.z, ExodusFlame.radius(0), radius);
        return ExodusTerrain.carve(player, start, new AABB(start, start.add(delta)).inflate(radius + 1e-7), sweep);
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusDoesNotMeltStoneFamily(GameTestHelper h) {
        var p = caster(h);
        var front = HEAD.south(3);
        var target = h.absolutePos(front);
        var behind = target.south();
        // Both cells must be reachable by this exact sweep in the absence of a stone barrier.
        h.setBlock(front, Blocks.DIRT);
        h.setBlock(front.south(), Blocks.DIRT);
        h.assertTrue(firstSweep(p, target) == ExodusFlame.MISS
                && h.getLevel().isEmptyBlock(target) && h.getLevel().isEmptyBlock(behind),
                "Control sweep did not melt both dirt blocks");
        var samples = new Block[]{
                Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.DEEPSLATE, Blocks.TUFF,
                Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE, Blocks.MOSSY_COBBLESTONE,
                Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE,
                Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.END_STONE,
                Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.BLUE_TERRACOTTA,
                Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
        };
        for (var block : samples) {
            h.setBlock(front, block);
            h.setBlock(front.south(), Blocks.DIRT);
            h.assertTrue(h.getLevel().getBlockState(target).is(block),
                    "Could not place " + block + ", got " + h.getLevel().getBlockState(target));
            double stop = firstSweep(p, target);
            // Half a block to the face, with centre travel and radius growth both at 1.25.
            h.assertTrue(Math.abs(stop - 0.2) < 1e-7,
                    "Exodus missed the front face of " + block + " at " + stop);
            h.assertTrue(h.getLevel().getBlockState(target).is(block),
                    "Exodus melted " + block + ", got " + h.getLevel().getBlockState(target));
            h.assertTrue(h.getLevel().getBlockState(behind).is(Blocks.DIRT),
                    "Exodus crossed " + block + " into " + h.getLevel().getBlockState(behind));
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusMeltsPiercesAndStopsBeforeObsidian(GameTestHelper h) {
        var p = caster(h);
        var first = target(h, FEET.south(4));
        var second = target(h, FEET.south(11).east(2));
        var outside = target(h, FEET.south(7).west(3));
        var resistant = target(h, FEET.south(9));
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var behind = target(h, FEET.south(18));
        h.setBlock(HEAD.south(3), Blocks.DIRT);
        h.setBlock(HEAD.south(6).east(2), Blocks.OAK_LOG);
        h.setBlock(HEAD.south(10), Blocks.DIRT);
        h.setBlock(HEAD.south(16), Blocks.OBSIDIAN);
        h.setBlock(HEAD.south(17), Blocks.DIRT);
        // Outside the 2.5-block sweep, in the path of the terminal blast.
        var glass = HEAD.south(13).east(4);
        h.setBlock(glass, Blocks.GLASS);
        var shot = launch(h, p);
        try (var probe = new FlameExplosionProbe(h)) {
            for (int i = 0; i < 12; i++) {
                if (i == 10) probe.expectNone("Exodus flight");
                // Never let vanilla hurt immunity hide a repeated contact.
                first.invulnerableTime = second.invulnerableTime = 0;
                shot.tick();
            }
            probe.expectOne(shot, shot.position(), 5);
            h.assertTrue(h.getBlockState(glass).isAir(), "Exodus explosion missed glass outside the melt path");
            h.assertTrue(resistant.getDeltaMovement().equals(Vec3.ZERO), "Exodus blast pushed a bystander");
            h.assertTrue(h.getBlockState(HEAD.south(3)).isAir() && h.getBlockState(HEAD.south(6).east(2)).isAir()
                    && h.getBlockState(HEAD.south(10)).isAir(), "Natural material survived the swept head");
            h.assertTrue(first.getHealth() == 64 && second.getHealth() == 64,
                    "Expected one 36-point hit each: " + first.getHealth() + ", " + second.getHealth());
            h.assertTrue(resistant.getHealth() == 100 && outside.getHealth() == 100 && behind.getHealth() == 100
                    && p.getHealth() == p.getMaxHealth(), "Invalid target hit");
            h.assertTrue(shot.stopped() >= 0 && Math.abs(shot.getZ() - p.getZ() - 13) < .001
                    && h.getBlockState(HEAD.south(16)).is(Blocks.OBSIDIAN)
                    && h.getBlockState(HEAD.south(17)).is(Blocks.DIRT), "Burned past obsidian");
        } finally {
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusFireSpreadsOnGroundOnlyAndRespectsVeto(GameTestHelper h) {
        var p = caster(h);
        var impact = HEAD.south(13);
        var ground = impact.below(4);
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++)
            h.setBlock(ground.offset(x, -1, z), Blocks.OBSIDIAN);
        for (int y = -4; y <= 1; y++) h.setBlock(impact.south(3).above(y), Blocks.OBSIDIAN);
        h.setBlock(ground.east(4).below(), Blocks.AIR);
        var protectedCell = h.absolutePos(ground.west(4));
        Consumer<BlockEvent.EntityPlaceEvent> veto = event -> {
            if (event.getPos().equals(protectedCell)) event.setCanceled(true);
        };
        var level = h.getLevel();
        var rule = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean initial = rule.get();
        var shot = launch(h, p);
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            rule.set(false, level.getServer());
            ExodusTerrain.spread(p, Vec3.atCenterOf(h.absolutePos(impact)), 0);
            h.assertTrue(h.getBlockState(ground).isAir(), "Ignored doFireTick=false");
            rule.set(true, level.getServer());
            // Just below the flight sweep. The blast must remove this ledge before choosing the fire base.
            h.setBlock(ground.above(), Blocks.DIRT);
            for (int i = 0; i < 11; ++i) shot.tick();
            h.assertTrue(h.getBlockState(ground.above()).isAir() && shot.base().equals(h.absolutePos(ground)),
                    "Exodus fire base did not follow the crater: " + shot.base() + ", expected " + h.absolutePos(ground));
            h.assertTrue(shot.stopped() >= 0 && h.getBlockState(ground).is(Blocks.FIRE)
                    && h.getBlockState(ground.east(10)).isAir(), "Fire centre " + h.getBlockState(ground) + ", base " + shot.base() + ", expected " + h.absolutePos(ground));
            for (int i = 0; i < 12; ++i) shot.tick();
            h.assertTrue(h.getBlockState(ground.east(10)).is(Blocks.FIRE)
                    && h.getBlockState(ground.west(10)).is(Blocks.FIRE)
                    && h.getBlockState(ground.north(10)).is(Blocks.FIRE), "Fire never reached radius ten");
            h.assertTrue(h.getBlockState(ground.east(11)).isAir() && h.getBlockState(ground.east(10).south()).isAir()
                    && h.getBlockState(ground.west(4)).isAir() && h.getBlockState(ground.east(4)).isAir()
                    && h.getBlockState(ground.south(6)).isAir(), "Fire crossed wall, boundary, veto or gap");
            for (int i = 0; i < 28; i++) shot.tick();
            h.assertTrue(shot.isRemoved() && h.getBlockState(ground).is(Blocks.FIRE), "Fire or entity lifetime");
        } finally {
            rule.set(initial, level.getServer());
            NeoForge.EVENT_BUS.unregister(veto);
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusDeniedBreakAndContainersBlockWithoutDeletingContents(GameTestHelper h) {
        var p = caster(h);
        var front = HEAD.south(8);
        h.setBlock(front.south(), Blocks.DIRT);
        var protectedGlass = front.north(3).east(4);
        h.setBlock(protectedGlass, Blocks.GLASS);
        int[] checks = {0};
        int[] meltChecks = {0};
        Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getPos().equals(h.absolutePos(front))) {
                if (event.getState().is(Blocks.DIRT)) {
                    meltChecks[0]++;
                    event.setCanceled(true);
                }
                if (event.getState().is(Blocks.STONE)) event.setCanceled(true);
            }
            if (event.getPos().equals(h.absolutePos(protectedGlass))) {
                checks[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            h.setBlock(front, Blocks.DIRT);
            double stop = firstSweep(p, h.absolutePos(front));
            h.assertTrue(meltChecks[0] == 1 && Math.abs(stop - 0.2) < 1e-7
                    && h.getBlockState(front).is(Blocks.DIRT) && h.getBlockState(front.south()).is(Blocks.DIRT),
                    "Melt bypassed a veto on ordinary dirt, break checks: " + meltChecks[0]);
            for (var block : new Block[]{Blocks.STONE, Blocks.CHEST, Blocks.BEDROCK}) {
                h.setBlock(front, block);
                var shot = launch(h, p);
                for (int i = 0; i < 7; i++) shot.tick();
                h.assertTrue(shot.stopped() >= 0 && h.getBlockState(front).is(block)
                        && h.getBlockState(front.south()).is(Blocks.DIRT), "Bypassed " + block);
                shot.discard();
            }
            h.assertTrue(checks[0] == 3 && h.getBlockState(protectedGlass).is(Blocks.GLASS),
                    "Blast bypassed break protection or queried the same block repeatedly: " + checks[0]);
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void exodusBlockedByRisingWall(GameTestHelper h) {
        var p = caster(h);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(),
                h.absolutePos(FEET.south(10)), Direction.SOUTH, EarthRise.Form.WALL, 0,
                FortressPlan.columns(FortressPlan.Mode.WALL), 0, 240, ChantPackets.Phase.CHANTING);
        var wall = new EarthCollision(h.getLevel(), rise);
        var shot = launch(h, p);
        try {
            wall.update(80);
            for (int i = 0; i < 14; i++) shot.tick();
            h.assertTrue(shot.stopped() >= 0 && shot.getZ() < p.getZ() + 10, "Passed through rising earth");
        } finally {
            wall.close();
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void fireBookUnlocksBothShotsOnOneBarWithIndependentRecovery(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var hand = InteractionHand.MAIN_HAND;
        var middle = ResourceLocation.parse(Spell.EX_FLAME);
        var upper = ResourceLocation.parse(Spell.EXODUS);
        p.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.withMastery(Spell.School.FIRE, new ChantMastery(20, 0, 0)));
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, middle) == SpellUiPackets.Outcome.LEARNED,
                "Combined fire book lost Ex-Flame at 20");
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, new ChantMastery(49, 0, 0)));
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, upper) == SpellUiPackets.Outcome.INSUFFICIENT,
                "Combined fire book unlocked Exodus before 50");
        PlayerChants.start(p);
        advance(p, 160);
        var shots = h.getLevel().getEntitiesOfClass(ExFlameEntity.class, p.getBoundingBox().inflate(5), f -> f.getOwner() == p);
        h.assertTrue(shots.size() == 1 && shots.getFirst().impactTime() < 0 && p.getData(PlayerMana.MANA) == 75
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 50, "Ex-Flame did not unlock the next chapter");
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, upper) == SpellUiPackets.Outcome.LEARNED,
                "Combined fire book lost Exodus at 50");
        PlayerSpells.editBar(p, upper, true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.EXODUS.equals(PlayerSpells.current(p).selected()), "V did not reach Exodus");
        // Only the chant is advanced manually. Both cooldowns start on the same server tick.
        PlayerChants.start(p);
        h.assertTrue(PlayerChants.active(p), "Ex-Flame recovery blocked Exodus");
        advance(p, 240);
        var shot = projectile(h, p);
        h.assertTrue(!shots.getFirst().isRemoved() && p.getData(PlayerMana.MANA) == 25
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 51, "Spells replaced each other or charged twice");
        shots.getFirst().discard();
        shot.discard();
        PlayerMana.fill(p);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.EX_FLAME.equals(PlayerSpells.current(p).selected()), "V did not return to Ex-Flame");
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Exodus cleared Ex-Flame recovery");
        h.runAfterDelay(10, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Exodus extended Ex-Flame recovery");
            PlayerChants.interrupt(p, false);
            PlayerSpells.select(p, Optional.empty());
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Exodus expired with Ex-Flame");
        });
        h.runAfterDelay(20, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Exodus recovery exceeded 20 ticks");
            PlayerChants.interrupt(p, false);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void bothFireShotsStopAtTheUpperCornerOfARisingLance(GameTestHelper h) {
        var p = caster(h);
        p.setPos(p.position().add(0, 2, 0));
        var base = FEET.south(10).west(2);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(),
                h.absolutePos(base), Direction.SOUTH, EarthRise.Form.LANCE, 0,
                LancePlan.COLUMNS, 0, LancePlan.TICKS, ChantPackets.Phase.CHANTING);
        var wall = new EarthCollision(h.getLevel(), rise);
        try {
            wall.update(LancePlan.TICKS - 1);
            var corner = base.north().east().above(3);
            h.assertTrue(h.getBlockState(corner).isAir(), "The test needs temporary collision, not a placed block");
            h.assertTrue(ExFlameEntity.launch(p), "Could not launch Ex-Flame");
            var ball = h.getLevel().getEntitiesOfClass(ExFlameEntity.class, p.getBoundingBox().inflate(5),
                    f -> f.getOwner() == p).getFirst();
            var shot = launch(h, p);
            for (int i = 0; i < 9; i++) {
                ball.tick();
                shot.tick();
            }
            double face = h.absolutePos(corner).getZ();
            h.assertTrue(ball.impactTime() >= 0 && Math.abs(ball.getZ() - face) < .02,
                    "Ex-Flame missed the upper corner of a rising lance");
            h.assertTrue(shot.stopped() >= 0 && shot.getZ() < face && shot.getZ() > face - 2.51,
                    "Exodus passed through or melted a rising lance");
            ball.discard();
            shot.discard();
        } finally {
            wall.close();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void exodusSilentAndShortenedCastsAreIndependent(GameTestHelper h) {
        var a = caster(h);
        var b = caster(h);
        var catalog = SpellData.catalog();
        var known = SpellProgress.EMPTY.grant(catalog.find(Spell.EXODUS), catalog);
        a.setData(PlayerSpells.KNOWN, known.withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        b.setData(PlayerSpells.KNOWN, known.withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
        for (var p : new ServerPlayer[]{a, b}) {
            p.setXRot(-90);
            PlayerChants.start(p);
            advance(p, p == a ? 7 : 99);
            h.assertTrue(PlayerChants.active(p), "Early release");
            advance(p, 1);
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 50, "Wrong cost or timing");
        }
        var first = projectile(h, a);
        var second = projectile(h, b);
        h.runAfterDelay(19, () -> {
            PlayerChants.start(b);
            h.assertTrue(!PlayerChants.active(b), "Shortened cooldown missing");
        });
        h.runAfterDelay(20, () -> {
            PlayerChants.start(b);
            h.assertTrue(PlayerChants.active(b), "Shortened cooldown exceeded 20 ticks");
            PlayerChants.interrupt(b, false);
        });
        h.runAfterDelay(39, () -> {
            PlayerChants.start(a);
            h.assertTrue(!PlayerChants.active(a), "Silent cooldown missing");
        });
        h.runAfterDelay(40, () -> {
            PlayerChants.start(a);
            advance(a, 8);
            h.assertTrue(!first.isRemoved() && !second.isRemoved() && projectile(h, a) != first
                    && a.getData(PlayerMana.MANA) == 0, "Silent recast lost a paid projectile or exceeded 40 ticks");
            first.discard();
            second.discard();
            projectile(h, a).discard();
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void exodusReachesExactlyEightyInOpenAir(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var shot = launch(h, p);
        try (var probe = new FlameExplosionProbe(h)) {
            for (int i = 0; i < 63; i++) shot.tick();
            h.assertTrue(shot.stopped() < 0, "Shortened range at " + shot.position() + ", origin " + p.getEyePosition());
            probe.expectNone("unobstructed Exodus flight");
            shot.tick();
            probe.expectOne(shot, shot.position(), 5);
        }
        h.assertTrue(shot.stopped() >= 0 && Math.abs(shot.getY() - p.getEyeY() - 80) < .001,
                "Wrong range " + (shot.getY() - p.getEyeY()));
        shot.discard();
        h.succeed();
    }
}
