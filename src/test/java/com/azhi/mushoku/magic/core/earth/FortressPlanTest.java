package com.azhi.mushoku.magic.core.earth;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.earth.FortressPlan.*;
import static org.junit.jupiter.api.Assertions.*;

class FortressPlanTest {
    record Cell(int x, int z) {}

    @Test void wallHasAContinuousSpineAndWings() {
        var columns = columns(Mode.WALL);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            int at = x;
            var pair = columns.stream().filter(c -> c.x() == at).toList();
            assertEquals(2, pair.size());
            assertEquals(pair.getFirst().z() + 1, pair.getLast().z());
            assertTrue(pair.getFirst().top() >= 3);
        }
        assertEquals(5, columns.stream().mapToInt(Column::top).max().orElseThrow());
    }

    @Test void domeHasNoOpenSideOrHolesBetweenRoofAndRing() {
        Map<Cell, Column> dome = new HashMap<>();
        for (var c : columns(Mode.FORTRESS)) {
            assertNull(dome.put(new Cell(c.x(), c.z()), c));
            if (Math.hypot(c.x(), c.z()) <= 3) assertTrue(c.bottom() >= 4);
        }
        for (var c : dome.values()) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var neighbor = dome.get(new Cell(c.x() + dx, c.z() + dz));
                if (neighbor == null) assertFalse(c.roof());
                else if (dx * dz == 0) assertTrue(neighbor.top() > c.bottom());
            }
        }
        assertEquals(7, dome.get(new Cell(0, 0)).top());
    }

    @Test void motionPreservesTheRoomAndLandsOnGrid() {
        for (var mode : Mode.values()) for (var c : columns(mode)) {
            assertEquals(Column.Offset.SETTLED, c.motion(1));
            assertEquals(1, c.scale(1));
            if (c.roof()) assertEquals(0, c.scale(.5));
            assertTrue(c.bottom() < c.top());
            if (!c.roof()) assertEquals(0, c.motion(0).y() + c.top());
            for (int i = 0; i < 100; i++) {
                var delta = c.motion(i / 100.);
                if (c.roof()) assertTrue(delta.y() + c.bottom() > 2);
                if (i == 99) assertEquals(0, delta.y(), .00001);
            }
        }
    }
}
