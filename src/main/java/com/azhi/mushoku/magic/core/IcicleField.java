package com.azhi.mushoku.magic.core;

import java.util.ArrayList;
import java.util.List;

/** An expanding, filled ice cap. Each column belongs to exactly one front. */
public final class IcicleField {
    public static final int RANGE = 32;
    public static final int RADIUS = 6;
    public static final int HEIGHT = 5;
    public static final int DURATION = 24 * 20;
    public static final int SPREAD = RADIUS * 2;
    public static final float DAMAGE = 1.0f;
    public static final int DAMAGE_INTERVAL = 20;

    public record Column(int x, int z, int height) {}
    private static final List<List<Column>> FRONTS = build();

    private IcicleField() {}

    private static List<List<Column>> build() {
        var fronts = new ArrayList<List<Column>>();
        for (int i = 0; i <= SPREAD; i++) fronts.add(new ArrayList<>());
        for (int z = -RADIUS; z <= RADIUS; z++) for (int x = -RADIUS; x <= RADIUS; x++) {
            int d2 = x * x + z * z;
            if (d2 > RADIUS * RADIUS) continue;
            double fraction = Math.sqrt(d2) / RADIUS;
            int front = (int) Math.round(fraction * SPREAD);
            // Stepped facets and a two-block rim keep a standing target enclosed at the edge.
            int facet = Math.floorMod(7 * x + 3 * z + x * z, 5);
            int height = HEIGHT - (int) (fraction * fraction * (HEIGHT - 2) + facet * .18);
            fronts.get(front).add(new Column(x, z, height));
        }
        return fronts.stream().map(List::copyOf).toList();
    }

    public static List<Column> front(int age) {
        return age < 0 || age > SPREAD ? List.of() : FRONTS.get(age);
    }
}
