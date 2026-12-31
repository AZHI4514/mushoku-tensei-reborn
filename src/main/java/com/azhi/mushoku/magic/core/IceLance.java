package com.azhi.mushoku.magic.core;

/** Shared vertical tip clock, in blocks above the locked surface. The shaft is visual only. */
public final class IceLance {
    public static final int RANGE = 32;
    public static final int HEIGHT = 4;
    public static final float DAMAGE = 14;
    public static final int FROST_TICKS = 8;
    public static final int RISE_TICKS = 5;
    public static final int BREAK = FROST_TICKS + RISE_TICKS + 5;
    public static final int SHATTER_TICKS = 14;
    public static final int END = BREAK + SHATTER_TICKS;

    private IceLance() {}

    public static double tip(double age, double ceiling) {
        double u = Math.clamp((age - FROST_TICKS) / RISE_TICKS, 0, 1);
        return Math.min(ceiling, HEIGHT * u * (2 - u));
    }

    public static double radius(double tip) {
        return .55 * Math.min(1, tip / 2.5);
    }

    /** First contact with the newly swept segment only. Coordinates are relative to the base. */
    public static double contact(double from, double to, double minX, double minY, double minZ,
                                  double maxX, double maxY, double maxZ) {
        if (to <= from || minX > 0 || minZ > 0 || maxX < 0 || maxZ < 0 || maxY <= from || minY > to)
            return Double.POSITIVE_INFINITY;
        return Math.max(from, minY);
    }
}
