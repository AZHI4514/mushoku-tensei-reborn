package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementOptimizationGameTests {
    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void simultaneousCastsAtOneFreeSiteChargeOnlyOnce(GameTestHelper h) {
        var start = site(h, 163);
        var first = player(h, start, Spell.CONFINEMENT, SILENT);
        var second = player(h, start, Spell.CONFINEMENT, SILENT);
        var origin = first.getEyePosition().add(0, 0, 24);
        // This cube is inside the bounding square but outside the circular footprint.
        var corner = BlockPos.containing(origin.add(4, 1, 3));
        var level = h.getLevel();
        var data = ConfinementData.get(level);
        level.setBlockAndUpdate(corner, Blocks.STONE.defaultBlockState());
        try {
            PlayerChants.start(first);
            PlayerChants.start(second);
            h.assertTrue(PlayerChants.active(first) && PlayerChants.active(second),
                    "A free circular footprint required a square clearing");
            advance(first, 14);
            advance(second, 14);
            var seal = data.at(origin);
            h.assertTrue(seal != null && seal.owner().equals(first.getUUID())
                    && first.getData(PlayerMana.MANA) == 0 && second.getData(PlayerMana.MANA) == 100
                    && data.all().stream().filter(v -> v.contains(origin)).count() == 1,
                    "Simultaneous casts stacked or charged twice at the same site");
        } finally {
            level.removeBlock(corner, false);
            data.all().stream().filter(v -> v.contains(origin)).toList().forEach(v -> remove(h, v));
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void livingEntrantsCanWalkOrFallInButCannotExit(GameTestHelper h) {
        var origin = site(h, 78);
        var view = seal(h, origin, UUID.randomUUID());
        var pig = pig(h, origin.add(6, 0, 0));
        try {
            pig.move(MoverType.SELF, new Vec3(-3, 0, 0));
            h.assertTrue(view.equals(ConfinementData.inside(pig)), "Outside creature could not enter");
            pig.move(MoverType.SELF, new Vec3(6, 0, 0));
            h.assertTrue(pig.getX() - origin.x < 4, "Inside creature left the barrier");
            var entrant = player(h, origin.add(0, 6, 0), Spell.WATER, SILENT);
            entrant.move(MoverType.PLAYER, new Vec3(0, -5, 0));
            h.assertTrue(view.equals(ConfinementData.inside(entrant)), "Player could not enter through roof");
            entrant.move(MoverType.PLAYER, new Vec3(0, -4, 0));
            h.assertTrue(entrant.getY() >= origin.y, "Player passed through floor after entry");
        } finally {
            remove(h, view);
            pig.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void cannotTurnBackWhileStraddlingTheWall(GameTestHelper h) {
        var origin = site(h, 105);
        var view = seal(h, origin, UUID.randomUUID());
        var p = player(h, origin.add(0, 0, -4.1), Spell.WATER, SILENT);
        try {
            p.move(MoverType.PLAYER, new Vec3(0, 0, .15));
            h.assertTrue(ConfinementData.silenced(p), "Slow entry failed");
            p.move(MoverType.PLAYER, new Vec3(0, 0, -.2));
            h.assertTrue(ConfinementData.silenced(p), "Reversed out while straddling the wall");
            p.move(MoverType.PLAYER, new Vec3(0, 0, 2));
            h.assertTrue(p.getZ() > origin.z - 3, "Straddling player could not continue inward");
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void oneFastMoveCannotCrossBothWalls(GameTestHelper h) {
        var origin = site(h, 140);
        var view = seal(h, origin, UUID.randomUUID());
        var pig = pig(h, origin.add(0, 0, -6));
        try {
            pig.move(MoverType.SELF, new Vec3(0, 0, 12));
            h.assertTrue(view.equals(ConfinementData.inside(pig)), "Fast creature passed through both walls");
            pig.setPos(origin.add(0, 9, 0));
            pig.move(MoverType.SELF, new Vec3(0, -15, 0));
            h.assertTrue(view.equals(ConfinementData.inside(pig)), "Fast fall passed through roof and floor");
        } finally {
            remove(h, view);
            pig.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void rejectedMagicOnlySendsFailureMessage(GameTestHelper h) {
        var origin = site(h, 92);
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Sealed")) {
            String message;
            @Override public void displayClientMessage(Component text, boolean overlay) {
                if (overlay && text.getContents() instanceof TranslatableContents t) message = t.getKey();
            }
        };
        p.setPos(origin);
        SpellTestContent.prepareCaster(p);
        var catalog = SpellData.catalog();
        var storm = catalog.find(Spell.STORM);
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(storm, catalog));
        var before = PlayerSpells.current(p);
        var view = seal(h, origin, UUID.randomUUID());
        try {
            PlayerChants.start(p);
            h.assertTrue("magic.mushoku_tensei_reborn.sealed".equals(p.message), "Missing sealed failure message");
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100
                    && before.equals(PlayerSpells.current(p)) && ConfinementData.silenced(p),
                    "Saint attack started, charged, trained or unsealed");
        } finally {
            remove(h, view);
        }
        PlayerChants.start(p);
        h.assertTrue(PlayerChants.active(p), "Rejected cast incurred cooldown");
        PlayerChants.interrupt(p, false);
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void onlySuccessfulInsideKingAttackBreaksItsOwnSeal(GameTestHelper h) {
        var origin = site(h, 125);
        var caster = player(h, origin, Spell.LIGHTNING, SILENT);
        var view = seal(h, origin, UUID.randomUUID());
        var nearby = seal(h, origin.add(10, 0, 0), UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        var outside = player(h, origin.add(0, 0, -6), Spell.LIGHTNING, SILENT);
        try {
            PlayerChants.start(outside);
            advance(outside, 14);
            h.assertTrue(outside.getData(PlayerMana.MANA) == 20 && view.equals(data.find(view.id())),
                    "An outside attack removed the seal or did not activate");
            PlayerChants.interrupt(outside);
            PlayerChants.start(caster);
            h.assertTrue(PlayerChants.active(caster), "King attack rejected");
            advance(caster, 13);
            PlayerChants.interrupt(caster, false);
            h.assertTrue(view.equals(data.find(view.id())) && caster.getData(PlayerMana.MANA) == 100,
                    "Cancelled attack spent mana or broke the seal");
            PlayerChants.start(caster);
            advance(caster, 13);
            h.assertTrue(view.equals(data.find(view.id())), "Seal broke before successful activation");
            advance(caster, 1);
            h.assertTrue(data.find(view.id()) == null && nearby.equals(data.find(nearby.id()))
                    && caster.getData(PlayerMana.MANA) == 20, "Completed Lightning did not break just the enclosing seal");
            PlayerChants.interrupt(caster);
            h.assertTrue(!PlayerChants.active(caster), "Lightning stayed latched after release");
        } finally {
            remove(h, view);
            remove(h, nearby);
            // Both attacks leave a minute of rain. Do not slow the next batch or explode its fixtures.
            h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class, caster.getBoundingBox().inflate(256),
                    cloud -> caster.getUUID().equals(cloud.owner()) || outside.getUUID().equals(cloud.owner()))
                    .forEach(Entity::discard);
        }
        h.succeed();
    }
}
