package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IceSmashTest {
    @Test void oneBlockPerTickWithShortFinalStep() {
        assertEquals(6, IceSmash.DAMAGE);
        assertEquals(.5, IceSmash.RADIUS);
        for (int step = 0; step < 24; step++) assertEquals(step, IceSmash.distance(step));
        assertEquals(23.5, IceSmash.distance(24));
        assertEquals(23.5, IceSmash.distance(25));
    }

    @Test void hitsThinPaneWithRimBetweenTwoClearEnds() {
        var sweep = IceSmash.sweep(0, 0, 1);
        assertTrue(Double.isFinite(sweep.contact(.49, -.1, .49, .6, .1, .51)), "ice rim missed pane");
        assertFalse(Double.isFinite(sweep.contact(.501, -.1, .49, .6, .1, .51)));
        assertFalse(Double.isFinite(sweep.contact(.4, .4, .49, .6, .6, .51)), "box corner outside sphere");
    }

    @Test void rangeIncludesExactContactWithoutOverrun() {
        var last = IceSmash.sweep(0, 0, IceSmash.distance(24) - IceSmash.distance(23));
        assertEquals(1, last.contact(-1, -1, 1, 1, 1, 2), 1e-8, "missing 24-block endpoint");
        assertFalse(Double.isFinite(last.contact(-1, -1, 1.001, 1, 1, 2)), "ice travelled past 24");
    }

    @Test void crystallineBurstHoldsThenDisappearsEvenForLateSpikes() {
        assertEquals(40, IceSmash.BLOOM_TICKS, "ice bloom must last two seconds");
        for (double lag : new double[]{0, .36, .72, 1.08, 1.44}) {
            double previous = 0;
            for (int frame = 0; frame <= 168; frame++) {
                double tick = frame / 4.0, size = IceSmash.bloom(tick, lag);
                assertTrue(size >= 0 && size <= 1);
                if (tick <= lag || tick >= 40) assertEquals(0, size);
                if (tick >= 7 && tick <= 32) assertEquals(1, size, 1e-8, "crystals disappeared during hold");
                assertTrue(tick <= 32 ? size >= previous : size <= previous, "non-monotone ice growth or fade");
                previous = size;
            }
        }
    }
}
