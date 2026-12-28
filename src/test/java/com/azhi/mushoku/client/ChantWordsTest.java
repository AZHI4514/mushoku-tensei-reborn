package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.ChantText;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ChantWordsTest {
    @Test void shortenedKeepsWholeFinalPhrasesAndSilentSuppressesTheScript() {
        for (int count : new int[]{3, 4, 8}) {
            var full = new ChantText(IntStream.range(0, count)
                    .mapToObj(i -> new ChantText.Line(i * 20, (i + 1) * 20, "", "word " + i, "", "咏文" + i))
                    .toList());
            var words = ChantWords.of(full);
            assertSame(full, words.forMode(FULL));
            assertNull(words.forMode(SILENT));
            var shortText = words.forMode(SHORTENED);
            assertTrue(shortText.lines().size() < count);
            assertEquals(0, shortText.lines().getFirst().start());
            assertEquals(full.lines().getLast().stress(), shortText.lines().getLast().stress());
            assertEquals(full.lines().getLast().zh(), shortText.lines().getLast().zh());
            assertEquals(shortText.lines().size() - 1, shortText.read(40, 40, 0, false).frame().current().index());
        }
    }
}
