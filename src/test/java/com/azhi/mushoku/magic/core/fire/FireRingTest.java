package com.azhi.mushoku.magic.core.fire;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FireRingTest {
    @Test void mobileCylinderUsesHorizontalRadiusAndExactLifetime() {
        assertTrue(FireRing.inRange(-3, 0));
        assertTrue(FireRing.inRange(0, 3));
        assertTrue(FireRing.inRange(2, 2));
        assertFalse(FireRing.inRange(2.2, -2.2));
        assertFalse(FireRing.inRange(0, -3.001));
        assertFalse(FireRing.active(-1));
        assertTrue(FireRing.active(0));
        assertTrue(FireRing.active(199));
        assertFalse(FireRing.active(200));
    }

    @Test void handLiftsCoilsAndGoesDarkBeforeTheFlash() {
        assertEquals(0, FireRing.gather(0, 100).lift());
        assertEquals(1, FireRing.gather(5, 100).lift());
        assertTrue(FireRing.gather(90, 100).coil() > FireRing.gather(35, 100).coil());
        assertTrue(FireRing.gather(100, 100).reach() > .6);
        assertEquals(0, FireRing.palm(0));
        assertTrue(FireRing.palm(.96) > FireRing.palm(.3));
        assertTrue(FireRing.palm(.99) < .15);
        assertEquals(0, FireRing.palm(1), 1e-6);
    }

    @Test void singleOpeningSurgeThenPulsesAndSettling() {
        assertEquals(1, FireRing.flame(0).burst());
        assertTrue(FireRing.flame(5).burst() > FireRing.flame(10).burst());
        assertEquals(0, FireRing.flame(16).burst());
        assertTrue(FireRing.flame(27).swell() > .9);
        assertTrue(FireRing.flame(42).swell() < .1);
        assertTrue(FireRing.flame(55).swell() > .9);
        assertEquals(1, FireRing.flame(185).strength());
        assertTrue(FireRing.flame(196).strength() < .5);
        assertEquals(0, FireRing.flame(200).strength());
    }
}
