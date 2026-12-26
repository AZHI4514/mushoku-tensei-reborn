package com.azhi.mushoku.magic.core;

import java.util.List;

/** Text and source timing are resource data. Sampling never depends on a client's language or frame rate. */
public record ChantText(List<Line> lines) {
    public static final int FADE_TICKS = 10;
    public static final int RUNE_COUNT = 24;
    public record Line(int start, int end, String lead, String stress, String tail, String zh) {
        public Line {
            if (start < 0 || end <= start || lead == null || tail == null || stress == null || stress.isBlank()
                    || zh == null || zh.isBlank()) throw new IllegalArgumentException("Invalid bilingual line at " + start);
        }
    }
    public ChantText {
        lines = List.copyOf(lines);
        if (lines.isEmpty()) throw new IllegalArgumentException("Empty chant");
        int end = 0;
        for (Line line : lines) {
            if (line.start != end) throw new IllegalArgumentException("Non-contiguous chant at " + end);
            end = line.end;
        }
    }
    public record Beat(int index, double fraction, double opacity) {
        public int side() { return index % 2 == 0 ? -1 : 1; }
        public float reveal(double at, double width) {
            return (float)(opacity * CastingPose.smooth((fraction - at) / width));
        }
    }
    public record Frame(Beat current, Beat fading) {}
    public record Rune(double life, double angle, double opacity) {}
    public record Reading(ChantText text, Frame frame, double age, double released, boolean storm) {
        public double fade() { return CastingPose.smooth(released / FADE_TICKS); }
        public double opacity() { return 1 - fade(); }

        public Rune rune(int index) {
            double slot = (double) index / RUNE_COUNT;
            double cycle = (age - released) / 46 + slot;
            double life = Math.min(1, cycle - Math.floor(cycle) + released / 46);
            double angle = slot * 4 * Math.PI + age * .055 + (index % 2) * Math.PI;
            double glow = CastingPose.smooth(life * 5) * CastingPose.smooth((1 - life) * 3);
            return new Rune(life, angle, opacity() * glow * CastingPose.smooth((age - released) / 7));
        }
    }

    public Reading read(double elapsed, int duration, double released, boolean storm) {
        if (duration <= 0 || elapsed < 0 || released >= FADE_TICKS) return null;
        double progress = Math.min(Math.nextDown(1.0), elapsed / duration);
        return new Reading(this, sample(progress, duration), elapsed + released, released, storm);
    }

    public Frame sample(double progress, int duration) {
        if (!(progress >= 0 && progress < 1) || duration <= 0) return null;
        int total = lines.getLast().end;
        double age = progress * total;
        int i = 0;
        while (i + 1 < lines.size() && age >= lines.get(i).end) i++;
        Line line = lines.get(i);
        double fraction = (age - line.start) / (line.end - line.start);
        double fade = (age - line.start) * duration / (total * (double) FADE_TICKS);
        double opacity = 1 - CastingPose.smooth(fade);
        Beat old = i > 0 && opacity > 0 ? new Beat(i - 1, 1 + .34 * fade, opacity) : null;
        return new Frame(new Beat(i, fraction, 1), old);
    }
}
