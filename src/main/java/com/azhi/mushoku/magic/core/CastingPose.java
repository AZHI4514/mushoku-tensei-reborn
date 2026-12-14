package com.azhi.mushoku.magic.core;

/** Normalized channels sampled at fractional ticks. Geometry is shared by both camera paths. */
public final class CastingPose {
    public static final int TRANSITION_TICKS = 5;
    private CastingPose() {}

    public static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float lift(float elapsed) { return (float) smooth(elapsed / TRANSITION_TICKS); }
    public static float lower(float initial, float elapsed) { return initial * (1 - lift(elapsed)); }

    public record Pose(double lift, double sway, double reach, double left) {
        public static final Pose REST = new Pose(0, 0, 0, 0);
        public Pose add(Pose other, double scale) {
            return new Pose(lift + other.lift * scale, sway + other.sway * scale,
                    reach + other.reach * scale, left + other.left * scale);
        }
        public float pitch(float rest) {
            return (float) (rest * (1 - lift) - 2.05 * lift + .085 * sway + (2.05 - Math.PI/2) * reach);
        }
        public float turn() {
            return (float) (-.11 * lift + .065 * sway + (CastGeometry.RIGHT_TURN + .11) * reach);
        }
    }

    /** A finite tangent carried across interruptions, even if the previous transition was unfinished. */
    public record Handoff(Pose pose, Pose velocity) {
        public static final Handoff IDLE = new Handoff(Pose.REST, Pose.REST);
        public static Handoff capture(Pose previous, Pose current, double dt) {
            return new Handoff(current, Pose.REST.add(current, 1 / dt).add(previous, -1 / dt));
        }
        public Pose residual(double elapsed) {
            if (elapsed <= 0) return pose;
            if (elapsed >= TRANSITION_TICKS) return Pose.REST;
            double t = elapsed / TRANSITION_TICKS;
            double remaining = (1-t) * (1-t) * (1+2*t);
            // Preserve the incoming tangent, easing it out faster when close to either lift limit.
            double dt = elapsed / (1+2*t);
            double room = velocity.lift > 0 ? 1-pose.lift : pose.lift;
            double travel = velocity.lift * dt;
            double lift = pose.lift + (room > 0 ? travel * room / (room + Math.abs(travel)) : 0);
            Pose carried = pose.add(velocity, dt);
            return Pose.REST.add(new Pose(lift, carried.sway, carried.reach, carried.left), remaining);
        }
    }

    public static Pose chant(double elapsed, int duration, boolean water) {
        double age = Math.clamp(elapsed, 0, duration);
        double t = Math.min(1, age / TRANSITION_TICKS);
        double lift = smooth(t);
        double end = smooth((age - duration + TRANSITION_TICKS) / TRANSITION_TICKS);
        double sway = Math.sin((age - TRANSITION_TICKS) * Math.PI / 15) * lift * (1 - end);
        double pulse = 16 * t * t * (1-t) * (1-t);
        return new Pose(lift, sway, water ? end : 0, pulse);
    }
}
