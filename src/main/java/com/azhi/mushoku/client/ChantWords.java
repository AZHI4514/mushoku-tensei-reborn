package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantText;
import java.util.List;

/** Preserve whole bilingual phrases and the spell name at the end of a shortened chant. */
record ChantWords(ChantText full, ChantText shortened) {
    ChantText forMode(ChantMode mode) {
        return switch (mode) {
            case FULL -> full;
            case SHORTENED -> shortened;
            case SILENT -> null;
        };
    }

    static ChantWords of(ChantText full) {
        List<ChantText.Line> lines = full.lines();
        int count = Math.max(1, Math.round(lines.size() * .4f));
        var last = lines.subList(lines.size() - count, lines.size());
        int start = last.getFirst().start();
        var shortened = new ChantText(last.stream().map(line ->
                new ChantText.Line(line.start() - start, line.end() - start, line.lead(), line.stress(),
                        line.tail(), line.zh())).toList());
        return new ChantWords(full, shortened);
    }
}
