package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import com.azhi.mushoku.magic.core.earth.PillarPlan;
import com.azhi.mushoku.magic.core.earth.RockBullet;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import com.azhi.mushoku.magic.core.earth.StoneCannon;
import com.azhi.mushoku.magic.core.fire.ExFlame;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.fire.Fireball;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.core.fire.Flamethrower;
import com.azhi.mushoku.magic.core.storm.StormParams;

/** Closed circular prison. Input coordinates are relative to the centre of its floor. */
public final class Confinement {
    public static final int RADIUS = 4;
    /** Empty space needed above the drawing. The invisible barrier extends to HEIGHT. */
    public static final int CLEARANCE = 1;
    public static final int HEIGHT = 4;
    public static final int RANGE = 24;
    public static final double MISS = Double.POSITIVE_INFINITY;

    private Confinement() {}

    /** Wind Blast is movement even with a rank override. */
    public static boolean breakingAttack(Spell spell) {
        if (Spell.WIND_BLAST.equals(spell.effect())) return false;
        return elemental(spell) && spell.rank().compareTo(Spell.Rank.KING) >= 0;
    }

    /** Reach is also defined for utilities. Only damaging effects and Absolute Zero can open a shield. */
    public static boolean breaksShield(Spell spell) {
        if (Spell.ABSOLUTE_ZERO.equals(spell.effect())) return breakingAttack(spell);
        return elemental(spell) && spell.rank().compareTo(Spell.Rank.INTERMEDIATE) >= 0
                && switch (spell.effect()) {
                    case Spell.WATER_EFFECT, Spell.WATER_ARROW, Spell.WATER_CANNON, Spell.ICE_SMASH,
                            Spell.ICE_LANCE, Spell.ICICLE_FIELD, Spell.ICICLE_EDGE, Spell.ICICLE_BREAK,
                            Spell.BLIZZARD_EFFECT, Spell.STORM_EFFECT, Spell.LIGHTNING_EFFECT,
                            Spell.FIREBALL_EFFECT, Spell.BURNING_PLACE, Spell.FLAME_SLICE, Spell.FLAMETHROWER,
                            Spell.EX_FLAME_EFFECT, Spell.EXODUS, Spell.SONIC_BOOM, Spell.SONIC_BLAST,
                            Spell.ROCK_BULLET, Spell.STONE_CANNON, Spell.PILLAR, Spell.HEDGEHOG,
                            Spell.SANDSTORM -> true;
                    default -> false;
                };
    }

    private static boolean elemental(Spell spell) {
        return switch (spell.school()) {
            case WATER, FIRE, WIND, EARTH -> true;
            default -> false;
        };
    }

    /** Rank comes from the spell definition, reach from its effect. Self-centred effects have no aim ray. */
    public static double attackRange(Spell spell) {
        return breakingAttack(spell) ? aimedRange(spell) : 0;
    }

    public static double shieldAttackRange(Spell spell) {
        return breaksShield(spell) ? aimedRange(spell) : 0;
    }

    private static double aimedRange(Spell spell) {
        return switch (spell.effect()) {
            case Spell.LIGHTNING_EFFECT -> StormParams.LIGHTNING.range();
            case Spell.SQUALL -> StormParams.SQUALL.range();
            case Spell.STORM_EFFECT -> StormParams.DEFAULT.range();
            case Spell.WATER_ARROW -> WaterArrow.RANGE;
            case Spell.WATER_EFFECT -> WaterBallFlight.RANGE;
            case Spell.WATER_CANNON -> WaterCannon.RANGE;
            case Spell.ICE_SMASH -> IceSmash.RANGE;
            case Spell.TORNADO -> Tornado.RANGE;
            case Spell.SONIC_BLAST -> SonicBlast.RANGE;
            case Spell.ICE_FORTRESS -> IceFortress.RANGE;
            case Spell.WATER_SPLASH -> WaterSplash.RANGE;
            case Spell.WATERFALL -> Waterfall.RANGE;
            case Spell.ICICLE_FIELD -> IcicleField.RANGE;
            case Spell.ABSOLUTE_ZERO -> AbsoluteZero.RADIUS;
            case Spell.ICICLE_BREAK -> IcicleBreak.RANGE;
            case Spell.ICE_LANCE -> IceLance.RANGE;
            case Spell.ICICLE_EDGE -> IcicleEdge.RANGE;
            case Spell.ICE_PILLAR -> IcePillar.RANGE;
            case Spell.BLIZZARD_EFFECT -> Blizzard.RANGE;
            case Spell.FIREBALL_EFFECT -> Fireball.RANGE;
            case Spell.SONIC_BOOM -> SonicBoom.RANGE;
            case Spell.FLAME_SLICE -> FlameSlice.RANGE;
            case Spell.FLAMETHROWER -> Flamethrower.RANGE;
            case Spell.EX_FLAME_EFFECT -> ExFlame.RANGE;
            case Spell.EXODUS -> ExodusFlame.RANGE;
            case Spell.ROCK_BULLET -> RockBullet.RANGE;
            case Spell.STONE_CANNON -> StoneCannon.RANGE;
            case Spell.SANDSTORM -> Sandstorm.RANGE;
            case Spell.PILLAR -> PillarPlan.RANGE;
            case Spell.HEDGEHOG -> HedgehogPlan.RANGE;
            default -> 0;
        };
    }

    public static boolean inside(double x, double y, double z) {
        return y >= 0 && y < HEIGHT && x * x + z * z <= RADIUS * RADIUS;
    }

    /** First contact along a unit view vector, including either cap and the vertical axis. */
    public static double contact(double x, double y, double z, double dx, double dy, double dz) {
        return contact(x, y, z, dx, dy, dz, RANGE);
    }

    /** Outside at both ends of a single move: keep an entrant inside if the segment crosses both walls. */
    public static double crossingFraction(double x, double y, double z, double dx, double dy, double dz) {
        double entry = contact(x, y, z, dx, dy, dz, 1);
        if (entry == MISS) return 1;
        double exit = 1 - contact(x + dx, y + dy, z + dz, -dx, -dy, -dz, 1);
        if (exit <= entry) return 1; // A tangent never entered the interior.
        double middle = (entry + exit) / 2;
        return inside(x + middle * dx, y + middle * dy, z + middle * dz) ? middle : 1;
    }

    public static double contact(double x, double y, double z, double dx, double dy, double dz, double limit) {
        double near = 0, far = limit;
        double a = dx * dx + dz * dz;
        double c = x * x + z * z - RADIUS * RADIUS;
        if (a < 1e-14) {
            if (c > 0) return MISS;
        } else {
            double b = dx * x + dz * z;
            double disc = b * b - a * c;
            if (disc < 0) return MISS;
            double root = Math.sqrt(disc);
            near = Math.max(near, (-b - root) / a);
            far = Math.min(far, (-b + root) / a);
        }
        if (Math.abs(dy) < 1e-7) {
            if (y < 0 || y > HEIGHT) return MISS;
        } else {
            double floor = -y / dy, ceiling = (HEIGHT - y) / dy;
            near = Math.max(near, Math.min(floor, ceiling));
            far = Math.min(far, Math.max(floor, ceiling));
        }
        return near <= far ? near : MISS;
    }
}
