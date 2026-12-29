package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.CastingPose;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The centre travels along the sight line. Both ends of the cutting edge curl up and back. */
public final class FlameSlice {
    public static final int RANGE = 10;
    public static final float DAMAGE = 10;
    public static final double SPEED = 1.25;
    public static final double HALF_SPAN = 2;
    public static final double BOW = .38;
    public static final double LAG = .62;
    public static final double THICKNESS = .09;
    public static final int FADE_TICKS = 6;
    public static final int SECTIONS = 16;
    private FlameSlice() {}

    public static double opening(double distance) {
        return Math.clamp(distance / SPEED, 0, 1);
    }

    public static double gather(double progress) {
        return smooth((progress - .55) / .33);
    }

    /** Draw the right arm back, lift the hot edge, then cut down across the body. */
    public static CastingPose.Pose pose(double age, int duration) {
        double lift = smooth(age / Math.min(5, duration * .36));
        double progress = age / duration;
        double draw = .36 + .54 * gather(progress);
        double cut = smooth((progress - .88) / .12);
        double hold = lift * (1 - cut);
        return new CastingPose.Pose(lift, .34 * hold * Math.sin(age * .21), lift * cut,
                (.9 - .23 * draw) * hold, draw * hold - .56 * lift * cut,
                .33 * draw * hold - .24 * lift * cut);
    }

    public record Hit(double time, double u) {
        public static final Hit MISS = new Hit(Double.POSITIVE_INFINITY, 0);
    }

    /** Piecewise linear approximation, shared with the renderer. u runs from -1 to +1. */
    public record Edge(Vector forward, Vector span, Vector normal) {
        public Vector offset(double u) {
            return span.times(HALF_SPAN * u).plus(normal.times(BOW * u * u)).plus(forward.times(-LAG * u * u));
        }

        public Sweep sweep(double distance) {
            return new Sweep(this, distance == 0);
        }
    }

    public static final class Sweep {
        private final boolean opening;
        private final Vector[] points = new Vector[SECTIONS + 1];
        private final Vector step;

        private Sweep(Edge edge, boolean opening) {
            this.opening = opening;
            this.step = edge.forward.times(SPEED);
            for (int i = 0; i <= SECTIONS; i++) points[i] = edge.offset(2.0 * i / SECTIONS - 1);
        }

        /**
         * Box coordinates are relative to the old centre. Sweep the entire edge, including the
         * triangular fan on its opening tick. Sampling rays at discrete offsets would miss thin panes.
         */
        public Hit contact(double x0, double y0, double z0, double x1, double y1, double z1) {
            Hit nearest = Hit.MISS;
            var clip = new Clip();
            for (int i = 0; i < SECTIONS; i++) {
                var a = points[i];
                var b = points[i + 1];
                clip.reset(opening);
                if (clip.axis(x0, x1, a.x(), b.x(), step.x(), opening)
                        && clip.axis(y0, y1, a.y(), b.y(), step.y(), opening)
                        && clip.axis(z0, z1, a.z(), b.z(), step.z(), opening)
                        && clip.start < nearest.time) {
                    double s = clip.along();
                    if (opening && clip.start > 0) s /= clip.start;
                    nearest = new Hit(clip.start, 2 * (i + s) / SECTIONS - 1);
                }
            }
            return nearest;
        }
    }

    // Each swept segment is origin + t * motion + s * edge. Intersect the six slab
    // constraints in (t,s) space. Each lower bound of s must be below every upper bound.
    // Linear bounds make the remaining set of valid times a single closed interval.
    private static final class Clip {
        private final double[] lower = new double[4], upper = new double[4];
        private final double[] lowerRate = new double[4], upperRate = new double[4];
        private int count;
        private double start, end;

        void reset(boolean opening) {
            start = 0;
            end = 1;
            count = 1;
            upper[0] = opening ? 0 : 1; // opening fan: 0 <= s <= t
            upperRate[0] = opening ? 1 : 0;
        }

        private boolean constrain(double minimum, double rate) {
            // minimum + rate * t <= 0
            if (Math.abs(rate) < 1e-12) return minimum <= 1e-10;
            if (rate < 0) start = Math.max(start, -minimum / rate);
            else end = Math.min(end, -minimum / rate);
            return start <= end;
        }

        boolean axis(double min, double max, double a, double b, double motion, boolean opening) {
            double origin = opening ? 0 : a;
            if (opening) motion += a;
            double lo = min - THICKNESS - origin, hi = max + THICKNESS - origin;
            double edge = b - a;
            if (Math.abs(edge) < 1e-12) return constrain(lo, -motion) && constrain(-hi, motion);
            double low = (edge > 0 ? lo : hi) / edge;
            double high = (edge > 0 ? hi : lo) / edge;
            double rate = -motion / edge;
            for (int i = 0; i < count; i++) {
                if (!constrain(low - upper[i], rate - upperRate[i])
                        || !constrain(lower[i] - high, lowerRate[i] - rate)) return false;
            }
            lower[count] = low;
            upper[count] = high;
            lowerRate[count] = upperRate[count] = rate;
            count++;
            return true;
        }

        double along() {
            double s = 0;
            for (int i = 1; i < count; i++) s = Math.max(s, lower[i] + start * lowerRate[i]);
            return s;
        }
    }
}
