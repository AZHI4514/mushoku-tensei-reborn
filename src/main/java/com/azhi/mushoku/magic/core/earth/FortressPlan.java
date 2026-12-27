package com.azhi.mushoku.magic.core.earth;

import java.util.ArrayList;
import java.util.List;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Local X crosses the wall and local Z points away from the caster. Top is exclusive. */
public final class FortressPlan {
    public static final int RADIUS = 5;
    public static final int WALL_DISTANCE = 4;
    public enum Mode { WALL, FORTRESS }
    public enum Layer { PACKED, SOIL, ROCK }

    /** Roof plates close from the rim, never rising through the people inside. */
    public record Column(int x, int z, int bottom, int top, double delay, boolean roof) {
        public Column atGround(int ground) {
            return roof ? this : new Column(x, z, ground, top, delay, false);
        }

        public double scale(double progress) {
            return roof ? smooth((progress - .51 - .21 * delay) / .15) : 1;
        }

        public Offset motion(double progress) {
            if (progress >= 1) return Offset.SETTLED;
            if (!roof) {
                double lift = EarthMotion.lift(progress, delay);
                return new Offset(0, (lift - 1) * (top - bottom), 0);
            }
            double radius = Math.hypot(x, z);
            double close = smooth((progress - .54 - .21 * delay) / .24);
            double angle = Math.atan2(z, x);
            double span = (RADIUS - radius) * (1 - close);
            // Start tucked into the ring, arch over the room, then seat the cap.
            double y = 2.6 + (bottom - 2.6) * close + .38 * Math.sin(Math.PI * close);
            return new Offset(span * Math.cos(angle), y - bottom, span * Math.sin(angle));
        }

        public record Offset(double x, double y, double z) {
            static final Offset SETTLED = new Offset(0, 0, 0);
        }

        public Layer stratum(int y) {
            int bed = Math.floorMod(x * 31 + z * 13 + y * 7 + x*z, 11);
            if (y == top - 1) return bed < 3 ? Layer.SOIL : Layer.PACKED;
            if (y <= 0) return bed < 5 ? Layer.ROCK : Layer.SOIL;
            return bed < 2 ? Layer.ROCK : bed < 6 ? Layer.PACKED : Layer.SOIL;
        }
    }

    private FortressPlan() {}

    public static List<Column> columns(Mode mode) {
        var out = new ArrayList<Column>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            int end = Math.abs(x);
            if (mode == Mode.WALL) {
                // A continuous high spine, swept-back wings and a lower buttress on the outside.
                int bend = end >= RADIUS - 1 ? -1 : 0;
                int height = end == RADIUS ? 3 : end == RADIUS - 1 || end == 2 ? 4 : 5;
                double delay = (double) end / RADIUS;
                out.add(new Column(x, bend, 0, height, .85 * delay, false));
                out.add(new Column(x, bend + 1, 0, Math.max(2, height - (end % 2 + 1)), .15 + .85 * delay, false));
            } else {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    double r = Math.hypot(x, z);
                    if (r > RADIUS + .5) continue;
                    // Nested rings overlap both vertically and horizontally, including the diagonals.
                    boolean roof = r < 4;
                    int base = r < 2.5 ? 5 : roof ? 4 : 0;
                    int top = r < 1.5 ? 7 : r < 3.5 ? 6 : r < 4.9 ? 5 : 4;
                    double delay = roof ? 1 - r / 4 : .5 - .5 * z / r;
                    out.add(new Column(x, z, base, top, delay, roof));
                }
            }
        }
        return List.copyOf(out);
    }
}
