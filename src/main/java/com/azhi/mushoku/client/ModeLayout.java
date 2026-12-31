package com.azhi.mushoku.client;

/** GUI pixels. Above the item bar we can reclaim the space beside a left-handed shield. */
record ModeLayout(int left, int top, int width, boolean stacked, int keyWidth, boolean raisedKey, int iconSize, int count) {
    static ModeLayout layout(int screenWidth, ManaGauge mana, int label, int key) {
        return layout(screenWidth, mana, label, key, 2);
    }

    static ModeLayout layout(int screenWidth, ManaGauge mana, int label, int key, int count) {
        int width = Math.clamp(screenWidth - (screenWidth / 2 + 94) - 2, 64, ManaGauge.WIDTH);
        int left = Math.min(mana.left(), screenWidth - width - 2);
        int cap = Math.max(18, key + 4);
        int size = count >= 3 && width < count * 19 + 4 + cap ? 12 : 18;
        int span = (size + 1) * count - 1;
        boolean raised = span + 5 + cap > width;
        boolean stacked = span + 7 + label + cap > width;
        return new ModeLayout(left, mana.top() - 2 - (stacked ? 34 : 22), width, stacked,
                Math.min(cap, width - 4), raised, size, count);
    }

    int span() { return (iconSize + 1) * count - 1; }
    int iconsX() { return left + (raisedKey ? (width - span()) / 2 : 2); }
    int keyX() { return left + (raisedKey ? (width - keyWidth) / 2 : width - keyWidth - 3); }
    // Keep a detached key above a stacked plate out of the chant timer's right-hand lane.
    int keyHeight() { return raisedKey ? 11 : 14; }
    int keyY() { return top + (raisedKey ? -keyHeight() : 4); }
    int labelX() { return stacked ? left + width / 2 : (left + span() + 2 + keyX()) / 2; }
    int labelY() { return top + (stacked ? 22 : 7); }
}
