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
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Boundary"));
        SpellTestContent.prepareCaster(p);
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(catalog.find(Spell.CONFINEMENT), catalog)
                .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        p.setXRot(0);
        p.setYRot(0);
        var view = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                pos, level.getGameTime(), Stage.SEALED, -1, 0);
        ConfinementData.publish(level, view);
        try {
            p.setPos(pos.add(0, 0, -28.001));
            var beyond = ConfinementCast.begin(p, 14);
            h.assertTrue(beyond != null && beyond.sealId() == null
                    && Math.abs(beyond.preview().origin().distanceTo(p.getEyePosition()) - 24) < 1e-8,
                    "Barrier beyond 24 blocks was selected or free-space aim was not clamped");
            p.setPos(pos.add(0, 0, -28));
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Seal touching the 24-block endpoint was rejected");
            for (int i = 0; i < 14; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(ConfinementData.get(level).find(view.id()) == null && p.getData(PlayerMana.MANA) == 0,
                    "Endpoint opening failed at settlement");
        } finally {
            ConfinementData.publish(level, view.stage(Stage.REMOVE));
        }
        h.succeed();
    }
}
