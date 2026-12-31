package com.azhi.mushoku.magic.core.storm;

/** Targeting and cloud placement, independent of Minecraft types. */
public final class StormGeometry {
    // Minecraft 1.21.1 DimensionSpecialEffects.OverworldEffects is client-only.
    private static final double OVERWORLD_CLOUD_Y = 184;

    private StormGeometry() {}

    /** Cloud heights in world Y: deck base, wall-cloud base and deck top. */
    public record Heights(double base, double wall, double top) {}

    /**
     * Place the deck eight blocks below vanilla clouds in the Overworld. Keep terrain-relative placement elsewhere.
     * Move the entire deck for terrain clearance and the build limit.
     */
    public static Heights heights(double ground, double highestSurface, double buildTop, boolean overworld, StormParams p) {
        // A small local deck stays close to the terrain even over low plains.
        double preferred = overworld && !p.rainOnly() ? OVERWORLD_CLOUD_Y : ground + p.baseHeight();
        double base = Math.max(preferred, highestSurface + p.clearance());
        double top = base + p.thickness();
        double ceiling = buildTop - 4;
        // Squall is only vapour. Pushing its deck down would leave high, open rooftops dry.
        if (!p.rainOnly() && top > ceiling) {
            double down = top - ceiling;
            base -= down;
            top -= down;
        }
        double wall = base - p.wallDrop();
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
