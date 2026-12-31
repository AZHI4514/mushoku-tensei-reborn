package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.Tornado;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class PhysicalShieldGameTests {
    private static final BlockPos CENTRE = new BlockPos(13, 5, 16);

    private static Vec3 centre(GameTestHelper h) {
        return Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
    }

    private static ConfinementView shield(GameTestHelper h, Vec3 pos) {
        var level = h.getLevel();
        var view = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(), pos,
                level.getGameTime() - 1000000L, Stage.SEALED, ConfinementView.PHYSICAL_SHIELD, 0);
        ConfinementData.publish(level, view);
        return view;
    }

    @GameTest(template = "gametest_exodus")
    public static void sensesCrossBothSealsButStoneAndMovementStillBlock(GameTestHelper h) {
        var at = centre(h);
        var level = h.getLevel();
        var target = player(h, at.add(0, 0, 7), Spell.WATER, SILENT);
        var conditions = TargetingConditions.forNonCombat().range(16);
        var wall = BlockPos.containing(at).above().south(5);
        for (boolean physical : List.of(false, true)) {
            var view = physical ? shield(h, at) : seal(h, at, UUID.randomUUID());
            try {
                for (var mob : List.of(h.spawn(EntityType.ZOMBIE, CENTRE), h.spawn(EntityType.WOLF, CENTRE))) {
                    mob.setPos(at);
                    h.assertTrue(mob.hasLineOfSight(target) && conditions.test(mob, target),
                            "Seal hid player from " + mob.getType() + " physical=" + physical);
                    level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                    mob.getSensing().tick();
                    h.assertTrue(!conditions.test(mob, target), "Saw through real stone");
                    level.removeBlock(wall, false);
                    mob.getSensing().tick();
                    h.assertTrue(conditions.test(mob, target), "Did not reacquire player");
                    mob.move(MoverType.SELF, new Vec3(0, 0, 8));
                    h.assertTrue(view.equals(ConfinementData.inside(mob)) && mob.getZ() > at.z + 3,
                            "Visible target let mob escape or froze it in place");
                    mob.discard();
                }
                target.move(MoverType.PLAYER, new Vec3(0, 0, -5));
                target.move(MoverType.PLAYER, new Vec3(0, 0, 5));
                h.assertTrue(view.equals(ConfinementData.inside(target)), "Entry/reversal incorrect");
                target.setPos(at.add(0, 0, 7));
            } finally {
                level.removeBlock(wall, false);
                remove(h, view);
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void blocksBlowsArrowsAndBlastsInBothDirections(GameTestHelper h) {
        var at = centre(h);
        var level = h.getLevel();
        var view = shield(h, at);
        try {
            for (int sign : new int[]{-1, 1}) {
                var enemy = h.spawn(EntityType.ZOMBIE, CENTRE);
                enemy.setPos(at.add(0, 0, 4 - sign));
                var victim = pig(h, at.add(0, 0, 4 + sign));
                var attacker = player(h, enemy.position(), Spell.WATER, SILENT);
                attacker.attack(victim);
                h.assertTrue(!victim.hurt(level.damageSources().mobAttack(enemy), 3)
                        && victim.getHealth() == 10, "Melee crossed shield " + sign);
                var p = enemy.position().add(0, .5, 0);
                var arrow = new Arrow(level, p.x, p.y, p.z, new ItemStack(Items.ARROW), null);
                arrow.setOwner(enemy);
                arrow.setNoGravity(true);
                arrow.setDeltaMovement(0, 0, sign * 3);
                h.assertTrue(level.addFreshEntity(arrow), "Missing arrow");
                level.tickNonPassenger(arrow);
                h.assertTrue(victim.getHealth() == 10 && Math.abs(arrow.getZ() - at.z - 4) < .4,
                        "Arrow failed to stop at shield " + sign + " z=" + (arrow.getZ() - at.z));
                arrow.discard();
                level.explode(null, p.x, p.y, p.z, 2, Level.ExplosionInteraction.NONE);
                h.assertTrue(victim.getHealth() == 10 && victim.getDeltaMovement().lengthSqr() == 0
                        && view.equals(ConfinementData.get(level).find(view.id())), "Blast crossed or broke shield");
                enemy.setPos(victim.position().add(1, 0, 0));
                h.assertTrue(victim.hurt(level.damageSources().mobAttack(enemy), 3)
                        && victim.getHealth() == 7, "Blocked same-side combat");
                enemy.discard();
                victim.discard();
            }
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void beginnerWaterHitsAcrossBothFacesWithoutOpening(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        try {
            for (int start : new int[]{0, -8}) {
                var caster = player(h, at.add(0, 0, start), Spell.WATER, SILENT);
                var victim = h.spawn(EntityType.VILLAGER, CENTRE.south(7));
                victim.setNoAi(true);
                victim.setNoGravity(true);
                PlayerChants.start(caster);
                advance(caster, ChantMode.SILENT.timing(Spell.Rank.BEGINNER).chantTicks());
                var level = h.getLevel();
                var shots = level.getEntitiesOfClass(WaterBallEntity.class, caster.getBoundingBox().inflate(3),
                        ball -> ball.getOwner() == caster);
                h.assertTrue(shots.size() == 1 && caster.getData(PlayerMana.MANA) == 96, "Water cast failed");
                var ball = shots.getFirst();
                for (int i = 0; i < 25 && !ball.isRemoved(); ++i) level.tickNonPassenger(ball);
                h.assertTrue(victim.getHealth() == 14 && view.equals(ConfinementData.get(level).find(view.id())),
                        "Beginner water stopped or opened shield from " + start);
                victim.discard();
                ball.discard();
            }
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void paidShieldPersistsAndOnlyItsOwnRecastOpensIt(GameTestHelper h) {
        var level = h.getLevel();
        var at = centre(h);
        var caster = player(h, at.add(0, 6, 0), Spell.PHYSICAL_SHIELD, ChantMastery.EMPTY);
        level.setBlockAndUpdate(BlockPos.containing(at).below(), Blocks.STONE.defaultBlockState());
        caster.setXRot(90);
        var data = ConfinementData.get(level);
        PlayerChants.start(caster);
        advance(caster, 100);
        PlayerChants.interrupt(caster);
        h.assertTrue(data.at(at.add(0, 1, 0)) == null && caster.getData(PlayerMana.MANA) == 100, "Cancel charged");
        PlayerChants.start(caster);
        caster.setXRot(0);
        advance(caster, 160);
        var view = data.at(at.add(0, 1, 0));
        h.assertTrue(view != null && view.physical() && view.origin().distanceTo(at) < .001
                && caster.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(caster).practice(Spell.School.BARRIER) == 1,
                "Wrong shield site, type, price or practice");
        var other = seal(h, at.add(8, 0, 0), UUID.randomUUID());
        try {
            var restored = ConfinementData.load(data.save(new CompoundTag(), level.registryAccess()), view.dimension());
            h.assertTrue(view.equals(restored.find(view.id())) && other.equals(restored.find(other.id())),
                    "Mixed old and new seals did not survive reload");
            for (boolean physical : List.of(true, false)) {
                var wrong = player(h, (physical ? other : view).origin().add(0, 0, -7),
                        physical ? Spell.PHYSICAL_SHIELD : Spell.CONFINEMENT, SILENT);
                PlayerChants.start(wrong);
                advance(wrong, 14);
                h.assertTrue(wrong.getData(PlayerMana.MANA) == 100 && data.find(view.id()) != null
                        && data.find(other.id()) != null, "Cross-opened another kind of seal");
            }
            var opener = player(h, at, Spell.PHYSICAL_SHIELD, SILENT);
            PlayerChants.start(opener);
            advance(opener, 6);
            h.assertTrue(data.find(view.id()) == null && opener.getData(PlayerMana.MANA) == 88
                    && data.find(other.id()) != null, "Recast must open just the paid shield");
        } finally {
            remove(h, view);
            remove(h, other);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void attackLocksAtStartAndOpensOnlyOnSuccess(GameTestHelper h) {
        var at = centre(h);
        var level = h.getLevel();
        var data = ConfinementData.get(level);
        var near = shield(h, at);
        var far = shield(h, at.add(0, 0, 10));
        var caster = player(h, at.add(0, 0, -8), Spell.SONIC_BOOM, ChantMastery.EMPTY);
        try {
            var spell = SpellData.catalog().find(Spell.SONIC_BOOM);
            var wall = BlockPos.containing(at).above().north(6);
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            h.assertTrue(ConfinementCast.attackTarget(caster, spell) == null, "Aimed through stone");
            level.removeBlock(wall, false);
            h.assertTrue(near.id().equals(ConfinementCast.attackTarget(caster, spell)), "Missed first shield");
            PlayerChants.start(caster);
            advance(caster, 100);
            PlayerChants.interrupt(caster);
            h.assertTrue(data.find(near.id()) != null && caster.getData(PlayerMana.MANA) == 100, "Cancelled break");
            PlayerChants.start(caster);
            caster.setYRot(180);
            advance(caster, 159);
            h.assertTrue(data.find(near.id()) != null, "Opened before success");
            advance(caster, 1);
            h.assertTrue(data.find(near.id()) == null && data.find(far.id()) != null
                    && caster.getData(PlayerMana.MANA) == 85, "Paid attack failed to break only initial target");
        } finally {
            remove(h, near);
            remove(h, far);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void insideAttackAndSupportAreDistinct(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        var level = h.getLevel();
        var data = ConfinementData.get(level);
        try {
            var support = player(h, at, Spell.DEEP_MIST, SILENT);
            PlayerChants.start(support);
            advance(support, 6);
            h.assertTrue(support.getData(PlayerMana.MANA) == 85 && data.find(view.id()) != null,
                    "Mist was silenced or broke the shield");
            var caster = player(h, at, Spell.STONE_CANNON, SILENT);
            PlayerChants.start(caster);
            advance(caster, 6);
            h.assertTrue(data.find(view.id()) == null && caster.getData(PlayerMana.MANA) == 88,
                    "Inside Intermediate attack did not open the shield");
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "shield_water")
    public static void waterShieldCanRiseAcrossPhysicalShield(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        var caster = player(h, at.add(0, 0, 3), Spell.WATER_SHIELD, SILENT);
        try {
            h.setBlock(CENTRE.south(5).below(), Blocks.STONE);
            PlayerChants.start(caster);
            advance(caster, 5);
            var level = h.getLevel();
            var screens = level.getEntitiesOfClass(WaterShieldEntity.class, caster.getBoundingBox().inflate(6));
            h.assertTrue(screens.size() == 1 && caster.getData(PlayerMana.MANA) == 96
                    && view.equals(ConfinementData.get(level).find(view.id())), "Water shield blocked by physical shield");
            screens.getFirst().discard();
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "shield_sky")
    public static void clearTornadoLeavesLocalSquallAndHealingModesAlone(GameTestHelper h) {
        var at = centre(h);
        var level = h.getLevel();
        var view = shield(h, at);
        var caster = player(h, at, Spell.SQUALL, SILENT);
        var catalog = SpellData.catalog();
        var weather = TornadoWeather.get(level);
        var before = TornadoWeather.Weather.capture(level);
        var column = caster.getBoundingBox().inflate(15, 380, 15);
        try {
            h.setBlock(CENTRE.south(9).below(), Blocks.STONE);
            caster.setXRot((float) Math.toDegrees(Math.atan2(caster.getEyeHeight(), 9)));
            for (String id : List.of(Spell.TORNADO, Spell.EX_HEALING, Spell.HEALING)) {
                SpellCommands.grant(caster, catalog.find(id));
                PlayerSpells.editBar(caster, ResourceLocation.parse(id), true);
            }
            PlayerChants.start(caster);
            advance(caster, 8);
            h.assertTrue(CumulonimbusEntity.exposure(caster) == StormRain.Exposure.SQUALL
                    && caster.getData(PlayerMana.MANA) == 75, "Local Squall did not start inside the shield");
            PlayerSpells.select(caster, Optional.of(ResourceLocation.parse(Spell.TORNADO)));
            PlayerChants.start(caster, SpellMode.SELF);
            h.assertTrue(!PlayerChants.active(caster), "Tornado accepted a healing mode");
            PlayerChants.start(caster, SpellMode.CLEAR);
            h.assertTrue(PlayerChants.active(caster) && Spell.TORNADO.equals(PlayerSpells.current(caster).selected()),
                    "Missing CLEAR session, selected " + PlayerSpells.current(caster).selected());
            advance(caster, 400);
            var sky = TornadoView.of(level);
            // The quantized game look vector does not pass exactly through the block centre.
            var look = caster.getLookAngle();
            var expected = caster.getEyePosition().add(look.scale((at.y - caster.getEyeY()) / look.y));
            h.assertTrue(sky.mode() == SpellMode.CLEAR && !level.isRaining()
                    && BlockPos.containing(expected).equals(h.absolutePos(CENTRE.south(9)))
                    && sky.origin().distanceTo(expected) < 1e-6
                    && CumulonimbusEntity.exposure(caster) == StormRain.Exposure.SQUALL
                    && caster.getData(PlayerMana.MANA) == 25,
                    "Clear Tornado " + sky + " relative=" + sky.origin().subtract(at)
                            + " local=" + CumulonimbusEntity.exposure(caster)
                            + " rain=" + level.isRaining() + " mana=" + caster.getData(PlayerMana.MANA)
                            + " skyAccess=" + level.canSeeSky(h.absolutePos(CENTRE.south(9))));
            for (String id : List.of(Spell.EX_HEALING, Spell.HEALING)) {
                boolean full = id.equals(Spell.EX_HEALING);
                PlayerSpells.select(caster, Optional.of(ResourceLocation.parse(id)));
                caster.setHealth(1);
                PlayerChants.start(caster, SpellMode.SNOW);
                h.assertTrue(!PlayerChants.active(caster), "Healing accepted a weather mode");
                PlayerChants.start(caster, SpellMode.SELF);
                advance(caster, full ? 160 : 100);
                h.assertTrue(caster.getHealth() == (full ? caster.getMaxHealth() : 7)
                        && caster.getData(PlayerMana.MANA) == (full ? 13 : 9)
                        && TornadoView.of(level) == sky, "Wrong healing or weather after switching to " + id);
            }
            h.assertTrue(view.equals(ConfinementData.get(level).find(view.id())), "Utility spell opened shield");
        } finally {
            weather.update(level, level.getGameTime() + Tornado.LIFETIME);
            for (var cloud : level.getEntitiesOfClass(CumulonimbusEntity.class, column,
                    c -> caster.getUUID().equals(c.owner()))) cloud.discard();
            remove(h, view);
        }
        h.assertTrue(before.equals(TornadoWeather.Weather.capture(level)), "Previous weather lost");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "shield_melee")
    public static void iceBladeCannotCutAcrossEitherFace(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        try {
            for (int sign : new int[]{-1, 1}) {
                var caster = player(h, at.add(0, 0, 4 - sign), Spell.ICE_BLADE, SILENT);
                var victim = pig(h, at.add(0, 0, 4 + sign));
                PlayerChants.start(caster);
                advance(caster, 5);
                h.assertTrue(IceBladeCast.active(caster), "Missing paid blade");
                caster.attack(victim);
                // The blade handler can also run before the generic melee listener.
                IceBladeCast.attack(new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(caster, victim));
                h.assertTrue(victim.getHealth() == 10 && view.equals(ConfinementData.get(h.getLevel()).find(view.id())),
                        "Ice Blade crossed physical shield " + sign);
                victim.setPos(caster.position().add(1, 0, 0));
                caster.attack(victim);
                h.assertTrue(victim.getHealth() == 4, "Blocked swing consumed the same-side hit " + sign);
                victim.discard();
            }
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "shield_aim")
    public static void supportRaysSeeGroundBeyondShield(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        var caster = player(h, at, Spell.WATERFALL, SILENT);
        var ground = h.absolutePos(CENTRE.south(9).below());
        var level = h.getLevel();
        try {
            level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            caster.setXRot((float) Math.toDegrees(Math.atan2(caster.getEyeHeight(), 9)));
            h.assertTrue(ground.above().equals(Waterfalls.aim(caster)), "Waterfall locked on the physical shield");
            h.assertTrue(ground.above().north().west().equals(IcePillarData.aim(caster)),
                    "Ice Pillar lost the far ground to a physical shield");
            PlayerChants.start(caster);
            advance(caster, 6);
            h.assertTrue(Waterfalls.get(level).supplying(ground.above(), level.getGameTime())
                    && view.equals(ConfinementData.get(level).find(view.id())), "Paid waterfall lost outlet or broke shield");
        } finally {
            remove(h, view);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "shield_splash")
    public static void splashCrossesShieldButStopsAtStone(GameTestHelper h) {
        var at = centre(h);
        var view = shield(h, at);
        var caster = player(h, at, Spell.WATER_SPLASH, SILENT);
        var victim = pig(h, at.add(0, 0, 6));
        var hidden = pig(h, at.add(3, 0, 6));
        try {
            h.setBlock(CENTRE.south(2).below(), Blocks.STONE);
            h.setBlock(CENTRE.south(5).east(2), Blocks.STONE);
            caster.setXRot((float) Math.toDegrees(Math.atan2(caster.getEyeHeight(), 2)));
            PlayerChants.start(caster);
            advance(caster, 6);
            h.assertTrue(WaterFilm.wet(victim) && !WaterFilm.wet(hidden), "Splash confused shield with stone");
            h.assertTrue(view.equals(ConfinementData.get(h.getLevel()).find(view.id())), "Splash broke physical shield");
        } finally {
            remove(h, view);
            victim.discard();
            hidden.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "zero_seal")
    public static void absoluteZeroLocksOnlyTheNearestOfBothKinds(GameTestHelper h) {
        var at = centre(h);
        var data = ConfinementData.get(h.getLevel());
        for (boolean closerShield : List.of(false, true)) {
            var caster = player(h, at, Spell.ABSOLUTE_ZERO, SILENT);
            PlayerMana.setCap(caster, 300);
            PlayerMana.fill(caster);
            var wall = shield(h, at.add(0, 0, closerShield ? -8 : -14));
            var prison = seal(h, at.add(0, 0, closerShield ? 14 : 8), UUID.randomUUID());
            var near = closerShield ? wall : prison;
            var far = closerShield ? prison : wall;
            try {
                h.setBlock(CENTRE.north(3).above(), Blocks.OBSIDIAN);
                h.setBlock(CENTRE.south(3).above(), Blocks.OBSIDIAN);
                PlayerChants.start(caster);
                advance(caster, 19);
                h.assertTrue(data.find(near.id()) != null && data.find(far.id()) != null, "Premature unseal");
                caster.setPos(at.add(0, 0, closerShield ? 4 : -4));
                advance(caster, 1);
                h.assertTrue(data.find(near.id()) == null && data.find(far.id()) != null
                        && caster.getData(PlayerMana.MANA) == 150, "Wrong nearest origin, physical=" + closerShield);
            } finally {
                remove(h, wall);
                remove(h, prison);
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void shippedBreakersAndOverlappingPrisonStayDistinct(GameTestHelper h) {
        var attacks = Set.of(Spell.WATER_CANNON, Spell.ICE_LANCE, Spell.ABSOLUTE_ZERO,
                Spell.ICICLE_BREAK, Spell.ICICLE_FIELD, Spell.ICICLE_EDGE, Spell.BLIZZARD,
                Spell.STORM, Spell.LIGHTNING, Spell.SONIC_BOOM, Spell.SONIC_BLAST, Spell.EX_FLAME, Spell.EXODUS,
                Spell.FLAMETHROWER, Spell.PILLAR, Spell.STONE_CANNON, Spell.HEDGEHOG, Spell.SANDSTORM);
        var catalog = SpellData.catalog();
        for (var spell : catalog.all()) {
            h.assertTrue(Confinement.breaksShield(spell) == attacks.contains(spell.id()),
                    "Wrong shield eligibility for " + spell.id());
        }
        // Keep the 32-block ray and both endpoints inside the 39-block template.
        var at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 5, 37)));
        var view = shield(h, at);
        var prison = seal(h, at.add(6, 0, 0), UUID.randomUUID());
        try {
            var caster = player(h, at.add(3, 0, 0), Spell.SONIC_BOOM, SILENT);
            h.assertTrue(ConfinementData.silenced(caster), "Shield hid stronger prison");
            PlayerChants.start(caster);
            h.assertTrue(!PlayerChants.active(caster), "Bypassed King restriction");
            caster.setPos(at.add(0, 0, -36));
            h.assertTrue(h.getLevel().getBlockState(caster.blockPosition()).isAir()
                    && h.getLevel().getBlockState(caster.blockPosition().above()).isAir(), "Blocked range origin");
            var attack = catalog.find(Spell.SONIC_BOOM);
            h.assertTrue(view.id().equals(ConfinementCast.attackTarget(caster, attack)), "Missed exact range");
            caster.setPos(at.add(0, 0, -36.001));
            h.assertTrue(ConfinementCast.attackTarget(caster, attack) == null, "Extended attack range");
        } finally {
            remove(h, prison);
            remove(h, view);
        }
        h.succeed();
    }
}
