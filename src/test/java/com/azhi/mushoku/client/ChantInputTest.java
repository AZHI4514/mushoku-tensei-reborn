package com.azhi.mushoku.client;

import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.client.ChantInput.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class ChantInputTest {
    @Test void keyUpIsIntentionalOnlyWhilePlaying() {
        var input = new ChantInput();
        assertEquals(START, input.poll(100, true, true, true));
        assertEquals(NONE, input.poll(104, true, true, true));
        assertEquals(5.25, input.elapsed(105.25));
        assertEquals(RELEASE, input.poll(107, false, false, true));
        assertFalse(input.held());
        assertEquals(NONE, input.poll(108, false, false, true));
    }

    @Test void focusLossCancelsEvenWhenItClearsTheKeyInAWindow() {
        for (boolean down : new boolean[] {false, true}) {
            var input = new ChantInput();
            assertEquals(START, input.poll(1, true, true, true));
            assertEquals(CANCEL, input.poll(7, false, down, false));
            assertEquals(NONE, input.poll(8, false, false, true));
            assertEquals(NONE, input.poll(9, true, true, false));
            assertEquals(NONE, input.poll(10, false, true, true));
        }
    }

    @Test void openingAndClosingAScreenBetweenTicksIsStillAnInterrupt() {
        var input = new ChantInput();
        assertEquals(START, input.poll(1, true, true, true));
        input.interrupt();
        assertEquals(CANCEL, input.poll(41, false, false, true));
        assertEquals(START, input.poll(43, true, true, true));
        input.reset();
        assertEquals(NONE, input.poll(44, false, false, true));
    }

    @Test void frameReleaseCannotBeDelayedOrRepeatedByTheNextTick() {
        var input = new ChantInput();
        assertEquals(START, input.poll(10, true, true, true));
        assertEquals(9.75, input.elapsed(19.75));
        assertEquals(RELEASE, input.poll(19, false, false, true));
        assertEquals(NONE, input.poll(20, false, false, true));
        assertEquals(START, input.poll(21, true, true, true));
        assertEquals(0.25, input.elapsed(21.25));
        input.interrupt();
        assertEquals(CANCEL, input.poll(26, false, false, true));
        assertEquals(NONE, input.poll(26, false, false, true));
    }
}
