package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.ChantText;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/** A whole bilingual line is laid out once, even while only its first letter is visible. */
record ChantVerse(Vector origin, float scale, List<Glyph> glyphs, double duration, double typedAt) {
    static final int GOLD = 0xffdf9c;
    private static final int WHITE = 0xe1edff;
    private static final float CHINESE = 1.42f;

    record Glyph(String value, float x, float y, float size, int color, double at) {}

    /** Owned by a single cast. A clock refresh or a fade must not sample the player's pose again. */
    static final class Track {
        private int index = -1;
        private ChantVerse current, previous;

        ChantVerse current(int line, Supplier<ChantVerse> spawn) {
            if (line != index) {
                previous = line == index + 1 ? current : null;
                current = spawn.get();
                index = line;
            }
            return current;
        }

        ChantVerse previous() { return previous; }
    }

    static ChantVerse spawn(ChantText.Line line, double duration, int side, int tint, ToIntFunction<String> width,
                            Vector center, Vector right, float playerScale) {
        String lead = line.lead().isBlank() ? "" : line.lead() + " ";
        String tail = line.tail().isBlank() ? "" : " " + line.tail();
        String english = lead + line.stress() + tail;
        int letters = english.codePointCount(0, english.length());
        int chinese = line.zh().codePointCount(0, line.zh().length());
        // About 33 keystrokes/s. Leave at least 40% of even a shortened beat to read the complete line.
        double typedAt = Math.min(.6 * duration, .6 * (Math.max(letters, chinese) - 1));
        int enWidth = width.applyAsInt(english);
        float zhWidth = width.applyAsInt(line.zh()) * CHINESE;
        float ornament = zhWidth * .5f + 8;
        int diamond = width.applyAsInt("◇");
        float span = Math.max(enWidth, (ornament + diamond) * 2);
        float size = Math.min(.0115f, 1.52f / span);
        // Keep the full line clear of the crosshair. Only the billboard rotation changes after spawning.
        Vector origin = center.plus(right.times(side * (.45 + span * size * .5) * playerScale));

        var glyphs = new ArrayList<Glyph>(letters + chinese + 2);
        float x = -enWidth * .5f;
        int stressEnd = lead.length() + line.stress().length();
        for (int i = 0, n = 0; i < english.length(); n++) {
            String value = Character.toString(english.codePointAt(i));
            int color = i >= lead.length() && i < stressEnd ? GOLD : WHITE;
            if (!value.isBlank()) glyphs.add(new Glyph(value, x, 6, 1, color, time(n, letters, typedAt)));
            x += width.applyAsInt(value);
            i += value.length();
        }
        x = -zhWidth * .5f;
        for (int i = 0, n = 0; i < line.zh().length(); n++) {
            String value = Character.toString(line.zh().codePointAt(i));
            glyphs.add(new Glyph(value, x, -10, CHINESE, 0xfff4d6, time(n, chinese, typedAt)));
            x += width.applyAsInt(value) * CHINESE;
            i += value.length();
        }
        glyphs.add(new Glyph("◇", -ornament - diamond, -8, 1, tint, 0));
        glyphs.add(new Glyph("◇", ornament, -8, 1, tint, typedAt));
        return new ChantVerse(origin, size * playerScale, List.copyOf(glyphs), duration, typedAt);
    }

    private static double time(int index, int count, double end) {
        return end * index / Math.max(1, count - 1);
    }

    boolean visible(Glyph glyph, double fraction) {
        return fraction * duration >= glyph.at;
    }

    float offsetY(Glyph glyph, double fraction, double age) {
        double finished = fraction * duration - typedAt;
        if (finished <= 0) return 0;
        return (float) (.65 * CastingPose.smooth(finished / 2) * Math.sin(age * .46 + glyph.x * .12));
    }
}
