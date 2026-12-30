package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import java.util.List;

/** Coordinates are logical GUI pixels. Keep a full page even under forced Unicode scaling. */
final class PanelLayout {
    static final int AFTER_TABS = 188;
    static final int MARGIN = 12;
    private static final int GAP = 8;

    private PanelLayout() {}

    static float scale(int width, int height) {
        return Math.min(1f, Math.min(Math.max(1, width) / 320f, Math.max(1, height) / (240f + Row.SPACE)));
    }

    /** The ten fixed slots and the page share a single zoom and vertical center. */
    record Row(int left, int top) {
        static final int SIZE = 26;
        private static final int GAP = 3, INSET = 4;
        static final int WIDTH = SpellProgress.BAR_SIZE * (SIZE + GAP) - GAP + 2 * INSET;
        static final int HEIGHT = SIZE + 2 * INSET;
        static final int SPACE = HEIGHT + 4;

        static Row above(int pageLeft, int pageTop, int pageWidth) {
            return new Row(pageLeft + (pageWidth - WIDTH) / 2, pageTop - SPACE);
        }

        int x(int slot) { return left + INSET + slot * (SIZE + GAP); }
        int y() { return top + INSET; }
    }

    /** Top to bottom, wrapping to a second column only on unusually short screens. */
    record Bar(int top, int rows, int size) {
        int x(int index) { return 5 + index / rows * (size + 6); }
        int y(int index) { return top + index % rows * (size + 1); }
    }

    static Bar bar(int height, int count) {
        int room = height - 36;
        int rows = count * 18 <= room ? count : (count + 1) / 2;
        int size = Math.min(24, room / rows - 1);
        int span = rows * (size + 1) - 1;
        return new Bar(Math.min((height - span) / 2, height - 28 - span), rows, size);
    }

    /** Reserve the current spell first. The folio title is optional on smaller screens. */
    static int currentStart(int width, int titleWidth, int currentWidth) {
        int afterTitle = AFTER_TABS + titleWidth + GAP;
        return afterTitle + currentWidth <= width - MARGIN ? afterTitle : AFTER_TABS;
    }

    /** A changed school, rank or data pack can leave the old page outside the visible list. */
    static int pageIndex(List<SpellView.Entry> spells, String id) {
        for (int i = 0; i < spells.size(); i++) {
            if (spells.get(i).id().equals(id)) return i;
        }
        return 0;
    }
}
