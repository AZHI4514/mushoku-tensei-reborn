package com.azhi.mushoku.magic.core.earth;

import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import java.util.ArrayList;
import java.util.List;

/** A flat lifting rectangular prism on a square foot. */
public final class LancePlan {
    public static final int TICKS = 20;
    public static final int HEIGHT = 4;
    public static final List<Column> COLUMNS = columns();

    private static List<Column> columns() {
        var columns = new ArrayList<Column>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                columns.add(new Column(x, z, 0, HEIGHT, 0, false));
            }
        }
        return List.copyOf(columns);
    }

    private LancePlan() {}

    /** Keep the five Earthquake impulses, but run the shaft continuously through
     * their rebounds so that the floor never drops away from a rider. */
    public static double lift(Column column, double progress) {
        double t = Math.clamp(progress, 0, 1);
        return column.top() * (.65 * t + .35 * EarthMotion.lift(t, 0));
    }
}
