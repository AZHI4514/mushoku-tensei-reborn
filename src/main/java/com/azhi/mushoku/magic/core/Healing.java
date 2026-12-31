package com.azhi.mushoku.magic.core;

/** Shared by the cast, the tree history and the textbook. */
public final class Healing {
    public static final int HEALTH = 6;
    public static final int RANGE = 5;
    public static final int MINUTES = 5;
    public static final int WINDOW = MINUTES * 60 * 20;
    public static final int BLOOM = 26;

    private Healing() {}

    /** Native healing adds two floats before clamping. Avoid leaving a one-ULP gap at fractional caps. */
    public static float toFull(float health, float maximum) {
        float missing = maximum - health;
        return health + missing < maximum ? Math.nextUp(missing) : missing;
    }

    public static boolean fresh(long cut, long now) {
        return now >= cut && now - cut < WINDOW;
    }
}
