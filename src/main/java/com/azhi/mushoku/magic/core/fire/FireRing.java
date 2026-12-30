package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.CastingPose;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The server owns the lifetime. Only flame height and brightness follow the animation. */
public final class FireRing {
    public static final int DURATION = 180;
    public static final int RADIUS = 3;
    public static final int CONTACT_INTERVAL = 4;
    public static final float CONTACT_DAMAGE = 2;
    public static final int BURN_SECONDS = 3;
    public static final int MAX_CONTACTS = 3;

    private FireRing() {}

    public static boolean active(long age) { return age >= 0 && age < DURATION; }

    public static boolean inRange(double dx, double dz) {
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    public static CastingPose.Pose gather(double age, int duration) {
        double lift = smooth(age / CastingPose.TRANSITION_TICKS);
        double breath = Math.sin(age * .23);
        double fold = smooth((age / duration - .52) / .36);
        double open = smooth(1 - (duration - age) / 7);
        return new CastingPose.Pose(lift, lift * breath * .5, lift * open * .68,
                lift * (.8 + .17 * fold - .45 * open),
                lift * (.42 + .48 * fold + .08 * breath) * (1 - open),
                lift * (.11 + .13 * breath - .3 * fold + .41 * open));
    }

    public static double palm(double progress) {
        return smooth(progress * 4) * (.45 + .55 * progress) * (1 - smooth((progress - .955) / .045));
    }

    public record Flame(double burst, double swell, double strength) {}

    /** Bright opening, then repeated low sweeps with crests about 1.4 s apart. */
    public static Flame flame(double age) {
        double burst = 1 - smooth(age / 16);
        double swell = .5 + .5 * Math.cos(age * Math.PI / 14 + .34 * Math.sin(age * .117));
        return new Flame(burst, swell * swell, 1 - smooth((age - DURATION + 9) / 9));
    }
}
