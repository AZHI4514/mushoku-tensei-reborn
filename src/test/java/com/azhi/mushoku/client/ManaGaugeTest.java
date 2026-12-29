package com.azhi.mushoku.client;

import org.junit.jupiter.api.Test;

import static com.azhi.mushoku.client.ManaGauge.Frame.*;
import static org.junit.jupiter.api.Assertions.*;

class ManaGaugeTest {
    @Test void fitsTheRightSideEvenWithTheOffhandAndFourDigits() {
        for (int width = 320; width <= 480; width++) {
            for (int reserved : new int[]{0, 24, 29}) {
                for (int digits = 1; digits <= 4; digits++) {
                    int pair = (digits * 2 + 1) * 6, line = (digits + 1) * 6;
                    var gauge = ManaGauge.layout(width, 240, reserved, pair, line);
                    assertEquals(width / 2 + 94 + reserved, gauge.left());
                    assertEquals(240, gauge.bottom());
                    assertTrue(gauge.left() + gauge.width() <= width - 2);
                    assertTrue(gauge.frame().textRoom(gauge.width()) >= (gauge.frame() == STACKED ? line : pair));
                    assertTrue(gauge.length() >= 15);
                }
            }
        }
        assertEquals(WIDE, ManaGauge.layout(480, 360, 0, 54, 30).frame());
        assertEquals(COMPACT, ManaGauge.layout(320, 240, 0, 54, 30).frame());
        assertEquals(STACKED, ManaGauge.layout(320, 240, 29, 54, 30).frame());
    }

    @Test void windowBelowTheGuiMinimumClearsTheOffhand() {
        var gauge = ManaGauge.layout(300, 225, 29, 54, 30);
        assertTrue(gauge.bottom() <= 225 - 23);
        assertTrue(gauge.left() + gauge.width() <= 300);
        assertTrue(gauge.frame().textRoom(gauge.width()) >= 30);
    }

    @Test void onlyZeroLooksEmptyAndOnlyTheCapLooksFull() {
        for (int width : new int[]{320, 360, 480}) {
            var gauge = ManaGauge.layout(width, 240, 29, 54, 30);
            for (int cap : new int[]{1, 2, 100, 9999}) {
                assertEquals(0, gauge.filled(0, cap));
                int last = 0;
                for (int value = 1; value < cap; value++) {
                    int fill = gauge.filled(value, cap);
                    assertTrue(fill > 0, "positive mana rendered empty at " + value + "/" + cap);
                    assertTrue(fill < gauge.length(), "partial mana rendered full at " + value + "/" + cap);
                    assertTrue(fill >= last);
                    assertEquals((double) value * gauge.length() / cap, fill, 1.0);
                    last = fill;
                }
                assertEquals(gauge.length(), gauge.filled(cap, cap));
            }
        }
    }
}
