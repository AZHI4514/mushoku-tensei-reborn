package com.azhi.mushoku.magic.core;

/** Temporary seven-by-four ice cover. The block footprint is part of the spell contract. */
public final class IceFortress {
    public static final int RANGE = 24;
    public static final int WIDTH = 7;
    public static final int HEIGHT = 4;
    public static final int THICKNESS = 1;
    public static final int DURATION = 24 * 20;

    private IceFortress() {}

    public record Offset(int x, int z) {}

    /** Rasterize the perpendicular on its dominant axis. One cell per column, even at 45°.
     * Use yaw alone so looking straight down cannot flip the wall. Round ties symmetrically. */
    public static Offset column(double yawDegrees, int column) {
        double yaw = Math.toRadians(yawDegrees);
        double x = Math.cos(yaw), z = Math.sin(yaw);
        double scale = Math.abs(column) / Math.max(Math.abs(x), Math.abs(z));
        return new Offset(round(x * scale) * Integer.signum(column), round(z * scale) * Integer.signum(column));
    }

    private static int round(double v) {
        return (int) Math.copySign(Math.floor(Math.abs(v) + .5), v);
    }
}
