package com.azhi.mushoku.magic.core.earth;

import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import java.util.List;

/** One paid stroke. All four corners must stay level under the passengers. */
public final class LancePlan {
    public static final int TICKS = 20;
    public static final int HEIGHT = 2;
    public static final List<Column> COLUMNS = List.of(
            new Column(0, 0, 0, HEIGHT, 0, false), new Column(0, 1, 0, HEIGHT, 0, false),
            new Column(1, 0, 0, HEIGHT, 0, false), new Column(1, 1, 0, HEIGHT, 0, false));

    private LancePlan() {}

    /** Keep the five Earthquake impulses, but run the shaft continuously through
     * their rebounds so that the floor never drops away from a rider. */
    public static double lift(double progress) {
        double t = Math.clamp(progress, 0, 1);
        return HEIGHT * (.65 * t + .35 * EarthMotion.lift(t, 0));
    }
}
