package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import java.util.ArrayList;
import java.util.List;

/** GUI coordinates are relative to the centre line of the track, x=0 at its left edge. */
public final class ChantGauge {
    static final int WIDTH = 160;
    private static final int MIN_WINDOW = 12;
    private static final int INK = 0xff101521;
    private static final int IVORY = 0xfffff6d4;
    private static final int BRASS = 0xffd8ae70;

    record Window(ChantMode mode, int start, int end, int left, int right) {}

    final List<Window> windows;
    final ChantMode automatic;
    final int duration;

    ChantGauge(ChantPlan plan, int duration) {
        this.duration = duration;
        this.automatic = plan.automatic();
        var spans = new ArrayList<Window>(2);
        int firstPixel = 5;
        if (plan.canSilence() && plan.start(ChantMode.SILENT) < duration) {
            var silent = window(plan, ChantMode.SILENT, firstPixel);
            spans.add(silent);
            firstPixel = silent.right + 2;
        }
        if (plan.canShorten() && plan.start(ChantMode.SHORTENED) < duration)
            spans.add(window(plan, ChantMode.SHORTENED, firstPixel));
        windows = List.copyOf(spans);
    }

    private Window window(ChantPlan plan, ChantMode mode, int firstPixel) {
        int start = plan.start(mode), end = Math.min(plan.endExclusive(mode), duration);
        // Five ticks would occupy less than a pixel on Emperor's 45-second bar.
        // Magnify the interval and compress the following gap, never the time itself.
        int left = Math.clamp(Math.round((float) WIDTH * start / duration), firstPixel, WIDTH - MIN_WINDOW - 1);
        int right = end == duration ? WIDTH : Math.clamp(Math.round((float) WIDTH * end / duration), left + MIN_WINDOW, WIDTH - 1);
        return new Window(mode, start, end, left, right);
    }

    int position(double elapsed) {
        if (elapsed >= duration) return WIDTH;
        int tick = 0, x = 0;
        for (var span : windows) {
            if (elapsed < span.start) return interpolate(elapsed, tick, span.start, x, span.left);
            if (elapsed < span.end) return interpolate(elapsed, span.start, span.end, span.left, span.right);
            tick = span.end;
            x = span.right;
        }
        return interpolate(elapsed, tick, duration, x, WIDTH);
    }

    private static int interpolate(double t, int start, int end, int x, int right) {
        return x + (int) (Math.clamp((t - start) / (end - start), 0, 1) * (right - x));
    }

    String countdown(double elapsed) {
        int units = (int) Math.ceil(Math.max(0, duration - elapsed) * 5);
        return units / 100 + "." + units / 10 % 10 + units % 10;
    }

    record Layout(int baseline, int timerX, int timerY) {}

    /** A second health or air row can leave too little room to stack the timer on a small GUI. */
    static Layout layout(int height, int statusHeight, int timerWidth) {
        int aboveMessages = height - Math.max(86, statusHeight + 27);
        int y = Math.min(height * 2 / 3, aboveMessages);
        if (y >= height / 2 + 34) return new Layout(y, (WIDTH - timerWidth) / 2, -16);
        if (y < height / 2 + 20) y = Math.min(y, height / 2 - 24);
        return new Layout(y, WIDTH + 17, -4);
    }

    public static int color(ChantMode mode) {
        return switch (mode) {
            case FULL -> 0xff36c5c3;
            case SHORTENED -> 0xfff5ab41;
            case SILENT -> 0xffb08bff;
        };
    }

    private static int light(ChantMode mode) {
        return switch (mode) {
            case FULL -> 0xffa1ffef;
            case SHORTENED -> 0xffffe99b;
            case SILENT -> 0xfff6ccff;
        };
    }

    private static int shade(ChantMode mode) {
        return switch (mode) {
            case FULL -> 0xff17577b;
            case SHORTENED -> 0xffa3421f;
            case SILENT -> 0xff5b3499;
        };
    }

