package com.azhi.mushoku.magic.core.earth;

import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Distances in blocks, time in ticks from the first solid contact. */
public final class HedgehogPlan {
    public static final double STONE_RADIUS = .25;
    public static final double SPEED = 1.5;
    public static final int RANGE = 48;
    public static final int AREA = 5;
    public static final float DAMAGE = 20;
    public static final int RISE = 6;
    public static final int LAST_RISE = 5 + RISE;
    public static final int END = 36;
    private static final int CLUSTERS = 24;

    private HedgehogPlan() {}

    public record Thorn(double x, double z, double dx, double height, double dz, double radius, int delay) {}

    public static int delay(double distance) {
        return 1 + (int) Math.round(4 * distance / AREA);
    }

    public static double extension(double age, int delay) {
        return CrystalGrowth.growth((age - delay) / RISE) * (1 - CastingPose.smooth((age - 25) / (END - 25)));
    }

    // Crystal Bloom cb_place / cb_form, rescaled to a five-block patch. Retain the
    // golden angle, square-root spacing, four-piece fans and shorter outer thorns.
    // See META-INF/licenses/orbital-laser.txt.
    public static List<Thorn> pattern(long seed) {
        var random = new Random(seed);
        var thorns = new ArrayList<Thorn>(1 + 4 * CLUSTERS);
        thorns.add(new Thorn(0, 0, 0, 4.6, 0, .51, 1));
        double turn = random.nextDouble() * Math.TAU;
        for (int i = 0; i < CLUSTERS; i++) {
            double angle = turn + i * 2.39996 + (random.nextDouble() - .5) * .24;
            double range = (AREA - .65) * Math.sqrt((i + .5) / CLUSTERS);
            for (int j = 0; j < 4; j++) {
                boolean leader = j == 0;
                double side = angle + (j - 2) * 1.9 + (random.nextDouble() - .5) * .75;
                double offset = leader ? 0 : .38 + .26 * random.nextDouble();
                double x = Math.cos(angle) * range + Math.cos(side) * offset;
                double z = Math.sin(angle) * range + Math.sin(side) * offset;
                double r = Math.hypot(x, z);
                double size = leader ? .83 + .17 * random.nextDouble() : .32 + .45 * random.nextDouble();
                double h = (.86 + 3.5 * size * size) * (1 - .28 * r / AREA);
                double bearing = (leader ? angle : side) + (random.nextDouble() - .5) * .7;
                double lean = (leader ? .08 : .21) + .17 * random.nextDouble();
                double drift = Math.min(h * Math.tan(lean), AREA - r);
                thorns.add(new Thorn(x, z, drift * Math.cos(bearing), h, drift * Math.sin(bearing),
                        .1 + .079 * h, delay(r)));
            }
        }
        return List.copyOf(thorns);
    }
}
