package com.azhi.mushoku.magic.core.fire;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FireballBloomTest {
    @Test void onlyStraightUpWithRoundingIsAccepted() {
        assertTrue(Fireball.straightUp(0, 1, 0));
        assertTrue(Fireball.straightUp(3e-8, 1, -4e-8));
        assertFalse(Fireball.straightUp(0, -1, 0));
        assertFalse(Fireball.straightUp(0, 0, 0));
        assertFalse(Fireball.straightUp(0, 0, 1));
        assertFalse(Fireball.straightUp(.001, .9999995, 0));
        assertFalse(Fireball.straightUp(0, .9999995, -.001));
    }

    @Test void observersShareTheSameShellEvenWhenOneIsBudgetLimited() {
        var full = FireballBloom.sparks(4514, FireballBloom.SPARKS);
        assertArrayEquals(Arrays.copyOf(full, 18), FireballBloom.sparks(4514, 18));
        assertNotEquals(full[0], FireballBloom.sparks(4515, 1)[0]);
        assertTrue(Arrays.stream(full).mapToInt(FireballBloom.Spark::colour).distinct().count() >= 5);
        assertTrue(Arrays.stream(full).anyMatch(s -> s.position(23).y() > 5));
        assertTrue(Arrays.stream(full).anyMatch(s -> s.position(23).y() < -5));
    }

    @Test void sparksOpenFromTheCentreBendDownAndFadeCompletely() {
        for (var spark : FireballBloom.sparks(9, FireballBloom.SPARKS)) {
            assertEquals(0, spark.opacity(0));
            assertEquals(0, spark.position(spark.delay()).length());
            assertTrue(spark.opacity(13) > .6);
            assertTrue(spark.position(13).length() > 1);
            assertTrue(spark.position(36).y() < spark.position(29).y());
            assertEquals(0, spark.opacity(FireballBloom.TICKS));
        }
    }
}
