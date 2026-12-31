package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.Blizzard;
import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.core.Healing;
import com.azhi.mushoku.magic.core.DeepMist;
import com.azhi.mushoku.magic.core.Flood;
import com.azhi.mushoku.magic.core.IceLance;
import com.azhi.mushoku.magic.core.IceSmash;
import com.azhi.mushoku.magic.core.IceBlade;
import com.azhi.mushoku.magic.core.IcicleBreak;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.WindBlast;
import com.azhi.mushoku.magic.core.SonicBlast;
import com.azhi.mushoku.magic.core.IcicleEdge;
import com.azhi.mushoku.magic.core.IcicleField;
import com.azhi.mushoku.magic.core.AbsoluteZero;
import com.azhi.mushoku.magic.core.IceFortress;
import com.azhi.mushoku.magic.core.IcePillar;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.WaterArrow;
import com.azhi.mushoku.magic.core.WaterShield;
import com.azhi.mushoku.magic.core.WaterBallFlight;
import com.azhi.mushoku.magic.core.WaterCannon;
import com.azhi.mushoku.magic.core.WaterSplash;
import com.azhi.mushoku.magic.core.Waterfall;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.magic.core.earth.PillarPlan;
import com.azhi.mushoku.magic.core.earth.RockBullet;
import com.azhi.mushoku.magic.core.earth.StoneCannon;
import com.azhi.mushoku.magic.core.Tornado;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import com.azhi.mushoku.magic.core.fire.ExFlame;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.fire.FireRing;
import com.azhi.mushoku.magic.core.fire.Fireball;
import com.azhi.mushoku.magic.core.fire.FireballBloom;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.core.fire.Flamethrower;
import com.azhi.mushoku.magic.core.fire.HeatHand;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.azhi.mushoku.magic.runtime.DeepMistField;
import com.azhi.mushoku.magic.runtime.EarthRise;
import com.azhi.mushoku.magic.runtime.StormRain;
import java.math.BigDecimal;
import java.util.List;
import net.minecraft.network.chat.Component;

import static com.azhi.mushoku.client.ui.TextbookTooltip.*;

/** Pairs follow each spell's actual hit model. No estimates of armour, vanilla fire or terrain damage. */
record BookEffects(Component left, Component right) {
    private static final int WALL_HEIGHT = height(FortressPlan.Mode.WALL);
    private static final int DOME_HEIGHT = height(FortressPlan.Mode.FORTRESS);

    private static int height(FortressPlan.Mode mode) {
        return FortressPlan.columns(mode).stream().mapToInt(FortressPlan.Column::top).max().orElseThrow();
    }

