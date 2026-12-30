package com.azhi.mushoku.magic.core.fire;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeatHandTest {
    @Test void fiveBlockSphereIsIndependentOfTwelveSecondWarmth() {
        assertEquals(4, HeatHand.RANGE);
        assertEquals(5, HeatHand.MELT_RADIUS);
        int count = 0;
        for (int x = -6; x <= 6; x++) for (int y = -6; y <= 6; y++) for (int z = -6; z <= 6; z++) {
            boolean inside = HeatHand.melts(x, y, z);
            assertEquals(x * x + y * y + z * z <= 25, inside);
            if (inside) count++;
        }
        assertEquals(515, count);
        for (int t = -1; t <= 241; t++)
            assertEquals(t >= 0 && t < 240, HeatHand.active(t), "warmth at tick " + t);
    }

    @Test void twoBlocksIncludesTheBoundary() {
        assertTrue(HeatHand.warms(0));
        assertTrue(HeatHand.warms(4), "2-block boundary must thaw");
        assertFalse(HeatHand.warms(Math.nextUp(4.0)), "warmth leaked beyond 2 blocks");
    }

    @Test void everyModeOpensThePalmByTheEndOfTheChant() {
        for (int length : new int[] {100, 40, 5}) {
            assertEquals(0, HeatHand.gather(0, length).lift());
            var start = HeatHand.gather(length * .4, length);
            var end = HeatHand.gather(length, length);
            assertTrue(start.coil() > end.coil() && start.reach() < end.reach());
            assertEquals(1, end.lift());
            assertEquals(.84, end.reach());
            assertEquals(0, end.sway(), 1e-9);
            assertEquals(.29, end.left(), 1e-9);
        }
    }
}
