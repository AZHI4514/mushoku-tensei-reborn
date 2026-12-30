package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingGameTests {
    private static final BlockPos BASE = new BlockPos(8, 3, 8);

    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Healer"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(BASE.north(3))));
        player.setXRot(0);
        player.setYRot(0);
        SpellCommands.grant(player, SpellData.catalog().find(Spell.HEALING));
        PlayerSpells.editBar(player, net.minecraft.resources.ResourceLocation.parse(Spell.HEALING), true);
        PlayerMana.fill(player);
        h.assertTrue(Spell.HEALING.equals(PlayerSpells.current(player).selected()), "Healing not selected");
        return player;
    }

    private static void cast(ServerPlayer caster, SpellMode mode) {
        PlayerChants.start(caster, mode);
        for (int i = 0; i < 100; i++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
    }

    private static void paid(GameTestHelper h, ServerPlayer p, int count) {
        h.assertTrue(p.getData(PlayerMana.MANA) == 10 - 4 * count
                && PlayerSpells.current(p).practice(Spell.School.HEALING) == count,
                "Expected " + count + " heals, got mana " + p.getData(PlayerMana.MANA)
                        + " practice " + PlayerSpells.current(p).practice(Spell.School.HEALING));
    }

    @GameTest(template = "gametest_fortress")
    public static void selfCapsAndRejectsEmptyCasts(GameTestHelper h) {
        var p = caster(h);
        cast(p, SpellMode.SELF);
        p.setHealth(11);
        cast(p, SpellMode.FIREWORKS);
        cast(p, SpellMode.OTHER);
        PlayerChants.start(p, SpellMode.SELF);
        PlayerChants.interrupt(p);
        paid(h, p, 0);
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 17, "Self must heal exactly six");
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 20, "Health must cap at maximum");
        p.setHealth(1);
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 1, "Cast below mana cost");
        paid(h, p, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void otherStopsAtWallAndFiveBlocks(GameTestHelper h) {
        var p = caster(h);
        var mob = h.spawn(EntityType.ZOMBIE, BASE);
        mob.setHealth(2);
        mob.setNoAi(true);
        var eye = p.getEyePosition();
        mob.setPos(eye.x, p.getY(), eye.z + 5.001 + mob.getBbWidth() / 2);
        cast(p, SpellMode.OTHER);
        paid(h, p, 0);
        mob.setPos(eye.x, p.getY(), eye.z + 5 + mob.getBbWidth() / 2);
        h.setBlock(BASE.above(), Blocks.GLASS);
        cast(p, SpellMode.OTHER);
        paid(h, p, 0);
        h.setBlock(BASE.above(), Blocks.AIR);
        cast(p, SpellMode.OTHER);
        h.assertTrue(mob.getHealth() == 8, "Hostile at exactly five blocks was missed");
        var pig = h.spawn(EntityType.PIG, BASE.above());
        pig.setHealth(1);
        cast(p, SpellMode.OTHER);
        h.assertTrue(pig.getHealth() == 7 && mob.getHealth() == 8, "Nearest animal not healed");
        paid(h, p, 2);
        h.succeed();
    }

    private static Map<BlockPos, BlockState> grow(GameTestHelper h, boolean planted) {
        var level = h.getLevel();
        var root = h.absolutePos(BASE);
        h.setBlock(BASE.below(), Blocks.DIRT);
        var generator = level.getChunkSource().getGenerator();
        var random = RandomSource.create(47);
        if (planted) {
            h.setBlock(BASE, Blocks.OAK_SAPLING);
            h.assertTrue(TreeGrower.OAK.growTree(level, generator, root, level.getBlockState(root), random),
                    "Sapling failed to grow");
        } else {
            var oak = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(TreeFeatures.OAK);
            h.assertTrue(oak.place(level, generator, random, root), "Oak feature did not generate");
        }
        var states = new HashMap<BlockPos, BlockState>();
        for (var pos : BlockPos.betweenClosed(root.offset(-4, 0, -4), root.offset(4, 10, 4))) {
            var state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) states.put(pos.immutable(), state);
        }
        h.assertTrue(states.size() > 25 && states.containsKey(root), "Missing trunk/crown sample");
        return states;
    }

    private static void fell(GameTestHelper h, ServerPlayer p, Map<BlockPos, BlockState> states) {
        var root = h.absolutePos(BASE);
        h.assertTrue(p.gameMode.destroyBlock(root) && h.getLevel().isEmptyBlock(root), "First chop failed");
        var original = TreeHistory.get(h.getLevel(), root);
        h.assertTrue(states.equals(original), "Snapshot did not cover generated tree " + states.size()
                + " got " + (original == null ? "none" : original.size()));
        states.forEach((pos, state) -> {
            if (state.is(BlockTags.LOGS)) p.gameMode.destroyBlock(pos);
            else h.getLevel().removeBlock(pos, false);
        });
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 3)));
    }

    private static void roundTrip(GameTestHelper h, boolean planted) {
        var p = caster(h);
        var states = grow(h, planted);
        var root = h.absolutePos(BASE);
        var added = root.east();
        h.getLevel().setBlockAndUpdate(added, Blocks.OAK_LOG.defaultBlockState());
        fell(h, p, states);
        p.gameMode.destroyBlock(added);
        cast(p, SpellMode.TREE);
        paid(h, p, 1);
        h.assertTrue(h.getLevel().isEmptyBlock(added), "Attached hand-built log was cloned");
        states.forEach((pos, state) -> h.assertTrue(h.getLevel().getBlockState(pos).equals(state),
                "Restored shape or state mismatch at " + pos));
        h.assertTrue(TreeHistory.get(h.getLevel(), root) == null, "Repair left active snapshot");
        p.gameMode.destroyBlock(root.above());
        cast(p, SpellMode.TREE);
        h.assertTrue(h.getLevel().getBlockState(root.above()).is(Blocks.OAK_LOG), "Second harvest failed");
        paid(h, p, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void generatedTreeAndSecondHarvest(GameTestHelper h) { roundTrip(h, false); }

    @GameTest(template = "gametest_fortress")
    public static void plantedTreeAndSecondHarvest(GameTestHelper h) { roundTrip(h, true); }

    @GameTest(template = "gametest_fortress")
    public static void handBuiltLookalikeHasNoHistory(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(BASE.below(), Blocks.DIRT);
        for (int y = 0; y < 4; y++) h.setBlock(BASE.above(y), Blocks.OAK_LOG);
        h.setBlock(BASE.above(4), Blocks.OAK_LEAVES);
        var root = h.absolutePos(BASE);
        p.gameMode.destroyBlock(root);
        cast(p, SpellMode.TREE);
        h.assertTrue(h.getLevel().isEmptyBlock(root) && TreeHistory.get(h.getLevel(), root) == null, "Hand-built tree acquired provenance");
        paid(h, p, 0);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void replacedLogCannotBecomeNatural(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        var root = h.absolutePos(BASE);
        h.getLevel().removeBlock(root, false);
        h.setBlock(BASE, Blocks.OAK_LOG);
        p.gameMode.destroyBlock(root);
        h.assertTrue(TreeHistory.get(h.getLevel(), root) == null, "Replacement log inherited provenance");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void occupiedAndProtectedTreesFailAtomically(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        fell(h, p, states);
        var root = h.absolutePos(BASE);
        h.setBlock(BASE.above(), Blocks.OAK_LOG);
        cast(p, SpellMode.TREE);
        paid(h, p, 0);
        h.assertTrue(h.getLevel().isEmptyBlock(root) && h.getLevel().getBlockState(root.above()).is(Blocks.OAK_LOG),
                "Identical player log was adopted or overwritten");
        h.setBlock(BASE.above(), Blocks.AIR);
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try { cast(p, SpellMode.TREE); }
        finally { NeoForge.EVENT_BUS.unregister(deny); }
        paid(h, p, 0);
        h.assertTrue(seen[0] && states.keySet().stream().allMatch(h.getLevel()::isEmptyBlock),
                "Veto must roll back every log and leaf");
        cast(p, SpellMode.TREE);
        paid(h, p, 1);
        h.succeed();
    }
}
