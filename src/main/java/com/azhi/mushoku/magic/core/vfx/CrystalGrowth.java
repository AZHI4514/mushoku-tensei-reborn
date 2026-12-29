package com.azhi.mushoku.magic.core.vfx;

public final class CrystalGrowth {
    private CrystalGrowth() {}

    // Crystal Bloom's three pushes, adapted from cb_grow. See META-INF/licenses/orbital-laser.txt.
    private static double push(double x) {
        double y = 1 - Math.clamp(x, 0, 1);
        return 1 - y * y * y;
    }

    public static double growth(double progress) {
        return .3 * push(progress / .12) + .4 * push((progress - .18) / .3)
                + .3 * push((progress - .55) / .45);
    }
}