    @FunctionalInterface
    interface Pixels {
        void gradient(int x, int y, int right, int bottom, int from, int to);
        default void box(int x, int y, int right, int bottom, int color) {
            gradient(x, y, right, bottom, color, color);
        }
    }

    /** The track and gems are a single batch. Only the digits use the player's font. */
    int paint(Pixels p, double elapsed, int timerWidth, Layout layout) {
        int x = position(elapsed);
        p.box(-3, -5, WIDTH + 3, 6, INK);
        p.box(-2, -4, WIDTH + 2, -3, BRASS);
        p.box(-2, 4, WIDTH + 2, 5, 0xff876342);

        int start = 0;
        var tint = automatic;
        boolean open = false;
        for (var span : windows) {
            boolean active = elapsed >= span.start && elapsed < span.end;
            if (active) {
                tint = span.mode;
                open = true;
            }
            band(p, start, span.right, span.mode, x);
            gate(p, span, active);
            start = span.right;
        }
        if (start < WIDTH) band(p, start, WIDTH, automatic, x);

        int bright = open ? light(tint) : IVORY;
        gem(p, -5, color(windows.isEmpty() ? automatic : windows.getFirst().mode));
        gem(p, WIDTH + 4, color(automatic));
        p.box(x - 1, -3, x + 2, 4, 0x6bffffff);
        p.box(x, -4, x + 1, 5, 0xffffffff);
        p.box(x - 2, 6, x + 3, 10, INK);
        p.box(x, 6, x + 1, 7, bright);
        p.box(x - 1, 7, x + 2, 8, bright);
        p.box(x - 2, 8, x + 3, 9, bright);

        int left = layout.timerX - 4, right = left + timerWidth + 8, y = layout.timerY;
        p.box(left + 2, y - 4, right - 2, y - 3, open ? bright : BRASS);
        p.box(left + 1, y - 3, right - 1, y - 2, INK);
        p.box(left, y - 2, right, y + 9, 0xe6101521);
        p.box(left + 1, y + 9, right - 1, y + 10, INK);
        if (open) {
            p.box(left, y, left + 1, y + 7, bright);
            p.box(right - 1, y, right, y + 7, bright);
        }
        return bright;
    }

    private static void band(Pixels p, int left, int right, ChantMode mode, int x) {
        p.gradient(left, -2, right, 3, shade(mode), color(mode));
        int edge = Math.clamp(x, left, right);
        if (edge > left) {
            p.gradient(left, -2, edge, 3, color(mode), light(mode));
            p.box(left, -2, edge, -1, 0x5effffff);
            p.box(left, 2, edge, 3, 0x49090524);
        }
        if (edge < right) p.box(edge, -2, right, 3, 0xae0d1220);
    }

    private static void gate(Pixels p, Window w, boolean open) {
        int accent = open ? 0xffffffff : light(w.mode);
        p.box(w.left, -2, w.right, 3, open ? 0x72ffffff : color(w.mode) & 0x76ffffff);
        for (int side = -1; side <= 1; side += 2) {
            int y = side * 4;
            p.box(w.left, y - 1, w.right, y + 2, INK);
            p.box(w.left, y, w.right, y + 1, accent);
            p.box(w.left, y - 1, w.left + 1, y + 2, accent);
            p.box(w.right - 1, y - 1, w.right, y + 2, accent);
            if (open) p.box(w.left + 1, y + side, w.right - 1, y + side + 1, accent);
        }
    }

    private static void gem(Pixels p, int x, int color) {
        for (int i = -5; i <= 5; i++) {
            int radius = 5 - Math.abs(i);
            p.box(x - radius, i, x + radius + 1, i + 1, INK);
            if (radius >= 1) p.box(x - radius + 1, i, x + radius, i + 1, i < 0 ? IVORY : BRASS);
            if (radius >= 2) p.box(x - radius + 2, i, x + radius - 1, i + 1, INK);
            if (radius >= 3) p.box(x - radius + 3, i, x + radius - 2, i + 1, color);
        }
        p.box(x - 1, -1, x, 0, 0xffffffff);
    }
}
