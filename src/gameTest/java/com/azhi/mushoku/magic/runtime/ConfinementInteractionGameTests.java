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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementInteractionGameTests {
    @GameTest(template = "gametest_empty", batch = "confinement_interactions")
    public static void underwaterPlacementAndVerticalOpeningRemoveOnlyOneSeal(GameTestHelper h) {
        var level = h.getLevel();
        var chunk = new ChunkPos(h.absolutePos(new BlockPos(1, 1, 1)));
        var origin = Vec3.atBottomCenterOf(chunk.getBlockAt(8, 211, 10));
        var water = BlockPos.containing(origin);
        level.setBlockAndUpdate(water.below(), Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 4; i++) level.setBlockAndUpdate(water.above(i), Blocks.WATER.defaultBlockState());
        var target = h.makeMockPlayer(GameType.SURVIVAL);
        target.setPos(origin);
        var further = EntityType.VILLAGER.create(level);
        further.setPos(origin.add(0, 0, 5));
        h.assertTrue(level.addFreshEntity(target) && level.addFreshEntity(further), "Missing target pair");
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Binder"));
        SpellTestContent.prepareCaster(caster);
        var catalog = SpellData.catalog();
        var known = SpellProgress.EMPTY.grant(catalog.find(Spell.CONFINEMENT), catalog)
                .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD));
        caster.setData(PlayerSpells.KNOWN, known);
        caster.setPos(origin.add(0, 7, 0));
        caster.setYRot(0);
        caster.setXRot(90);
        PlayerMana.set(caster, 99);
        PlayerChants.start(caster);
        h.assertTrue(!PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 99, "Underpaid seal");
        PlayerMana.fill(caster);
        PlayerChants.start(caster);
        for (int i = 0; i < 14; i++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
        var view = ConfinementData.inside(target);
        h.assertTrue(view != null && view.origin().distanceTo(origin) < .001
                && !ConfinementData.silenced(further) && caster.getData(PlayerMana.MANA) == 0,
                "Water or a player displaced the anchor from the submerged floor");
        for (int i = 0; i < 4; i++) h.assertTrue(level.getBlockState(water.above(i)).is(Blocks.WATER),
                "Barrier replaced water");
        var other = new ConfinementView(view.dimension(), UUID.randomUUID(), view.owner(), origin.add(7, 0, 0),
                view.born(), Stage.SEALED, -1, 0);
        ConfinementData.publish(level, other);
        try {
            var visitor = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Visitor"));
            SpellTestContent.prepareCaster(visitor);
            visitor.setData(PlayerSpells.KNOWN, known);
            visitor.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            visitor.setPos(origin.add(0, 8, 0));
            visitor.setXRot(90);
            PlayerChants.start(visitor);
            for (int i = 0; i < 14; i++) PlayerChants.tick(new PlayerTickEvent.Post(visitor));
            h.assertTrue(!ConfinementData.silenced(target) && ConfinementData.get(level).find(other.id()) != null,
                    "Vertical opening removed the wrong seal");
        } finally {
            ConfinementData.publish(level, view.stage(Stage.REMOVE));
            ConfinementData.publish(level, other.stage(Stage.REMOVE));
            target.discard();
            further.discard();
            for (int i = -1; i < 4; i++) level.removeBlock(water.above(i), false);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_interactions")
    public static void phasingAndMountingCannotBypassTheShell(GameTestHelper h) {
        var level = h.getLevel();
        var origin = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 1)).atY(227));
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                origin, level.getGameTime(), Stage.SEALED, -1, 0);
        var vex = EntityType.VEX.create(level);
        vex.setPos(origin);
        var horse = EntityType.HORSE.create(level);
        horse.setPos(origin.add(6, 0, 0));
        ConfinementData.publish(level, seal);
        try {
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(vex));
            vex.noPhysics = true;
            vex.setPos(horse.position());
            vex.noPhysics = false;
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(vex));
            h.assertTrue(vex.position().equals(origin), "Phased through shell");
            var mount = new EntityMountEvent(vex, horse, level, true);
            h.assertTrue(NeoForge.EVENT_BUS.post(mount).isCanceled(), "Mounted through shell");
        } finally {
            ConfinementData.publish(level, seal.stage(Stage.REMOVE));
        }
        h.succeed();
    }
}