    static List<BookEffects> rows(SpellView.Entry spell) {
        return switch (spell.id()) {
            case Spell.ICE_BLADE -> List.of(
                    row(value("damage", IceBlade.DAMAGE, DAMAGE), time("duration", IceBlade.DURATION_TICKS)),
                    row(text("melee").withColor(RANGE), text("same_target").withColor(LABEL)),
                    row(text("virtual_blade").withColor(DETAIL), text("slot_cancel").withColor(LABEL)));
            case Spell.ICE_SMASH -> List.of(
                    hit(IceSmash.DAMAGE, IceSmash.RANGE),
                    projectile(IceSmash.RADIUS, IceSmash.SPEED),
                    row(time("ice_fade", IceSmash.BLOOM_TICKS), Component.empty()));
            case Spell.WATER_ARROW -> List.of(
                    hit(WaterArrow.DAMAGE, WaterArrow.RANGE),
                    row(blocks("arrow_length", WaterArrow.LENGTH), speed(WaterArrow.SPEED)));
            case Spell.WATER_SHIELD -> List.of(
                    row(blocks("shield_offset", WaterShield.OFFSET), blocks("wall_width", WaterShield.WIDTH)),
                    row(blocks("shield_height", WaterShield.HEIGHT), time("duration", WaterShield.DURATION)));
            case Spell.WATER -> List.of(
                    hit(WaterBallFlight.DAMAGE, WaterBallFlight.RANGE),
                    row(speed(WaterBallFlight.SPEED), time("lifetime", WaterBallFlight.MAX_AGE_TICKS)));
            case Spell.WATER_CANNON -> List.of(
                    hit(WaterCannon.DAMAGE, WaterCannon.RANGE),
                    projectile(WaterCannon.RADIUS, WaterCannon.SPEED),
                    row(blocks("wind_push", WaterCannon.PUSH_BLOCKS), power(WaterCannon.POWER)));
            case Spell.WATERFALL -> List.of(
                    row(blocks("range", Waterfall.RANGE), time("outflow", Waterfall.DURATION)),
                    row(blocks("per_level", Waterfall.SPREAD), text("no_damage").withColor(DETAIL)));
            case Spell.FLOOD -> List.of(
                    row(blocks("range", Flood.RANGE), blocks("max_width", Flood.WIDTH)),
                    row(blocks("depth", Flood.DEPTH), time("hold", Flood.HOLD)));
            case Spell.DEEP_MIST -> List.of(
                    row(blocks("radius", DeepMist.RADIUS), time("duration", DeepMist.LIFETIME)),
                    row(blocks("above", DeepMistField.ABOVE), blocks("below", DeepMistField.BELOW)),
                    row(time("spread", DeepMist.SPREAD), time("fade", DeepMist.DISSIPATE)),
                    row(blocks("detection", DeepMistField.DETECTION_DISTANCE), Component.empty()));
            case Spell.WATER_SPLASH -> List.of(
                    row(blocks("range", WaterSplash.RANGE), blocks("radius", WaterSplash.RADIUS)),
                    row(time("water_film", WaterSplash.DURATION), time("wet_freeze", WaterSplash.FREEZE)));
            case Spell.ICICLE_FIELD -> List.of(
                    row(value("freeze_damage", IcicleField.DAMAGE, DAMAGE), time("hit_interval", IcicleField.DAMAGE_INTERVAL)),
                    row(blocks("range", IcicleField.RANGE), blocks("radius", IcicleField.RADIUS)),
                    row(blocks("field_height", IcicleField.HEIGHT), time("duration", IcicleField.DURATION)));
            case Spell.ABSOLUTE_ZERO -> List.of(
                    row(blocks("radius", AbsoluteZero.RADIUS), time("freeze_duration", AbsoluteZero.DURATION)),
                    row(field("damage", Component.literal("—"), DETAIL), Component.empty()));
            case Spell.ICE_FORTRESS -> List.of(
                    row(blocks("ice_width", IceFortress.WIDTH), blocks("ice_height", IceFortress.HEIGHT)),
                    row(blocks("ice_thickness", IceFortress.THICKNESS), blocks("range", IceFortress.RANGE)),
                    row(time("duration", IceFortress.DURATION), Component.empty()));
            case Spell.ICICLE_BREAK -> List.of(
                    hit(IcicleBreak.DAMAGE, IcicleBreak.RANGE),
                    row(value("icicles", IcicleBreak.SHARDS, DETAIL), speed(IcicleBreak.SPEED)),
                    row(power(IcicleBreak.POWER), Component.empty()));
            case Spell.ICE_LANCE -> List.of(
                    hit(IceLance.DAMAGE, IceLance.RANGE),
                    row(blocks("field_height", IceLance.HEIGHT), time("lance_frost", IceLance.FROST_TICKS)));
            case Spell.ICICLE_EDGE -> List.of(
                    pierce(IcicleEdge.DAMAGE, IcicleEdge.RANGE),
                    row(blocks("blade", IcicleEdge.WIDTH), speed(IcicleEdge.SPEED)));
            case Spell.ICE_PILLAR -> List.of(
                    row(field("ice_pillar_size", text("prism", IcePillar.WIDTH, IcePillar.WIDTH, IcePillar.HEIGHT), RANGE),
                            blocks("range", IcePillar.RANGE)),
                    row(time("rise", IcePillar.RISE_TICKS), time("duration", IcePillar.DURATION)));
            case Spell.BLIZZARD -> List.of(
                    area(Blizzard.DAMAGE, Blizzard.RANGE),
                    row(time("flight", Blizzard.FLIGHT), time("duration", Blizzard.END)),
                    row(value("shards", Blizzard.SHARDS, DETAIL), speed((double) Blizzard.RANGE / Blizzard.FLIGHT)));
            case Spell.SQUALL -> List.of(
                    row(blocks("range", StormParams.SQUALL.range()), blocks("rain_radius", StormParams.SQUALL.radius())),
                    row(time("duration", StormParams.SQUALL_RAIN_TICKS),
                            field("slow", text("percent", number(-100 * StormRain.SPEED_MODIFIER)), DETAIL)));
            case Spell.STORM -> storm(StormParams.DEFAULT, false);
            case Spell.LIGHTNING -> storm(StormParams.LIGHTNING, true);
            case Spell.BURNING_PLACE -> List.of(
                    row(field("contacts", text("hits", number(FireRing.CONTACT_DAMAGE), FireRing.MAX_CONTACTS), DAMAGE),
                            value("cap", FireRing.CONTACT_DAMAGE * FireRing.MAX_CONTACTS, DAMAGE)),
                    row(blocks("radius", FireRing.RADIUS), time("duration", FireRing.DURATION)),
                    row(burn(FireRing.BURN_SECONDS), time("pulse", FireRing.CONTACT_INTERVAL)));
            case Spell.FIREBALL -> List.of(
                    hit(Fireball.DAMAGE, Fireball.RANGE),
                    projectile(Fireball.RADIUS, Fireball.SPEED),
                    row(burn(Fireball.BURN_SECONDS), value("fireworks", 0, DAMAGE)),
                    row(time("bloom", FireballBloom.TICKS), value("sparks", FireballBloom.SPARKS, DETAIL)));
            case Spell.HEAT_HAND -> List.of(
                    row(blocks("melt_range", HeatHand.RANGE), blocks("melt_radius", HeatHand.MELT_RADIUS)),
                    row(blocks("warm_radius", HeatHand.RADIUS), time("warm_duration", HeatHand.DURATION)));
            case Spell.WIND_BLAST -> List.of(
                    row(blocks("dash_distance", WindBlast.DISTANCE), blocks("dash_height", WindBlast.HEIGHT)),
                    row(field("fall_from", text("last_launch"), RANGE), Component.empty()));
            case Spell.SONIC_BOOM -> List.of(
                    pierce(SonicBoom.DAMAGE, SonicBoom.RANGE),
                    row(blocks("wave_width", 2 * SonicBoom.HALF_SPAN), speed(SonicBoom.SPEED)),
                    row(blocks("wind_push", SonicBoom.PUSH_BLOCKS), Component.empty()));
            case Spell.FLAME_SLICE -> List.of(
                    pierce(FlameSlice.DAMAGE, FlameSlice.RANGE),
                    row(blocks("blade", 2 * FlameSlice.HALF_SPAN), speed(FlameSlice.SPEED)));
            case Spell.FLAMETHROWER -> List.of(
                    area(Flamethrower.DAMAGE, Flamethrower.RANGE),
                    row(field("angle", text("degrees", Flamethrower.ANGLE), RANGE), time("flight", Flamethrower.FLIGHT)),
                    row(blocks("end_height", Flamethrower.HEIGHT), Component.empty()));
            case Spell.EX_FLAME -> List.of(
                    area(ExFlame.DAMAGE, ExFlame.RANGE),
                    projectile(ExFlame.RADIUS, ExFlame.SPEED),
                    row(blocks("radius", ExFlame.AREA), burn(ExFlame.BURN_SECONDS)),
                    row(power(ExFlame.EXPLOSION_POWER), Component.empty()));
            case Spell.EXODUS -> List.of(
                    pierce(ExodusFlame.DAMAGE, ExodusFlame.RANGE),
                    projectile(ExodusFlame.RADIUS, ExodusFlame.SPEED),
                    row(blocks("fire_radius", ExodusFlame.SEA_RADIUS), time("spread", ExodusFlame.SPREAD_TICKS)),
                    row(power(ExodusFlame.EXPLOSION_POWER), Component.empty()));
            case Spell.ROCK_BULLET -> List.of(
                    hit(RockBullet.DAMAGE, RockBullet.RANGE),
                    projectile(RockBullet.RADIUS, RockBullet.SPEED));
            case Spell.LANCE -> {
                int side = (int) Math.sqrt(LancePlan.COLUMNS.size());
                yield List.of(
                        row(field("size", text("prism", side, side, LancePlan.HEIGHT), RANGE),
                                value("blocks", LancePlan.COLUMNS.size() * LancePlan.HEIGHT, RANGE)),
                        row(time("rise", LancePlan.TICKS), permanent()),
                        row(value("refund", spell.mana(), MANA), Component.empty()));
            }
            case Spell.STONE_CANNON -> List.of(
                    pierce(StoneCannon.DAMAGE, StoneCannon.RANGE),
                    projectile(StoneCannon.RADIUS, StoneCannon.SPEED));
            case Spell.PILLAR -> List.of(
                    area(PillarPlan.DAMAGE, PillarPlan.RANGE),
                    row(blocks("diameter", 2 * PillarPlan.RADIUS), blocks("drop", PillarPlan.HEIGHT)),
                    row(time("gather", PillarPlan.GATHER), time("fall", PillarPlan.LAST_FALL - PillarPlan.GATHER)));
            case Spell.FORTRESS -> List.of(
                    row(blocks("wall_width", 2 * FortressPlan.RADIUS + 1), blocks("wall_height", WALL_HEIGHT)),
                    row(blocks("dome_radius", FortressPlan.RADIUS), blocks("dome_height", DOME_HEIGHT)),
                    row(blocks("offset", FortressPlan.WALL_DISTANCE), time("rise_cap", EarthRise.MOTION_TICKS)),
                    row(permanent(), Component.empty()));
            case Spell.SONIC_BLAST -> List.of(
                    area(SonicBlast.DAMAGE, SonicBlast.RANGE),
                    row(blocks("max_width", SonicBlast.WIDTH), speed(SonicBlast.SPEED)),
                    row(value("wall_layers", SonicBlast.LAYERS, DETAIL), blocks("blast_lift", SonicBlast.LIFT_BLOCKS)));
            case Spell.TORNADO -> List.of(
                    row(blocks("range", Tornado.RANGE), time("duration", Tornado.LIFETIME)),
                    row(field("weather_scope", text("overworld"), DETAIL), Component.empty()));
            case Spell.SANDSTORM -> List.of(
                    row(field("suffocation", text("hits", number(Sandstorm.DAMAGE), Sandstorm.MAX_HITS), DAMAGE),
                            value("cap", Sandstorm.DAMAGE * Sandstorm.MAX_HITS, DAMAGE)),
                    row(time("first_hit", Sandstorm.DELAY), time("hit_interval", Sandstorm.INTERVAL)),
                    row(blocks("range", Sandstorm.RANGE), blocks("radius", Sandstorm.RADIUS)),
                    row(blocks("sand_height", Sandstorm.HEIGHT), blocks("detection", Sandstorm.DETECTION)),
                    row(time("spread", Sandstorm.SPREAD), time("duration", Sandstorm.LIFETIME)));
            case Spell.HEDGEHOG -> List.of(
                    area(HedgehogPlan.DAMAGE, HedgehogPlan.RANGE),
                    projectile(HedgehogPlan.STONE_RADIUS, HedgehogPlan.SPEED),
                    row(blocks("thorn_radius", HedgehogPlan.AREA), time("rise", HedgehogPlan.RISE)),
                    row(time("last_rise", HedgehogPlan.LAST_RISE), time("duration", HedgehogPlan.END)));
            case Spell.HEALING -> healing(value("healed", Healing.HEALTH, RANGE));
            case Spell.EX_HEALING -> healing(field("healed", text("full_health"), RANGE));
            case Spell.PHYSICAL_SHIELD, Spell.CONFINEMENT -> List.of(
                    row(blocks("range", Confinement.RANGE), permanent()),
                    row(blocks("radius", Confinement.RADIUS), blocks("diameter", 2 * Confinement.RADIUS)),
                    row(blocks("clearance", Confinement.CLEARANCE), blocks("seal_height", Confinement.HEIGHT)));
            default -> List.of();
        };
    }

