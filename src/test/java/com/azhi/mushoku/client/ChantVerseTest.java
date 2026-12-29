package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.ChantText;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChantVerseTest {
    private static final ChantText.Line LINE = new ChantText.Line(0, 32, "the great", "protection", "of water", "水之加护");
    private static final Vector CENTER = new Vector(0, 1.89, 2);
    private static final Vector RIGHT = new Vector(-1, 0, 0);

    private static ChantVerse spawn(ChantText.Line line, double ticks, Vector eye, int side) {
        return ChantVerse.spawn(line, ticks, side, 0x91f3ff, s -> s.codePointCount(0, s.length()) * 6,
                eye, RIGHT, 1);
    }

    private static String row(ChantVerse verse, double fraction, boolean english) {
        return verse.glyphs().stream().filter(g -> (g.y() > 0) == english && !g.value().equals("◇"))
                .filter(g -> verse.visible(g, fraction)).map(ChantVerse.Glyph::value).collect(Collectors.joining());
    }

    @Test void typesInsideWordsAndChineseWithoutSplittingCodePoints() {
        var verse = spawn(LINE, 32, CENTER, -1);
        assertEquals("t", row(verse, 0, true), "the first word must not appear in one frame");
        assertEquals("th", row(verse, .025, true));
        assertEquals("水", row(verse, 0, false));
        assertEquals("水之", row(verse, .21, false));
        assertEquals("protection", verse.glyphs().stream().filter(g -> g.color() == ChantVerse.GOLD)
                .map(ChantVerse.Glyph::value).collect(Collectors.joining()));
        var unicode = spawn(new ChantText.Line(0, 40, "", "Fire!", "", "𠀀焰！"), 40, CENTER, 1);
        assertEquals("𠀀", row(unicode, 0, false));
        assertEquals("𠀀焰！", row(unicode, .6, false));
    }

    @Test void writingStaysLevelThenMovesSlightlyAboveAndBelowTheBaseline() {
        var verse = spawn(LINE, 32, CENTER, -1);
        for (var glyph : verse.glyphs()) {
            for (double t = 0; t < verse.typedAt(); t += .25) {
                if (verse.visible(glyph, t / 32))
                    assertEquals(0, verse.offsetY(glyph, t / 32, t), "a partial line moved while typing");
            }
            float low = 0, high = 0;
            for (double t = verse.typedAt(); t < 32; t += .25) {
                float y = verse.offsetY(glyph, t / 32, t);
                assertTrue(Math.abs(y) < 1, "more than one font pixel");
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
            assertTrue(low < -.25 && high > .25, "completed glyphs must bob both ways");
        }
    }

    @Test void eachCastKeepsItsOwnWorldPositionsAcrossMovementRefreshAndFade() {
        var track = new ChantVerse.Track();
        var first = track.current(0, () -> spawn(LINE, 32, CENTER, -1));
        var moved = new Vector(9, 4, 6);
        var same = track.current(0, () -> spawn(LINE, 32, moved, -1));
        assertEquals(first.origin(), same.origin(), "walking moved an existing line");
        assertTrue(first.origin().x() > CENTER.x());
        var next = track.current(1, () -> spawn(LINE, 32, moved, 1));
        assertTrue(next.origin().x() < moved.x());
        assertSame(first, track.previous(), "the fading line must keep its original location");
        var restart = new ChantVerse.Track();
        assertNotEquals(first.origin(), restart.current(0, () -> spawn(LINE, 32, moved, -1)).origin());
        assertNull(restart.previous());
        track.current(3, () -> spawn(LINE, 32, moved, 1));
        assertNull(track.previous(), "a skipped line must not be invented at the new location");
    }

    @Test void compressedBeatsSpeedUpAndInterruptionNeverFinishesTheLine() {
        var text = new ChantText(List.of(LINE));
        var verse = spawn(LINE, 12, CENTER, 1);
        assertEquals("thegreatprotectionofwater", row(verse, .61, true));
        assertEquals("水之加护", row(verse, .61, false));
        var early = text.read(2, 12, 0, false);
        var fade = text.read(2, 12, 7, false);
        String partial = row(verse, early.frame().current().fraction(), true);
        assertTrue(partial.startsWith("the") && partial.length() < 12);
        assertEquals(partial, row(verse, fade.frame().current().fraction(), true));
        assertEquals(0, verse.offsetY(verse.glyphs().getFirst(), fade.frame().current().fraction(), fade.age()));
    }
}
