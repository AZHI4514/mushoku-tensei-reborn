package com.azhi.mushoku.client;

/** All dimensions are GUI pixels. Only the middle of the frame may be shortened. */
record ManaGauge(int left, int bottom, int width, Frame frame) {
    static final int WIDTH = 85;
    static final int TAIL = 12;

    // Rows in mana.png. The two narrow plates have a smaller crest below the numbers.
    enum Frame {
        WIDE(0, 22, 19, 21, 5),
        COMPACT(22, 24, 13, 3, 3),
        STACKED(46, 34, 13, 3, 2);

        final int v, height, inset, textLeft, textRight;

        Frame(int v, int height, int inset, int textLeft, int textRight) {
            this.v = v;
            this.height = height;
            this.inset = inset;
            this.textLeft = textLeft;
            this.textRight = textRight;
        }

        int textRoom(int width) { return width - textLeft - textRight; }
    }

    static ManaGauge layout(int screenWidth, int screenHeight, int reserved, int pairWidth, int lineWidth) {
        int left = screenWidth / 2 + 91 + reserved + 3;
        int room = screenWidth - left - 2;
        // Very small windows can fall below Minecraft's 320-wide GUI. Clear the hotbar in that case.
        int minimum = Math.max(32, lineWidth + 5);
        if (room < minimum) {
            room = minimum;
            left = screenWidth - room - 2;
            screenHeight -= 24;
        }
        int width = Math.min(WIDTH, room);
        Frame frame = pairWidth <= Frame.WIDE.textRoom(width) ? Frame.WIDE
                : pairWidth <= Frame.COMPACT.textRoom(width) ? Frame.COMPACT : Frame.STACKED;
        return new ManaGauge(left, screenHeight, width, frame);
    }

    int top() { return bottom - frame.height; }
    int trackLeft() { return left + frame.inset; }
    int length() { return width - frame.inset - 7; }

    int filled(int value, int cap) {
        if (value <= 0) return 0;
        if (value >= cap) return length();
        // Reserve both extremes for true empty / full, even at a cap of 9999.
        return Math.clamp(Math.round((double) value * length() / cap), 1, length() - 1);
    }
}