    private static List<BookEffects> healing(Component amount) {
        return List.of(row(amount, blocks("range", Healing.RANGE)),
                row(field("graft", text("minutes", Healing.MINUTES), TIME), Component.empty()));
    }

    private static List<BookEffects> storm(StormParams p, boolean lightning) {
        return List.of(
                row(field("bolt", text("hits", number(p.damage()), p.totalBolts()), DAMAGE), blocks("range", p.range())),
                row(blocks("hit_radius", p.finaleRadius()), blocks("rain_radius", p.radius())),
                row(time("strike", p.finale()), time("impact", p.finale() + CumulonimbusEntity.DAMAGE_DELAY)),
                row(time("rain", p.rainStart()), time("clear", p.clearEnd())),
                row(field("slow", text("percent", number(-100 * StormRain.SPEED_MODIFIER)), DETAIL),
                        lightning ? power(p.explosionRadius()) : Component.empty()));
    }

    private static BookEffects row(Component left, Component right) { return new BookEffects(left, right); }

    private static BookEffects hit(double damage, double range) {
        return row(value("damage", damage, DAMAGE), blocks("range", range));
    }

    private static BookEffects area(double damage, double range) {
        return row(value("area_damage", damage, DAMAGE), blocks("range", range));
    }

    private static BookEffects pierce(double damage, double range) {
        return row(value("pierce", damage, DAMAGE), blocks("range", range));
    }

    private static BookEffects projectile(double radius, double speed) {
        return row(blocks("diameter", 2 * radius), speed(speed));
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static Component value(String key, double amount, int color) {
        return field(key, Component.literal(number(amount)), color);
    }

    private static Component blocks(String key, double length) {
        return field(key, text("distance", number(length)), RANGE);
    }

    private static Component speed(double perTick) { return field("speed", text("velocity", number(perTick * 20)), RANGE); }
    private static Component time(String key, int ticks) { return field(key, seconds(ticks), TIME); }
    private static Component burn(int seconds) { return time("burn", seconds * 20); }
    private static Component power(double strength) { return value("power", strength, DAMAGE); }
    private static Component permanent() { return field("duration", text("permanent"), TIME); }
}
