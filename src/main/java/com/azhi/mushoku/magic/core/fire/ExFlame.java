package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.SphereSweep;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Distances in blocks. The six-block effect starts at contact, not at the sphere's centre. */
public final class ExFlame {
    public static final double RADIUS = 1;
    public static final int RANGE = 48;
    public static final double SPEED = 1.5;
    public static final int AREA = 6;
    public static final float DAMAGE = 11;
    public static final float EXPLOSION_POWER = 2;
    public static final int BURN_SECONDS = 6;
    public static final int PLUME_TICKS = 38;

    private ExFlame() {}

    /** A small flame draws inward, swells rapidly, then holds its size for the forward stroke. */
    public static double size(double progress) {
        return .28 * smooth(progress / .23) - .13 * smooth((progress - .34) / .15)
                + .85 * smooth((progress - .49) / .16);
    }

    public static double step(double travelled) {
        return Math.clamp(RANGE - travelled, 0, SPEED);
    }

    public static double contact(double dx, double dy, double dz,
                                 double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return SphereSweep.contact(RADIUS, dx, dy, dz, minX, minY, minZ, maxX, maxY, maxZ);
    }
}
