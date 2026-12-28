package com.azhi.mushoku.magic.core;

/** Normalized channels sampled at fractional ticks. Geometry is shared by both camera paths. */
public final class CastingPose {
    public static final int TRANSITION_TICKS = 5;
    public static final int FOLLOW_THROUGH_TICKS = 10;
    private CastingPose() {}

    public static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float lift(float elapsed) { return (float) smooth(elapsed / TRANSITION_TICKS); }
    public static float lower(float initial, float elapsed) { return initial * (1 - lift(elapsed)); }

    public record Pose(double lift, double sway, double reach, double left, double coil, double sky) {
        public static final Pose REST = new Pose(0, 0, 0, 0, 0, 0);
        public Pose add(Pose other, double scale) {
            return new Pose(lift + other.lift * scale, sway + other.sway * scale,
                    reach + other.reach * scale, left + other.left * scale,
                    coil + other.coil * scale, sky + other.sky * scale);
        }
        public float pitch(float rest) {
            return (float) (rest * (1 - lift) - 1.61 * lift - .44 * coil + .09 * sway
                    + (1.61 - Math.PI / 2) * reach - 1.02 * sky);
        }
        public float turn() {
            return (float) (-.34 * lift + .32 * coil + .09 * sway + .58 * sky
                    + (CastGeometry.RIGHT_TURN + .34) * reach);
        }
        public float twist() { return (float) (.38 * coil - .08 * sway - .12 * sky); }
        public float lean() { return (float) (.14 * reach - .08 * sky + .035 * coil); }
        public float leftPitch() { return (float) (-.47 * lift - 1.04 * left - 1.28 * sky - .07 * sway); }
        public float leftTurn() { return (float) (.66 * left - .21 * lift - .48 * reach - .23 * sky); }
        public float leftRoll() { return (float) (-.27 * lift + .38 * left - .27 * reach - .12 * sky); }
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
            return Pose.REST.add(new Pose(lift, carried.sway, carried.reach, carried.left,
                    carried.coil, carried.sky), remaining);
        }

        public Pose followThrough(double elapsed, Pose target) {
            if (elapsed <= 0) return pose;
            if (elapsed >= FOLLOW_THROUGH_TICKS) return Pose.REST;
            double settle = smooth(elapsed / TRANSITION_TICKS);
            Pose thrust = residual(elapsed).add(target, settle);
            double recoil = pulse(elapsed / 6);
            double release = smooth((elapsed - 2) / (FOLLOW_THROUGH_TICKS - 2));
            return Pose.REST.add(thrust.add(new Pose(0, -.8, 0, .12, .14, 0), recoil), 1 - release);
        }
    }

    private static double pulse(double phase) {
        double fraction = Math.clamp(phase, 0, 1);
        return 16 * fraction * fraction * (1 - fraction) * (1 - fraction);
    }

    /** Brace low, haul both arms upward with the last heave, then press the slab into place. */
    public static Pose earth(double elapsed, int duration) {
        double lift = smooth(elapsed / TRANSITION_TICKS);
        double p = elapsed / duration;
        double pull = pulse((p - .57) / .41);
        double brace = .5 + .5 * Math.sin(p * Math.PI * 6);
        double seat = smooth((p - .85) / .15);
        return new Pose(lift, lift * (.6 - .6 * brace), lift * (.18 + .82 * seat),
                lift * (.57 + .24 * brace + .15 * pull), lift * (.25 + .32 * brace) * (1 - seat),
                lift * (-.42 + .82 * pull + .26 * seat));
    }

    /** Draw in cold with both hands, then sweep out as the shards break away. */
    public static Pose blizzard(double elapsed, int duration) {
        double lift = smooth(elapsed / TRANSITION_TICKS);
        double p = elapsed / duration;
        double breath = Math.sin(elapsed * .155);
        double gather = smooth(p / .65);
        double sweep = smooth((p - .94) / .06);
        double coil = (.28 + .42 * gather + .1 * breath) * (1 - sweep);
        return new Pose(lift, lift * breath * .42, lift * sweep, lift * (.55 + .31 * gather - .56 * sweep),
                lift * coil, lift * (.13 * gather - .24 * sweep));
    }

    public static Pose chant(double elapsed, int duration, boolean water) {
        double age = Math.clamp(elapsed, 0, duration);
        double lift = smooth(age / TRANSITION_TICKS);
        double remaining = duration - age;
        double gather = smooth((age - 2) / 10);
        double cadence = age * 2 * Math.PI / (water ? 33 : 50);
        double breath = Math.sin(cadence - .8);
        double windup = pulse((17 - remaining) / 13);
        double release = smooth(1 - remaining / (water ? 6 : 13));
        double hold = lift * (1 - release);
        double coil = hold * (.16 + .48 * gather + .12 * breath + .34 * windup);
        double guide = hold * (.95 - .46 * gather + .19 * Math.sin(cadence + .65) + .31 * windup);
        double sky = water ? 0 : lift * (.30 * gather * (1 - release) + release);
        return new Pose(lift, breath * hold, water ? release * lift : 0, guide, coil, sky);
    }
}
