package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.SpellView;
import java.util.List;

/** Coordinates are logical GUI pixels. Keep a full page even under forced Unicode scaling. */
final class PanelLayout {
    static final int AFTER_TABS = 188;
    static final int MARGIN = 12;
    private static final int GAP = 8;

    private PanelLayout() {}

    static float scale(int width, int height) {
        return Math.min(1f, Math.min(Math.max(1, width) / 320f, Math.max(1, height) / 240f));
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
