package com.azhi.mushoku.magic.core.fire;

import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeatHandTest {
    @Test void twelvePulsesNeverAThirteenth() {
        assertEquals(4, HeatHand.RANGE);
        assertArrayEquals(LongStream.range(0, 12).map(t -> 20 * t).toArray(),
                LongStream.rangeClosed(-20, 280).filter(HeatHand::pulse).toArray(), "melt pulse timestamps");
        for (int t = -1; t <= 241; t++)
            assertEquals(t >= 0 && t < 240, HeatHand.active(t), "warmth at tick " + t);
    }

    @Test void twoBlocksIncludesTheBoundary() {
        assertTrue(HeatHand.warms(0));
        assertTrue(HeatHand.warms(4), "2-block boundary must thaw");
        assertFalse(HeatHand.warms(Math.nextUp(4.0)), "warmth leaked beyond 2 blocks");
    }

    @Test void everyModeOpensThePalmAndTheGlowFadesOut() {
        for (int length : new int[] {100, 40, 5}) {
            assertEquals(0, HeatHand.gather(0, length).lift());
            var start = HeatHand.gather(length * .4, length);
            var end = HeatHand.gather(length, length);
            assertTrue(start.coil() > end.coil() && start.reach() < end.reach());
            assertEquals(HeatHand.hold(0).lift(), end.lift());
            assertEquals(HeatHand.hold(0).reach(), end.reach());
            assertEquals(HeatHand.hold(0).sway(), end.sway(), 1e-9, "wrist jumps at activation");
            assertEquals(HeatHand.hold(0).left(), end.left(), 1e-9);
        }
        for (int i = 0; i < 240 * 4; i++) {
            double t = i / 4.0;
            assertTrue(HeatHand.strength(t) > 0 && HeatHand.strength(t) <= 1);
            if (t >= 231) assertTrue(HeatHand.strength(t) > HeatHand.strength(t + .25));
        }
        assertEquals(0, HeatHand.strength(-1));
        assertEquals(0, HeatHand.strength(240));
        assertEquals(0, HeatHand.hold(240).lift());
    }
}
