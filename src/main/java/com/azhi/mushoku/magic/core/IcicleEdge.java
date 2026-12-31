package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.CastGeometry.Aim;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import java.util.ArrayList;
import java.util.List;

import static com.azhi.mushoku.magic.core.CastGeometry.near;

/** Cutting plane swept by the spinning crescent. All distances are in blocks. */
public final class IcicleEdge {
    public static final int WIDTH = 5;
    public static final int RANGE = 32;
    public static final double SPEED = 32.0 / 20;
    public static final float DAMAGE = 11;
    public static final int SHATTER_TICKS = 10;
    public static final double MISS = Double.POSITIVE_INFINITY;
    private static final double EPS = 1e-8;

    private IcicleEdge() {}

    public record Offset(int x, int y, int z) {}

    /** Sweep a horizontal segment along the actual sight line, including vertical shots. */
    public record Sweep(Aim aim, double step) {
        public double contact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            double cx = (minX + maxX) * .5, cy = (minY + maxY) * .5, cz = (minZ + maxZ) * .5;
            double rx = (maxX - minX) * .5, ry = (maxY - minY) * .5, rz = (maxZ - minZ) * .5;
            var side = aim.right();
            double radius = rx * Math.abs(side.x()) + rz * Math.abs(side.z());
            // A tip just tangent to a parallel wall does not enter its neighbour's cell.
            if (Math.abs(cx * side.x() + cz * side.z()) >= WIDTH * .5 + radius - EPS) return MISS;
            if (aim.forward().y() == 0 && (minY > 0 || maxY <= 0)) return MISS;
            double entry = Math.max(0, enter(cx, cy, cz, rx, ry, rz));
            double exit = -enter(-cx, -cy, -cz, rx, ry, rz);
            return entry > step + EPS || exit <= entry + EPS ? MISS : Math.min(step, entry);
        }

        // The box expanded along the span is a prism. Its faces are the three world
        // axes and the horizontal normal to the span. Clip all four in path distance.
        private double enter(double x, double y, double z, double rx, double ry, double rz) {
            Vector f = aim.forward(), side = aim.right();
            double half = WIDTH * .5;
            double along = x * side.z() - z * side.x();
            double depth = rx * Math.abs(side.z()) + rz * Math.abs(side.x());
            return Math.max(Math.max(near(x, rx + half * Math.abs(side.x()), f.x()),
                            near(z, rz + half * Math.abs(side.z()), f.z())),
                    Math.max(near(y, ry, f.y()), near(along, depth, aim.up().y())));
        }

        /**
         * Step one row along the dominant axis. A smaller component can either stay
         * in the same cell or cross a grid line, depending on where the blade enters.
         * The extended sweep in canCut then rejects cells outside the blade plane.
         */
        public List<Offset> backingLayer() {
            var f = aim.forward();
            double horizontal = Math.max(Math.abs(f.x()), Math.abs(f.z()));
            boolean steep = Math.abs(f.y()) > horizontal + EPS;
            // Preserve exact horizontal diagonals and the horizontal tie at 45° pitch.
            var xs = steps(f.x(), !steep && Math.abs(f.x()) >= horizontal - EPS);
            var ys = steps(f.y(), steep);
            var zs = steps(f.z(), !steep && Math.abs(f.z()) >= horizontal - EPS);
            var result = new ArrayList<Offset>(xs.length * ys.length * zs.length);
            for (int x : xs) for (int y : ys) for (int z : zs) result.add(new Offset(x, y, z));
            return result;
        }

        private static int[] steps(double component, boolean required) {
            if (Math.abs(component) < 1e-12) return new int[]{0};
            int step = (int) Math.signum(component);
            return required ? new int[]{step} : new int[]{0, step};
        }
    }

    public static double spin(double ticks) { return ticks * Math.PI * .28; }

    // Crystal Bloom cb_chunk_at / cb_chunk_scale, scaled to a short ballistic fall.
    public record Fragment(double x, double y, double z, double turn, double scale) {}

    public static Fragment fragment(int i, double ticks) {
        double t = Math.clamp(ticks / SHATTER_TICKS, 0, 1);
        double a = i * 2.39996323;
        double r = (.35 + (i % 7) * .18) * t;
        double y = (1.3 + (i % 9) * .26) * t - 3.1 * t * t;
        return new Fragment(Math.cos(a) * r, y, Math.sin(a) * r, a + (i % 2 == 0 ? 8 : -7) * t,
                1 - .5 * t * t * (3 - 2 * t));
    }
}
