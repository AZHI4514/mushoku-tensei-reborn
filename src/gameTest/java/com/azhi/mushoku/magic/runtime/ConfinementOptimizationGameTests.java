package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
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
    public static void missedAttackLeavesSealAndInsideAttackBreaksOnlyItsPrison(GameTestHelper h) {
        var origin = site(h, 125);
        var caster = player(h, origin, Spell.LIGHTNING, SILENT);
        var view = seal(h, origin, UUID.randomUUID());
        var nearby = seal(h, origin.add(10, 0, 0), UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        var outside = player(h, origin.add(0, 0, -6), Spell.LIGHTNING, SILENT);
        try {
            outside.setYRot(180);
            PlayerChants.start(outside);
            outside.setYRot(0);
            advance(outside, 14);
            h.assertTrue(outside.getData(PlayerMana.MANA) == 20 && view.equals(data.find(view.id())),
                    "A missed cast retargeted after turning or did not activate");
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
            cleanup(caster, outside);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void outsideLightningBreaksOnlyFirstSealOnSuccess(GameTestHelper h) {
        var start = site(h, 182);
        var caster = player(h, start, Spell.LIGHTNING, SILENT);
        var data = ConfinementData.get(h.getLevel());
        // Insert the farther seal first. Both are beyond the 24-block recast limit.
        var far = seal(h, start.add(0, 0, 50), UUID.randomUUID());
        var near = seal(h, start.add(0, 0, 32), UUID.randomUUID());
        var before = PlayerSpells.current(caster);
        try {
            PlayerChants.start(caster);
            advance(caster, 13);
            PlayerChants.interrupt(caster, false);
            h.assertTrue(near.equals(data.find(near.id())) && caster.getData(PlayerMana.MANA) == 100
                    && before.equals(PlayerSpells.current(caster)), "Cancelled outside attack broke or charged");
            PlayerChants.start(caster);
            caster.setYRot(180);
            advance(caster, 13);
            h.assertTrue(near.equals(data.find(near.id())), "Aimed seal broke before activation");
            advance(caster, 1);
            h.assertTrue(caster.getData(PlayerMana.MANA) == 20
                    && PlayerSpells.current(caster).mastery(Spell.School.WATER).silent() == THRESHOLD + 1,
                    "Outside Lightning did not activate and pay once");
            h.assertTrue(data.find(near.id()) == null, "Successful outside Lightning left the aimed seal intact");
            h.assertTrue(far.equals(data.find(far.id())), "Broke more than the first seal on the ray");
            PlayerChants.interrupt(caster);
            PlayerMana.fill(caster);
            PlayerChants.start(caster);
            h.assertTrue(!PlayerChants.active(caster), "Breaking a seal skipped Lightning recovery");
        } finally {
            remove(h, near);
            remove(h, far);
            cleanup(caster);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void aimedReleaseWindowUsesOriginalSealAndDoesNotRequireImpact(GameTestHelper h) {
        var origin = site(h, 202);
        var caster = player(h, origin.add(0, 8, 0), Spell.LIGHTNING, new ChantMastery(THRESHOLD, THRESHOLD, 0));
        caster.setXRot(90);
        var view = seal(h, origin, UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        try {
            PlayerChants.start(caster);
            advance(caster, 14);
            h.assertTrue(view.equals(data.find(view.id())) && PlayerChants.active(caster),
                    "A release window alone unsealed the prison");
            PlayerChants.interrupt(caster);
            h.assertTrue(caster.getData(PlayerMana.MANA) == 20 && data.find(view.id()) == null,
                    "Successful release over the seal did not open it immediately");
            h.assertTrue(h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class,
                    caster.getBoundingBox().inflate(384), cloud -> caster.getUUID().equals(cloud.owner())
                    && cloud.active() && cloud.boltsSpawned() == 0).size() == 1, "Expected one active pre-strike cloud");
        } finally {
            remove(h, view);
            cleanup(caster);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void obstructionLowRankAndLostManaNeverOpenFromOutside(GameTestHelper h) {
        var origin = site(h, 220);
        var start = origin.add(0, 0, -8);
        var caster = player(h, start, Spell.LIGHTNING, SILENT);
        var saint = player(h, start, Spell.STORM, SILENT);
        var blocked = player(h, start, Spell.LIGHTNING, SILENT);
        var view = seal(h, origin, UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        var wall = BlockPos.containing(blocked.getEyePosition().add(0, 0, 2));
        try {
            h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            PlayerChants.start(blocked);
            h.getLevel().removeBlock(wall, false);
            advance(blocked, 14);
            h.assertTrue(blocked.getData(PlayerMana.MANA) == 20 && view.equals(data.find(view.id())),
                    "Outside attack aimed through a wall or failed to cast");
            PlayerChants.start(saint);
            advance(saint, 10);
            h.assertTrue(saint.getData(PlayerMana.MANA) == 100 - SpellData.catalog().find(Spell.STORM).mana()
                    && view.equals(data.find(view.id())),
                    "Saint attack broke a seal or did not activate");
            PlayerChants.start(caster);
            advance(caster, 13);
            h.assertTrue(PlayerChants.active(caster), "Missing cast before mana loss");
            PlayerMana.set(caster, 79);
            advance(caster, 1);
            h.assertTrue(!PlayerChants.active(caster) && view.equals(data.find(view.id()))
                    && caster.getData(PlayerMana.MANA) == 79, "Failed outside attack broke the seal or charged");
        } finally {
            h.getLevel().removeBlock(wall, false);
            remove(h, view);
            cleanup(caster, saint, blocked);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void vanishedSealDoesNotRedirectAttackToItsReplacement(GameTestHelper h) {
        var origin = site(h, 242);
        var caster = player(h, origin.add(0, 0, -8), Spell.LIGHTNING, SILENT);
        var view = seal(h, origin, UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        PlayerChants.start(caster);
        remove(h, view);
        var replacement = seal(h, origin, view.owner());
        try {
            advance(caster, 14);
            h.assertTrue(caster.getData(PlayerMana.MANA) == 20 && replacement.equals(data.find(replacement.id())),
                    "Losing the seal cancelled Lightning or broke a replacement at the same point");
        } finally {
            remove(h, replacement);
            cleanup(caster);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_optimization")
    public static void enteringAnotherSealDuringChantBreaksOnlyTheEnclosingOne(GameTestHelper h) {
        var origin = site(h, 262);
        var caster = player(h, origin.add(0, 0, -8), Spell.LIGHTNING, SILENT);
        var aimed = seal(h, origin, UUID.randomUUID());
        var prison = seal(h, origin.add(10, 0, -8), UUID.randomUUID());
        var data = ConfinementData.get(h.getLevel());
        try {
            PlayerChants.start(caster);
            caster.setPos(prison.origin());
            advance(caster, 14);
            h.assertTrue(caster.getData(PlayerMana.MANA) == 20 && data.find(prison.id()) == null
                    && aimed.equals(data.find(aimed.id())), "Entry broke two seals or lost inside priority");
        } finally {
            remove(h, aimed);
            remove(h, prison);
            cleanup(caster);
        }
        h.succeed();
    }

    private static void cleanup(ServerPlayer... casters) {
        for (var caster : casters) {
            PlayerChants.interrupt(caster, false);
            caster.serverLevel().getEntitiesOfClass(CumulonimbusEntity.class, caster.getBoundingBox().inflate(384),
                    cloud -> caster.getUUID().equals(cloud.owner())).forEach(Entity::discard);
        }
    }
}
