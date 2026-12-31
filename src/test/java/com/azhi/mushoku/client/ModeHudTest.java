package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.SpellMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ModeHudTest {
    @Test void rememberedBySpellAndResetWithTheLevel() {
        var choices = new ModeSelection();
        assertEquals(DEFAULT, choices.current(null));
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        choices.toggle(Spell.FIREBALL);
        assertEquals(FIREWORKS, choices.current(Spell.FIREBALL));
        assertEquals(WALL, choices.current(Spell.FORTRESS));
        choices.toggle(Spell.FORTRESS);
        choices.toggle(Spell.EX_FLAME);
        assertEquals(DEFAULT, choices.current(Spell.EX_FLAME));
        assertEquals(FIREWORKS, choices.current(Spell.FIREBALL));
        choices.toggle(Spell.FIREBALL);
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        assertEquals(FORTRESS, choices.current(Spell.FORTRESS));
        choices.toggle(Spell.FIREBALL);
        choices.reset();
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        assertEquals(WALL, choices.current(Spell.FORTRESS));
    }

    @Test void onlyTheSelectedSpellAcceptsItsOwnModes() {
        for (var mode : SpellMode.values()) {
            assertEquals(mode == ATTACK || mode == FIREWORKS, mode.matches(Spell.FIREBALL));
            assertEquals(mode == WALL || mode == FORTRESS, mode.matches(Spell.FORTRESS));
            assertEquals(mode == DEFAULT, mode.matches(Spell.WATER));
            boolean healing = mode == SELF || mode == OTHER || mode == TREE;
            assertEquals(healing, mode.matches(Spell.HEALING));
            assertEquals(healing, mode.matches(Spell.EX_HEALING));
            boolean weather = mode == RAIN || mode == CLEAR || mode == THUNDER || mode == SNOW;
            assertEquals(weather, mode.matches(Spell.TORNADO));
            var twice = mode.alternate().alternate();
            assertEquals(mode, weather ? twice.alternate().alternate() : healing ? twice.alternate() : twice);
        }
        assertEquals(WALL, earth(FortressPlan.Mode.WALL));
        assertEquals(FORTRESS, earth(FortressPlan.Mode.FORTRESS));
    }

    @Test void weatherChoicesAreIndependentAndAllFourFitWithLongKeys() {
        var choices = new ModeSelection();
        for (var expected : new SpellMode[]{RAIN, CLEAR, THUNDER, SNOW, RAIN}) {
            assertEquals(expected, choices.current(Spell.TORNADO));
            choices.toggle(Spell.TORNADO);
            assertEquals(SELF, choices.current(Spell.HEALING));
        }
        choices.reset();
        assertEquals(RAIN, choices.current(Spell.TORNADO));
        for (int w = 320; w <= 512; w++)
            for (int reserved : new int[]{0, 29})
                for (int key : new int[]{6, 18, 66, 109}) {
                    var plate = ModeLayout.layout(w, ManaGauge.layout(w, 240, reserved, 54, 30), 44, key, 4);
                    int end = plate.iconsX() + 4 * plate.iconSize() + 3;
                    assertTrue(plate.iconsX() >= plate.left() + 2 && end <= plate.left() + plate.width() - 2);
                    assertTrue(plate.stacked() && plate.keyY() >= 159);
                    assertTrue(plate.raisedKey() ? plate.keyY() + plate.keyHeight() <= plate.top() : end <= plate.keyX());
                }
    }

    @Test void healingCyclesThreeIndependentChoices() {
        var selection = new ModeSelection();
        for (var expected : new SpellMode[]{SELF, OTHER, TREE, SELF}) {
            assertEquals(expected, selection.current(Spell.HEALING));
            selection.toggle(Spell.HEALING);
            assertEquals(ATTACK, selection.current(Spell.FIREBALL));
            assertEquals(WALL, selection.current(Spell.FORTRESS));
        }
        selection.reset();
        assertEquals(SELF, selection.current(Spell.HEALING));
    }

    @Test void switchingHealingRanksNeverChangesTheOtherSpellsTarget() {
        var choices = new ModeSelection();
        choices.toggle(Spell.HEALING);
        choices.toggle(Spell.HEALING);
        assertEquals(SELF, choices.current(Spell.EX_HEALING), "Ex Healing inherited the beginner tree mode");
        choices.toggle(Spell.EX_HEALING);
        assertEquals(OTHER, choices.current(Spell.EX_HEALING));
        assertEquals(TREE, choices.current(Spell.HEALING));
        choices.reset();
        assertEquals(SELF, choices.current(Spell.EX_HEALING));
        assertEquals(SELF, choices.current(Spell.HEALING));
    }

    @Test void threeIconsFitAtEveryVanillaWidth() {
        for (int w = 320; w <= 512; w++)
            for (int key : new int[]{18, 30, 66})
                for (int reserved : new int[]{0, 29}) {
                    var mana = ManaGauge.layout(w, 240, reserved, 54, 30);
                    var plate = ModeLayout.layout(w, mana, 30, key, 3);
                    int end = plate.iconsX() + 3 * plate.iconSize() + 2;
                    assertEquals(end, plate.iconsX() + plate.span());
                    assertTrue(plate.stacked() && plate.keyY() >= 159);
                    assertTrue(end <= plate.left() + plate.width() - 2);
                    assertTrue(plate.raisedKey() || end <= plate.keyX());
                }
    }

    @Test void clearOfHotbarManaAndStatusEvenWithShieldAndLongBindings() {
        for (int w : new int[]{320, 321, 340, 360, 391, 480, 640, 1280})
            for (int reserved : new int[]{0, 24, 29})
                for (int label : new int[]{18, 40, 50})
                    for (int key : new int[]{6, 17, 18, 19, 28, 63, 109}) {
                        var mana = ManaGauge.layout(w, 240, reserved, 54, 30);
                        var plate = ModeLayout.layout(w, mana, label, key);
                        int left = plate.left(), right = left + plate.width();
                        assertTrue(left >= w / 2 + 94 && right <= w - 2);
                        assertEquals(mana.top() - 2, plate.top() + (plate.stacked() ? 34 : 22));
                        assertTrue(plate.keyY() >= 240 - 86 + 5,
                                () -> "Spell mode key overlaps the chant timer: " + plate + " at " + w + ", reserve=" + reserved);
                        assertTrue(plate.keyX() >= left + 2 && plate.keyX() + plate.keyWidth() <= right - 2);
                        assertTrue(plate.iconsX() >= left + 2 && plate.iconsX() + 37 <= right - 2);
                        assertTrue(plate.raisedKey() ? plate.keyY() + plate.keyHeight() <= plate.top()
                                : plate.keyX() >= plate.iconsX() + 37);
                        if (plate.stacked()) {
                            assertTrue(plate.labelY() >= plate.top() + 21 && plate.width() >= label + 14);
                        } else {
                            int x = plate.labelX() - label / 2;
                            assertTrue(x > plate.iconsX() + 37 && x + label < plate.keyX());
                        }
                    }
        assertFalse(ModeLayout.layout(480, ManaGauge.layout(480, 360, 0, 42, 24), 18, 19).stacked(),
                "An 18px label and 19px key should still fit on a single 85px plate");
    }

    @Test void defaultKeyUsesTheMeasuredVanillaFontWidth() {
        // The three glyphs in ALT advance by 6 GUI pixels each, including the last side bearing.
        var wide = ModeLayout.layout(480, ManaGauge.layout(480, 360, 0, 42, 24), 18, 18);
        assertFalse(wide.stacked(), "Vanilla ALT forces an extra row for a Chinese mode name");
        var narrow = ModeLayout.layout(320, ManaGauge.layout(320, 240, 29, 54, 30), 48, 18);
        assertTrue(narrow.stacked());
        assertFalse(narrow.raisedKey(), "Vanilla ALT should stay next to both icons at 320px");
    }
}
