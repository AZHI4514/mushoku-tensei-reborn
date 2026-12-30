package com.azhi.mushoku.magic.core;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

import static com.azhi.mushoku.magic.core.IcicleField.*;
import static org.junit.jupiter.api.Assertions.*;

class IcicleFieldTest {
    @Test void closedDiscAndSteppedSolidCap() {
        var cells = new HashSet<String>();
        int max = 0;
        for (int age = 0; age <= SPREAD; age++) {
            assertTrue(front(age).size() <= 64, "one bounded bloom packet per front");
            for (var c : front(age)) {
                assertTrue(cells.add(c.x() + "," + c.z()), "never refill a mined column");
                assertTrue(c.height() >= 2 && c.height() <= 5);
                assertEquals(age, Math.round(Math.hypot(c.x(), c.z()) * 2));
                max = Math.max(max, c.height());
            }
        }
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            assertEquals(x * x + z * z <= 36, cells.contains(x + "," + z));
        assertEquals(113, cells.size());
        assertEquals(5, max);
    }

    @Test void startsAtImpactAndStopsWithoutAnotherRing() {
        assertEquals(java.util.List.of(new Column(0, 0, 5)), front(0));
        assertTrue(front(-1).isEmpty() && front(13).isEmpty());
        assertEquals(480, DURATION);
        assertEquals(32, RANGE);
    }
}
