package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementBoundaryGameTests {
    private static Vec3 site(GameTestHelper h, int y) {
        var chunk = new ChunkPos(h.absolutePos(new BlockPos(1, 1, 1)));
        return Vec3.atBottomCenterOf(chunk.getBlockAt(8, y, 10));
    }

    @GameTest(template = "gametest_empty", batch = "confinement_boundary")
    public static void rangeIncludesExactlyTwentyFourButNotBeyond(GameTestHelper h) {
        var level = h.getLevel();
        var pos = site(h, 175);
        var target = EntityType.PIG.create(level);
        target.setPos(pos);
        target.setNoAi(true);
        h.assertTrue(level.addFreshEntity(target), "Missing target");
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Boundary"));
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(catalog.find(Spell.CONFINEMENT), catalog)
                .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        p.setXRot(0);
        p.setYRot(0);
        double z = target.getBoundingBox().minZ - 24;
        p.setPos(pos.x, pos.y - 1, z - .001);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Acquired creature beyond 24 blocks");
        p.setPos(pos.x, pos.y - 1, z);
        PlayerChants.start(p);
        h.assertTrue(PlayerChants.active(p), "Creature touching the 24-block endpoint was rejected");
        for (int i = 0; i < 14; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        var view = ConfinementData.inside(target, false);
        h.assertTrue(view != null && p.getData(PlayerMana.MANA) == 0, "Endpoint failed at settlement");
        ConfinementData.publish(level, view.stage(Stage.REMOVE));
        target.discard();
        h.succeed();
    }
}
