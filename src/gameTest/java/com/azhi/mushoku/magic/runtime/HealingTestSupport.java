package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Real oak feature / sapling samples and the full server chant path. */
final class HealingTestSupport {
    private HealingTestSupport() {}

    static final BlockPos BASE = new BlockPos(8, 3, 8);

    static ServerPlayer caster(GameTestHelper h) {
        return caster(h, Spell.HEALING);
    }

    static ServerPlayer caster(GameTestHelper h, String spell) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Healer"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(BASE.north(3))));
        player.setXRot(0);
        player.setYRot(0);
        SpellCommands.grant(player, SpellData.catalog().find(spell));
        PlayerSpells.editBar(player, net.minecraft.resources.ResourceLocation.parse(spell), true);
        PlayerMana.fill(player);
        h.assertTrue(spell.equals(PlayerSpells.current(player).selected()), "Not selected: " + spell);
        return player;
    }

    static void cast(ServerPlayer caster, SpellMode mode) {
        PlayerChants.start(caster, mode);
        for (int i = 0; i < 100; i++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
    }

    static void paid(GameTestHelper h, ServerPlayer p, int count) {
        h.assertTrue(p.getData(PlayerMana.MANA) == 10 - 4 * count
                && PlayerSpells.current(p).practice(Spell.School.HEALING) == count,
                "Expected " + count + " heals, got mana " + p.getData(PlayerMana.MANA)
                        + " practice " + PlayerSpells.current(p).practice(Spell.School.HEALING));
    }

    static Map<BlockPos, BlockState> grow(GameTestHelper h, boolean planted) {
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
}
