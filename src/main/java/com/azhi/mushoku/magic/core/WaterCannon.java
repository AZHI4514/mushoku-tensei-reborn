package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.fire.ExodusFlame;

/** The leading surface travels 32 blocks. Its centre trails the nose by one radius. */
public final class WaterCannon {
    public static final int RANGE = 32;
    public static final double RADIUS = .5;
    public static final int SPEED = 2;
    public static final float DAMAGE = 14;
    public static final float POWER = 2;
    public static final int PUSH_BLOCKS = 4;
    public static final double IMPULSE = .99;
    public static final double LIFT = .18;
    public static final int SPLASH_TICKS = 10;

    private WaterCannon() {}

    public static double centre(double front) {
        return Math.clamp(front - RADIUS, 0, RANGE - RADIUS);
    }

    public static ExodusFlame.Sweep sweep(double dx, double dy, double dz) {
        return new ExodusFlame.Sweep(dx, dy, dz, RADIUS, RADIUS);
    }
}
