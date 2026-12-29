package com.azhi.mushoku.client;

/** GUI pixels. Above the item bar we can reclaim the space beside a left-handed shield. */
record ModeLayout(int left, int top, int width, boolean stacked, int keyWidth, boolean raisedKey) {
    static ModeLayout layout(int screenWidth, ManaGauge mana, int label, int key) {
        int width = Math.clamp(screenWidth - (screenWidth / 2 + 94) - 2, 64, ManaGauge.WIDTH);
        int left = Math.min(mana.left(), screenWidth - width - 2);
        int cap = Math.max(18, key + 4);
        boolean raised = 42 + cap > width;
        boolean stacked = 44 + label + cap > width;
        return new ModeLayout(left, mana.top() - 2 - (stacked ? 34 : 22), width, stacked,
                Math.min(cap, width - 4), raised);
    }

    int iconsX() { return left + (raisedKey ? (width - 37) / 2 : 2); }
    int keyX() { return left + (raisedKey ? (width - keyWidth) / 2 : width - keyWidth - 3); }
    // Keep a detached key above a stacked plate out of the chant timer's right-hand lane.
    int keyHeight() { return raisedKey ? 11 : 14; }
    int keyY() { return top + (raisedKey ? -keyHeight() : 4); }
    int labelX() { return stacked ? left + width / 2 : (left + 39 + keyX()) / 2; }
    int labelY() { return top + (stacked ? 22 : 7); }
}
