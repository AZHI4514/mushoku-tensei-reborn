package com.azhi.mushoku.magic.core;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloodTest {
    @Test void forwardFanUsesFiveRealLayersForFiveSeconds() {
        assertEquals(5, Flood.DEPTH);
        assertEquals(100, Flood.HOLD);
        var rows = Flood.rows(0, 1);
        assertEquals(20, rows.size());
        assertEquals(3, rows.getFirst().size());
        assertEquals(17, rows.getLast().size());
        int width = 0;
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            assertTrue(row.size() >= width);
            width = row.size();
            for (var cell : row) {
                assertEquals(i + 1, cell.z());
                assertTrue(Math.abs(cell.x()) <= 8);
            }
        }
    }

    @Test void obliqueCastsDoNotDoubleVisitOrLeaveHoles() {
        for (int yaw = 0; yaw < 360; yaw++) {
            double dx = -Math.sin(Math.toRadians(yaw)), dz = Math.cos(Math.toRadians(yaw));
            var rows = Flood.rows(dx, dz);
            var seen = new HashSet<String>();
            for (var row : rows) {
                assertFalse(row.isEmpty());
                assertTrue(row.size() <= 32, "row exceeds packet budget");
                for (var cell : row) {
                    assertTrue(seen.add(cell.x() + "," + cell.z()));
                    double d = dx * cell.x() + dz * cell.z();
                    assertTrue(d >= .5 && d < 20.5 && Math.abs(cell.lateral()) < 8.5,
                            "outside projected bounds yaw=" + yaw + " forward=" + d + " " + cell);
                }
            }
            // At an oblique endpoint the nearest rounded cell can be over 20.5 blocks
            // forward. Require the last row to cover the axis within one voxel as well.
            for (int step = 1; step <= 20; step++) {
                double x = dx * step, z = dz * step;
                assertTrue(rows.get(step - 1).stream().anyMatch(c -> Math.hypot(c.x() - x, c.z() - z) <= 1.05),
                        "hole at " + yaw + "/" + step);
            }
        }
    }

    @Test void staggeredCrestBreaksAndFadesWithoutLeavingGeometry() {
        for (int x = -8; x <= 8; x++) {
            assertEquals(0, Flood.crest(0, x, 2));
            assertEquals(0, Flood.crest(9, x, 2));
            assertTrue(Flood.crest(3, x, 2) > .8);
            double last = 1;
            for (double age = 3; age <= 9; age += .125) {
                double height = Flood.crest(age, x, 2);
                assertTrue(height >= 0 && height <= last);
                last = height;
            }
        }
    }
}
