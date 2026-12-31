package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementGameTests {
    static final ChantMastery SILENT = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);

    // Keep the creature, walls and the casting lane in a ticking chunk at every random template offset.
    static Vec3 site(GameTestHelper h, int y) {
        var chunk = new ChunkPos(h.absolutePos(new BlockPos(1, 1, 1)));
        return Vec3.atBottomCenterOf(chunk.getBlockAt(8, y, 10));
    }

    static ServerPlayer player(GameTestHelper h, Vec3 pos, String spell, ChantMastery mastery) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Warden"));
        SpellTestContent.prepareCaster(p);
        p.setPos(pos);
        p.setYRot(0);
        p.setXRot(0);
        var catalog = SpellData.catalog();
        var definition = catalog.find(spell);
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(definition, catalog)
                .withMastery(definition.school(), mastery));
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(spell)));
        return p;
    }

    static void advance(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    static Pig pig(GameTestHelper h, Vec3 pos) {
        var pig = EntityType.PIG.create(h.getLevel());
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setPos(pos);
        h.assertTrue(h.getLevel().addFreshEntity(pig), "No target");
        return pig;
    }

    static ConfinementView seal(GameTestHelper h, Vec3 pos, UUID owner) {
        var level = h.getLevel();
        var view = new ConfinementView(level.dimension().location(), UUID.randomUUID(), owner, pos,
                level.getGameTime() - 1000000000L, Stage.SEALED, -1, 0);
        ConfinementData.publish(level, view);
        return view;
    }

    static void remove(GameTestHelper h, ConfinementView view) {
        ConfinementData.publish(h.getLevel(), view.stage(Stage.REMOVE));
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void learnSealFixedPointAndOpenFromOutside(GameTestHelper h) {
        var pos = site(h, 64);
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Reader"));
        SpellTestContent.prepareCaster(p);
        p.setPos(pos.add(0, 0, -8));
        p.setYRot(0);
        var id = ResourceLocation.parse(Spell.CONFINEMENT);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.CONFINEMENT));
        PlayerSpells.select(p, Optional.of(id));
        var expected = p.getEyePosition().add(0, 0, 24);
        var creature = pig(h, p.getEyePosition().add(0, -.4, 8));
        PlayerChants.start(p);
        advance(p, 599);
        h.assertTrue(PlayerChants.active(p) && ConfinementData.get(h.getLevel()).all().stream()
                .noneMatch(v -> v.owner().equals(p.getUUID())), "Premature seal");
        PlayerChants.interrupt(p);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && !PlayerChants.active(p), "Cancelled seal charged");
        PlayerChants.start(p);
        creature.setPos(pos.add(1, 0, 0));
        p.setYRot(180);
        advance(p, 600);
        var view = ConfinementData.get(h.getLevel()).all().stream()
                .filter(v -> v.owner().equals(p.getUUID())).findFirst().orElse(null);
        h.assertTrue(view != null && view.origin().distanceTo(expected) < 1e-7
                && !ConfinementData.silenced(creature), "Barrier followed a creature or changed with the caster's aim");
        try {
            h.assertTrue(p.getData(PlayerMana.MANA) == 0 && PlayerSpells.current(p).practice(Spell.School.BARRIER) == 1,
                    "Expected one 100-mana payment and practice");
            PlayerMana.fill(p);
            p.setYRot(0);
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Recovery missing");
            creature.discard();
            var rescuer = player(h, pos.add(0, 0, -8), Spell.CONFINEMENT, new ChantMastery(THRESHOLD, THRESHOLD, 0));
            PlayerChants.start(rescuer);
            advance(rescuer, 239);
            h.assertTrue(PlayerChants.active(rescuer), "Shortened opening lost the empty barrier");
            advance(rescuer, 1);
            h.assertTrue(ConfinementData.get(h.getLevel()).find(view.id()) == null
                    && rescuer.getData(PlayerMana.MANA) == 0, "A stranger could not open from outside");
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void prisonerCanOpenButCannotCastOrCompleteAReleaseWindow(GameTestHelper h) {
        var pos = site(h, 82);
        var owner = player(h, pos, Spell.WATER, SILENT);
        var other = player(h, pos, Spell.WATER, new ChantMastery(THRESHOLD, 0, 0));
        var held = player(h, pos, Spell.WATER, SILENT);
        PlayerChants.start(other);
        advance(other, 40);
        PlayerChants.start(held);
        advance(held, 4);
        h.assertTrue(PlayerChants.active(other) && PlayerChants.active(held), "Missing pre-existing chants");
        var view = seal(h, pos, owner.getUUID());
        try {
            PlayerChants.interrupt(other);
            advance(held, 1);
            h.assertTrue(other.getData(PlayerMana.MANA) == 100 && held.getData(PlayerMana.MANA) == 100
                    && !PlayerChants.active(held), "In-flight magic escaped through release or last tick");
            PlayerChants.start(other);
            h.assertTrue(!PlayerChants.active(other), "Prisoner started ordinary magic");
            PlayerChants.start(owner);
            h.assertTrue(!PlayerChants.active(owner) && owner.getData(PlayerMana.MANA) == 100,
                    "Creator was allowed to start ordinary magic");
            var inside = player(h, pos, Spell.CONFINEMENT, SILENT);
            PlayerChants.start(inside);
            advance(inside, 14);
            h.assertTrue(inside.getData(PlayerMana.MANA) == 0 && ConfinementData.inside(other) == null,
                    "Prisoner cannot open from within");
            PlayerChants.start(owner);
            h.assertTrue(PlayerChants.active(owner), "Failed cast left the creator on cooldown");
            PlayerChants.interrupt(owner, false);
            PlayerChants.start(other);
            h.assertTrue(PlayerChants.active(other), "Silence persisted after unsealing");
            PlayerChants.interrupt(other, false);
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void collisionAcrossSidesCapsAndCreativeFlight(GameTestHelper h) {
        var pos = site(h, 98).add(.173, .25, -.08);
        var view = seal(h, pos, UUID.randomUUID());
        var creature = pig(h, pos);
        try {
            for (int i = 0; i < 32; i++) {
                double angle = Math.TAU * i / 32;
                creature.setPos(pos);
                creature.move(MoverType.SELF, new Vec3(6 * Math.cos(angle), 0, 6 * Math.sin(angle)));
                double distance = creature.position().distanceTo(pos);
                h.assertTrue(distance >= 3 && distance < 4, "Creature escaped or stuck at angle " + i + " distance " + distance);
            }
            creature.setPos(pos);
            creature.move(MoverType.SELF, new Vec3(0, -3, 0));
            h.assertTrue(Math.abs(creature.getY() - pos.y) < 1e-6, "Floor breach");
            creature.move(MoverType.SELF, new Vec3(0, 7, 0));
            h.assertTrue(Math.abs(creature.getBoundingBox().maxY - pos.y - 4) < 1e-6, "Ceiling breach");
            var p = player(h, pos, Spell.WATER, SILENT);
            p.move(MoverType.PLAYER, new Vec3(0, 0, 6));
            h.assertTrue(p.getZ() - pos.z < 4, "Survival crossed the shell");
            p.setPos(pos);
            p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            p.getAbilities().flying = true;
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Creative flight bypassed silence");
            p.move(MoverType.PLAYER, new Vec3(0, 6, 0));
            h.assertTrue(p.getY() > pos.y + 5 && !ConfinementData.silenced(p), "Creative flight blocked");
        } finally {
            remove(h, view);
        }
        creature.setPos(pos);
        creature.move(MoverType.SELF, new Vec3(6, 0, 0));
        h.assertTrue(creature.getX() - pos.x > 5.9, "Invisible collision after removal");
        creature.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void savedSealOutlastsExplosionAndBlocksTeleport(GameTestHelper h) {
        var pos = site(h, 116);
        var level = h.getLevel();
        var view = seal(h, pos, UUID.randomUUID());
        try {
            level.explode(null, pos.x + 4, pos.y + 1, pos.z, 3, Level.ExplosionInteraction.NONE);
            var data = ConfinementData.get(level);
            var restored = ConfinementData.load(data.save(new CompoundTag(), level.registryAccess()), level.dimension().location());
            h.assertTrue(view.equals(restored.find(view.id())), "Lost old seal, owner or origin after blast and save");
            var p = player(h, pos, Spell.WATER, SILENT);
            var fruit = new EntityTeleportEvent.ChorusFruit(p, pos.x + 8, pos.y, pos.z);
            var portal = new EntityTravelToDimensionEvent(p, Level.NETHER);
            h.assertTrue(NeoForge.EVENT_BUS.post(fruit).isCanceled() && NeoForge.EVENT_BUS.post(portal).isCanceled(),
                    "Fruit or portal escaped prison");
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void oneBlockClearanceStillConfinesFourBlocksHigh(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(h, site(h, 238), Spell.CONFINEMENT, SILENT);
        // A miss fixes the disk exactly at eye height. Align its rim and ceiling with block faces.
        p.setPos(p.getX() - .5, 238.0 - p.getEyeHeight(), p.getZ());
        var origin = p.getEyePosition().add(0, 0, 24);
        h.assertTrue(origin.y == 238 && origin.x == Math.floor(origin.x), "Misaligned test eye position");
        var at = BlockPos.containing(origin);
        var roof = at.offset(2, 1, 0);
        var lateRoof = at.offset(-2, 1, 0);
        var tangent = at.east(4);
        var data = ConfinementData.get(level);
        try {
            level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(tangent, Blocks.STONE.defaultBlockState());
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "One block of clearance must suffice at start");
            advance(p, 13);
            level.setBlockAndUpdate(lateRoof, Blocks.STONE.defaultBlockState());
            advance(p, 1);
            var view = data.at(origin);
            h.assertTrue(view != null && view.origin().distanceTo(origin) < 1e-6
                    && p.getData(PlayerMana.MANA) == 0, "One block of clearance must suffice at settlement");
            h.assertTrue(view.contains(origin.add(3.999, 3.999, 0))
                    && !view.contains(origin.add(4.001, 2, 0)) && !view.contains(origin.add(0, 4, 0)),
                    "Invisible boundary must still follow the four-block radius and height");
            var entrant = player(h, origin.add(0, 2, 0), Spell.WATER, SILENT);
            PlayerChants.start(entrant);
            h.assertTrue(!PlayerChants.active(entrant) && ConfinementData.silenced(entrant),
                    "Ordinary magic above the placement layer bypassed silence");
            entrant.move(MoverType.PLAYER, new Vec3(0, 0, 6));
            h.assertTrue(ConfinementData.silenced(entrant), "Walked out above the drawing");
        } finally {
            data.all().stream().filter(v -> v.owner().equals(p.getUUID())).toList().forEach(v -> remove(h, v));
            for (var block : new BlockPos[] {roof, lateRoof, tangent}) level.removeBlock(block, false);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void clearanceFollowsTheSurfaceOfASlab(GameTestHelper h) {
        var level = h.getLevel();
        var origin = site(h, 248).add(0, .5, 0);
        var p = player(h, origin.add(0, 6, 0), Spell.CONFINEMENT, SILENT);
        p.setXRot(90);
        var at = BlockPos.containing(origin);
        var edge = at.offset(4, 1, 0);
        var slab = Blocks.STONE_SLAB.defaultBlockState();
        try {
            level.setBlockAndUpdate(at, slab);
            level.setBlockAndUpdate(edge, slab);
            h.assertTrue(ConfinementCast.begin(p, 14, Spell.CONFINEMENT) == null,
                    "A slab intruding halfway into the required layer must block placement");
            level.setBlockAndUpdate(edge, slab.setValue(SlabBlock.TYPE, SlabType.TOP));
            var cast = ConfinementCast.begin(p, 14, Spell.CONFINEMENT);
            h.assertTrue(cast != null && cast.preview().origin().distanceTo(origin) < .001,
                    "Exactly one block between two slabs must be clear");
        } finally {
            level.removeBlock(at, false);
            level.removeBlock(edge, false);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void obstructionOrLeavingRangeNeverCharges(GameTestHelper h) {
        var p = player(h, site(h, 132), Spell.CONFINEMENT, SILENT);
        var level = h.getLevel();
        var origin = p.getEyePosition().add(0, 0, 24);
        var edge = BlockPos.containing(origin.add(3, 0, 0));
        var wall = BlockPos.containing(origin.add(0, 0, -12));
        try {
            level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Solid block off the ray intersected the ground drawing");
            level.removeBlock(edge, false);
            for (var obstruction : new BlockPos[] {edge, wall}) {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Could not aim at free space");
                advance(p, 13);
                level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
                advance(p, 1);
                h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100,
                        "Late obstruction did not prevent settlement at " + obstruction);
                level.removeBlock(obstruction, false);
            }
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Could not retry after obstruction");
            p.setPos(p.position().add(0, 0, -.001));
            advance(p, 14);
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100
                    && ConfinementData.get(level).all().stream().noneMatch(v -> v.owner().equals(p.getUUID())),
                    "Barrier settled beyond 24 blocks");
        } finally {
            level.removeBlock(edge, false);
            level.removeBlock(wall, false);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement")
    public static void noDoubleOpeningOrReplacingRemovedSeal(GameTestHelper h) {
        var pos = site(h, 150);
        var first = player(h, pos, Spell.CONFINEMENT, SILENT);
        var second = player(h, pos.add(0, 0, -8), Spell.CONFINEMENT, SILENT);
        var view = seal(h, pos, UUID.randomUUID());
        var nearby = seal(h, pos.add(9, 0, 0), UUID.randomUUID());
        try {
            PlayerChants.start(first);
            PlayerChants.start(second);
            h.assertTrue(PlayerChants.active(first) && PlayerChants.active(second), "Missing concurrent openings");
            advance(first, 14);
            advance(second, 14);
            var data = ConfinementData.get(h.getLevel());
            h.assertTrue(data.find(view.id()) == null && nearby.equals(data.find(nearby.id()))
                    && second.getData(PlayerMana.MANA) == 100, "Stale opening consumed mana or affected another seal");
        } finally {
            remove(h, view);
            remove(h, nearby);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "confinement_boundary")
    public static void vanillaSpellGoalCannotStartOrFinishInside(GameTestHelper h) {
        var level = h.getLevel();
        var pos = site(h, 195);
        var at = BlockPos.containing(pos);
        for (int z = -8; z <= 0; z++) level.setBlockAndUpdate(at.offset(0, -1, z), Blocks.STONE.defaultBlockState());
        var mob = EntityType.EVOKER.create(level);
        mob.setPos(pos);
        var target = EntityType.VILLAGER.create(level);
        target.setPos(pos.add(0, 0, -6));
        mob.setTarget(target);
        var attack = mob.goalSelector.getAvailableGoals().stream().map(g -> g.getGoal())
                .filter(g -> g.getClass().getSimpleName().equals("EvokerAttackSpellGoal")).findFirst().orElseThrow();
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                pos, level.getGameTime(), Stage.SEALED, -1, 0);
        var area = mob.getBoundingBox().inflate(10);
        ConfinementData.publish(level, seal);
        try {
            attack.start();
            h.assertTrue(!mob.isCastingSpell(), "Evoker started magic inside seal");
            ConfinementData.publish(level, seal.stage(Stage.REMOVE));
            attack.start();
            h.assertTrue(mob.isCastingSpell(), "Evoker did not start cast outside");
            ConfinementData.publish(level, seal);
            for (int i = 0; i < 24; i++) attack.tick();
            h.assertTrue(level.getEntitiesOfClass(EvokerFangs.class, area).isEmpty(), "Evoker cast through seal");
        } finally {
            ConfinementData.publish(level, seal.stage(Stage.REMOVE));
        }
        attack.start();
        for (int i = 0; i < 24; i++) attack.tick();
        var fangs = level.getEntitiesOfClass(EvokerFangs.class, area);
        h.assertTrue(!fangs.isEmpty(), "Unsealed control did not produce real fangs");
        fangs.forEach(e -> e.discard());
        for (int z = -8; z <= 0; z++) level.removeBlock(at.offset(0, -1, z), false);
        h.succeed();
    }
}
