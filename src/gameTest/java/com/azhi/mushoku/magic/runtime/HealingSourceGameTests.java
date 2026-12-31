package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.HealingTestSupport.BASE;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.cast;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.caster;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.grow;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.paid;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingSourceGameTests {
    @GameTest(template = "gametest_fortress")
    public static void untrackedTreeAndNewSaplingInSameChunk(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(BASE);
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TreeSource")) {
            String last;
            @Override public void displayClientMessage(Component text, boolean overlay) {
                if (overlay && text.getContents() instanceof TranslatableContents message) last = message.getKey();
            }
        };
        p.setPos(Vec3.atBottomCenterOf(root.north(3)));
        p.setXRot(0);
        p.setYRot(0);
        // A chunk without the attachment is indistinguishable from a hand-built lookalike.
        h.setBlock(BASE.below(), Blocks.DIRT);
        for (int i = 0; i < 4; i++) h.setBlock(BASE.above(i), Blocks.OAK_LOG);
        h.setBlock(BASE.above(4), Blocks.OAK_LEAVES);
        h.assertTrue(p.gameMode.destroyBlock(root) && level.isEmptyBlock(root), "Untracked trunk did not break");
        h.assertTrue(!HealingCast.cast(p, SpellMode.TREE, false) && level.isEmptyBlock(root)
                && "magic.mushoku_tensei_reborn.tree_untracked".equals(p.last), "Missing tree provenance warning");
        for (int i = 1; i <= 4; i++) level.removeBlock(root.above(i), false);
        var states = grow(h, true);
        h.assertTrue(!HealingCast.cast(p, SpellMode.TREE, false)
                && "magic.mushoku_tensei_reborn.tree_no_damage".equals(p.last), "Intact sapling reported untracked");
        h.assertTrue(p.gameMode.destroyBlock(root) && level.isEmptyBlock(root)
                && HealingCast.cast(p, SpellMode.TREE, false) && level.getBlockState(root) == states.get(root),
                "Freshly grown tree rejected in previously untracked chunk");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void singleLeafVetoRetryAndFiveBlockRange(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var root = h.absolutePos(BASE);
        var states = grow(h, true);
        var leaf = states.keySet().stream().filter(pos -> states.get(pos).is(Blocks.OAK_LEAVES)).findFirst().orElseThrow();
        Consumer<BlockEvent.BreakEvent> cancelBreak = event -> {
            if (event.getPlayer() == p && event.getPos().equals(leaf)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(cancelBreak);
        try {
            h.assertTrue(!p.gameMode.destroyBlock(leaf) && level.getBlockState(leaf) == states.get(leaf)
                    && TreeHistory.get(level, root) == null, "Denied break started a repair window");
        } finally {
            NeoForge.EVENT_BUS.unregister(cancelBreak);
        }
        h.assertTrue(p.gameMode.destroyBlock(leaf) && level.isEmptyBlock(leaf), "Leaf did not break");
        p.setPos(root.getX() + .5, root.getY(), root.getZ() - 5.001);
        cast(p, SpellMode.TREE);
        paid(h, p, 0);
        p.setPos(root.getX() + .5, root.getY(), root.getZ() - 5.0);
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityPlaceEvent> veto = event -> {
            if (event.getEntity() == p && event.getPos().equals(leaf)) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try { cast(p, SpellMode.TREE); }
        finally { NeoForge.EVENT_BUS.unregister(veto); }
        h.assertTrue(seen[0] && level.isEmptyBlock(leaf) && states.equals(TreeHistory.get(level, root)),
                "Single-leaf veto lost the original snapshot at five blocks");
        paid(h, p, 0);
        cast(p, SpellMode.TREE);
        h.assertTrue(level.getBlockState(leaf) == states.get(leaf), "Single-leaf retry failed at five blocks");
        paid(h, p, 1);
        h.succeed();
    }
}
