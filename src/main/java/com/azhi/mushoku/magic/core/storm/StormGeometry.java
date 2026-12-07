package com.azhi.mushoku.magic.core.storm;

/** Targeting and cloud placement, independent of Minecraft types. */
public final class StormGeometry {
    private StormGeometry() {}

    /** Cloud heights in world Y: deck base, wall-cloud base and deck top. */
    public record Heights(double base, double wall, double top) {}

    /**
     * Places the cloud over the target's ground. The deck is lifted to clear the highest surface under it by
     * {@code clearance}, and the whole cloud is kept four blocks under the build limit.
     */
    public static Heights heights(double ground, double highestSurface, double buildTop, StormParams p) {
        double lift = Math.max(0, highestSurface + p.clearance() - (ground + p.baseHeight()));
        double base = ground + p.baseHeight() + lift;
        double top = base + (p.topHeight() - p.baseHeight());
        double ceiling = buildTop - 4;
        if (top > ceiling) {
            double down = top - ceiling;
            base -= down;
            top -= down;
        }
        double wall = base - (p.baseHeight() - p.wallHeight());
        return new Heights(base, Math.min(base, Math.max(wall, ground + 2)), top);
    }

    /** The end of the aim ray when it hits no block: eye + unit(look) * range. */
    public static double[] rangeEnd(double[] eye, double[] look, double range) {
        double length = Math.sqrt(look[0] * look[0] + look[1] * look[1] + look[2] * look[2]);
        if (length == 0) return eye.clone();
        return new double[] {eye[0] + look[0] / length * range, eye[1] + look[1] / length * range,
                eye[2] + look[2] / length * range};
    }
}
