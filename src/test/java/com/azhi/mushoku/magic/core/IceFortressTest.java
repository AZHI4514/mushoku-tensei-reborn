package com.azhi.mushoku.magic.core;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IceFortressTest {
    @Test void sevenColumnsFollowYawWithoutHolesOrDuplicates() {
        assertEquals(7, IceFortress.WIDTH);
        assertEquals(4, IceFortress.HEIGHT);
        assertEquals(1, IceFortress.THICKNESS);
        for (int yaw = -360; yaw <= 360; yaw++) {
            double a = Math.toRadians(yaw);
            var cells = new HashSet<IceFortress.Offset>();
            for (int i = -3; i <= 3; i++) {
                var p = IceFortress.column(yaw, i);
                var mirror = IceFortress.column(yaw, -i);
                assertEquals(-mirror.x(), p.x());
                assertEquals(-mirror.z(), p.z());
                assertEquals(Math.abs(i), Math.max(Math.abs(p.x()), Math.abs(p.z())));
                assertTrue(Math.abs(-Math.sin(a) * p.x() + Math.cos(a) * p.z()) <= .50001, "yaw " + yaw);
                assertTrue(cells.add(p));
                if (i == -3) continue;
                var last = IceFortress.column(yaw, i - 1);
                assertTrue(Math.max(Math.abs(last.x() - p.x()), Math.abs(last.z() - p.z())) == 1);
            }
        }
    }

    @Test void rangeLifetimeAndIntermediateTimings() {
        assertEquals(24, IceFortress.RANGE);
        assertEquals(480, IceFortress.DURATION);
        assertEquals(new ChantMode.Timing(160, 10), ChantMode.FULL.timing(Spell.Rank.INTERMEDIATE));
        assertEquals(new ChantMode.Timing(60, 10), ChantMode.SHORTENED.timing(Spell.Rank.INTERMEDIATE));
        assertEquals(new ChantMode.Timing(6, 20), ChantMode.SILENT.timing(Spell.Rank.INTERMEDIATE));
    }
}
