package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;

/** Water intermediate temporary cover that grows from a ground target. */
public final class IcePillar {
    public static final int RANGE = 32;
    public static final int WIDTH = 2;
    public static final int HEIGHT = 4;
    public static final int RISE_TICKS = HEIGHT;
    public static final int DURATION = 24 * 20;

    private IcePillar() {}

    /** The same licensed Crystal Bloom easing as Blizzard, for cosmetic fragments only. */
    public static double growth(double progress) {
        return CrystalGrowth.growth(progress);
    }
}
