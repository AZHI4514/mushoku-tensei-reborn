package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** As for Fireball, range ends at the leading surface, measured from the eye. */
public final class IceSmash {
    public static final double RADIUS = .5;
    public static final int RANGE = 24;
    public static final double SPEED = 1;
    public static final float DAMAGE = 6;
    public static final int BLOOM_TICKS = 40;

    private IceSmash() {}

    public static double distance(int step) {
        return Math.clamp(step * SPEED, 0, RANGE - RADIUS);
    }

    public static ExodusFlame.Sweep sweep(double dx, double dy, double dz) {
        return new ExodusFlame.Sweep(dx, dy, dz, RADIUS, RADIUS);
    }

    /** A short staggered burst, a hold, then a shared retreat for all spires. */
    public static double bloom(double age, double delay) {
        return CrystalGrowth.growth((age - delay) / 5) * smooth((BLOOM_TICKS - age) / 8);
    }
}
