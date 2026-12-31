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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementBoundaryGameTests {
    @GameTest(template = "gametest_empty", batch = "confinement_boundary")
    public static void sandstormBindingUsesItsOwnRankAndFortyEightBlockReach(GameTestHelper h) {
        var start = site(h, 212);
        var caster = ConfinementGameTests.player(h, start, Spell.SANDSTORM, ConfinementGameTests.SILENT);
        var shipped = SpellData.catalog().find(Spell.SANDSTORM);
        var king = new Spell("test:royal_sandstorm", "test", shipped.school(), Spell.Rank.KING,
                shipped.mana(), shipped.chantTicks(), shipped.recoveryTicks(), shipped.activation(), shipped.effect());
        var seal = ConfinementGameTests.seal(h, start.add(0, 0, 52), UUID.randomUUID());
        try {
            h.assertTrue(shipped.rank() == Spell.Rank.SAINT && ConfinementCast.attackTarget(caster, shipped) == null,
                    "The shipped Saint Sandstorm must not lock a seal");
            caster.setPos(start.add(0, 0, -.001));
            h.assertTrue(ConfinementCast.attackTarget(caster, king) == null, "Locked a seal beyond 48 blocks");
            caster.setPos(start);
            h.assertTrue(seal.id().equals(ConfinementCast.attackTarget(caster, king)),
                    "King Sandstorm missed a seal at exactly 48 blocks");
        } finally {
            ConfinementGameTests.remove(h, seal);
        }
        h.succeed();
    }

    private static Vec3 site(GameTestHelper h, int y) {
        var chunk = new ChunkPos(h.absolutePos(new BlockPos(1, 1, 1)));
        return Vec3.atBottomCenterOf(chunk.getBlockAt(8, y, 10));
    }

    @GameTest(template = "gametest_empty", batch = "confinement_boundary")
    public static void outsideLightningMeasures128ToTheFirstWallThroughWater(GameTestHelper h) {
        var level = h.getLevel();
        var start = site(h, 192);
        var caster = ConfinementGameTests.player(h, start, Spell.LIGHTNING, ConfinementGameTests.SILENT);
        var seal = ConfinementGameTests.seal(h, start.add(0, 0, 132), UUID.randomUUID());
        var water = BlockPos.containing(caster.getEyePosition().add(0, 0, 2));
        var previous = level.getBlockState(water);
        try {
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            caster.setPos(start.add(0, 0, -.001));
            var lightning = SpellData.catalog().find(Spell.LIGHTNING);
            h.assertTrue(ConfinementCast.attackTarget(caster, lightning) == null,
                    "Lightning locked a seal beyond its 128-block reach");
            caster.setPos(start);
            PlayerChants.start(caster);
            ConfinementGameTests.advance(caster, 14);
            h.assertTrue(caster.getData(PlayerMana.MANA) == 20, "Endpoint Lightning did not activate");
            h.assertTrue(ConfinementData.get(level).find(seal.id()) == null,
                    "Water or the distant centre hid the seal wall at exactly 128 blocks");
        } finally {
            PlayerChants.interrupt(caster, false);
            level.setBlockAndUpdate(water, previous);
            ConfinementGameTests.remove(h, seal);
            level.getEntitiesOfClass(CumulonimbusEntity.class, caster.getBoundingBox().inflate(384),
                    cloud -> caster.getUUID().equals(cloud.owner())).forEach(Entity::discard);
        }
        h.assertTrue(level.getBlockState(water) == previous, "Lightning range fixture left water behind");
        h.succeed();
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
            var beyond = ConfinementCast.begin(p, 14, Spell.CONFINEMENT);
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
