package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeepMistTest {
    @Test void waterfallThenHeatThenFrostStayLocalUntilRelease() {
        assertFalse(DeepMist.forming(0).visible());
        var water = DeepMist.forming(.28);
        assertEquals(1, water.water());
        assertEquals(0, water.steam());
        assertEquals(0, water.frost());
        var steam = DeepMist.forming(.63);
        assertEquals(1, steam.steam());
        assertEquals(0, steam.frost());
        assertTrue(steam.water() < water.water());
        var cold = DeepMist.forming(1);
        assertEquals(1, cold.frost());
        assertEquals(0, cold.spread());
        assertEquals(water.radius(), cold.radius());
        assertTrue(cold.radius() < 3);
        var first = DeepMist.active(0);
        assertEquals(cold.water(), first.water(), 1e-9);
        assertEquals(cold.radius(), first.radius());
        assertEquals(cold.steam(), first.steam());
        assertEquals(cold.frost(), first.frost());
    }

    @Test void bankSpreadsOnceAndExpiresWithoutAJump() {
        assertFalse(DeepMist.active(-1).visible());
        var before = DeepMist.active(0);
        for (int i = 1; i <= 4 * 480; i++) {
            var frame = DeepMist.active(i / 4.0);
            assertTrue(frame.radius() >= before.radius() && frame.radius() <= 16);
            assertTrue(frame.fade() <= before.fade() && frame.fade() >= 0);
            assertEquals(i < 4 * 480, frame.visible());
            before = frame;
        }
        var spread = DeepMist.active(42);
        assertEquals(16, spread.radius());
        assertEquals(0, spread.steam());
        assertEquals(0, spread.water());
        assertEquals(1, spread.fade());
        assertEquals(1, DeepMist.active(345).fade());
        assertTrue(DeepMist.active(479).visible());
        assertTrue(DeepMist.active(479).fade() < .002);
        assertFalse(DeepMist.active(480).visible());
    }

    @Test void palmsDipLiftAndOpen() {
        var begin = DeepMist.pose(0, 160);
        assertEquals(0, begin.lift());
        var water = DeepMist.pose(50, 160);
        var heat = DeepMist.pose(103, 160);
        var finish = DeepMist.pose(160, 160);
        assertTrue(water.sky() < 0 && heat.sky() > 0);
        assertTrue(finish.reach() > water.reach() && finish.reach() > heat.reach());
        assertEquals(0, finish.coil(), 1e-9);
        assertEquals(1, finish.lift());
    }
}
