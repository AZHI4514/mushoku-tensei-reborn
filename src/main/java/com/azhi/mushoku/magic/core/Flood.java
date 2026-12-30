package com.azhi.mushoku.magic.core;

import java.util.ArrayList;
import java.util.List;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Rasterize in world space so a diagonal cast never skips or repeats columns. */
public final class Flood {
    public static final int RANGE = 20;
    public static final int WIDTH = 17;
    public static final int DEPTH = 5;
    public static final int HOLD = 100;
    public static final int FOAM_TICKS = 9;

    private Flood() {}

    public record Column(int x, int z, double lateral) {}

    public static List<List<Column>> rows(double dx, double dz) {
        var rows = new ArrayList<List<Column>>(RANGE);
        for (int i = 0; i < RANGE; i++) rows.add(new ArrayList<>());
        int bound = (int) Math.ceil(Math.hypot(RANGE, WIDTH / 2.0));
        for (int x = -bound; x <= bound; x++) {
            for (int z = -bound; z <= bound; z++) {
                int row = (int) Math.round(x * dx + z * dz);
                if (row < 1 || row > RANGE) continue;
                double lateral = z * dx - x * dz;
                double halfWidth = 1.5 + (WIDTH - 3) * .5 * smooth((row - 1) / 16.0);
                if (Math.abs(lateral) < halfWidth) rows.get(row - 1).add(new Column(x, z, lateral));
            }
        }
        return rows;
    }

    /** Orbital Laser TsGeo::lag and ts_prof scaled to a short breaking lip above real water. */
    public static double crest(double age, double u, double seed) {
        double lag = .34 * Math.sin(u * .43 + seed) + .13 * Math.sin(u * 1.27 + seed * 1.7)
                + .05 * Math.sin(u * 3.31 + seed * .6);
        double t = (age - .52 - lag) / 1.65;
        if (age <= 0 || age >= FOAM_TICKS || t <= 0) return 0;
        return Math.pow(Math.min(1, t), 1.7) * (1 - .15 * smooth((t - 1) / 2))
                * (1 - smooth((age - 2) / (FOAM_TICKS - 2)));
    }

    public static CastingPose.Pose pose(double age, int duration) {
        double p = age / duration;
        double lift = smooth(age / CastingPose.TRANSITION_TICKS);
        double open = smooth((p - .72) / .28);
        double draw = smooth(p * 2) * (1 - open);
        return new CastingPose.Pose(lift, lift * .48 * Math.sin(4 * Math.PI * p),
                lift * (.15 + .85 * open), lift * (.57 + .33 * open),
                lift * .68 * draw, lift * (.28 * draw - .54 * open));
    }
}
