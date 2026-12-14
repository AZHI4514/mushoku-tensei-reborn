package com.azhi.mushoku.magic.core;

import java.util.List;

/** Text and source timing are resource data. Sampling never depends on a client's language or frame rate. */
public record ChantText(List<Line> lines) {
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
    public Frame sample(double progress, int duration) {
        if (!(progress >= 0 && progress < 1) || duration <= 0) return null;
        int total = lines.getLast().end;
        double age = progress * total;
        int i = 0;
        while (i + 1 < lines.size() && age >= lines.get(i).end) i++;
        Line line = lines.get(i);
        double fraction = (age - line.start) / (line.end - line.start);
        double fade = (age - line.start) * duration / (total * 4.0);
        Beat old = i > 0 && fade < 1 ? new Beat(i - 1, 1 + .12 * fade, 1 - CastingPose.smooth(fade)) : null;
        return new Frame(new Beat(i, fraction, 1), old);
    }
}
