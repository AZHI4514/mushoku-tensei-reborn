package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class IceBladeTest {
    @Test void lastsExactlyTwelveSeconds() {
        assertTrue(IceBlade.alive(0, 0));
        assertTrue(IceBlade.alive(IceBlade.DURATION_TICKS - 1, 0));
        assertFalse(IceBlade.alive(IceBlade.DURATION_TICKS, 0));
        assertFalse(IceBlade.alive(-1, 0));
    }

    @Test void onlyFirstSwingPerTargetDealsDamage() {
        var struck = new HashSet<UUID>();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        assertTrue(IceBlade.firstHit(struck, first));
        assertFalse(IceBlade.firstHit(struck, first));
        assertTrue(IceBlade.firstHit(struck, second));
        assertEquals(2, struck.size());
    }

    @Test void switchingSlotEndsBladeWithoutTouchingStack() {
        assertTrue(IceBlade.sameSlot(3, 3));
        assertFalse(IceBlade.sameSlot(4, 3));
    }

    @Test void beginnerNumbersMatchSettingBible() {
        assertEquals(4, IceBlade.MANA);
        assertEquals(240, IceBlade.DURATION_TICKS);
        assertEquals(6, IceBlade.DAMAGE);
    }
}
