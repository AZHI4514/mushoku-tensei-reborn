package com.azhi.mushoku.client;

import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Creative slots sample the 64 px sprite at 32 px. Each texel must have one unambiguous colour. */
class AbsoluteZeroCoverTest {
    @Test void stablePixelsAtCreativeScale() throws IOException {
        var path = Path.of("src/main/resources/assets/mushoku_tensei_reborn/textures/item",
                "spell_book_water_absolute_zero.png");
        var image = ImageIO.read(path.toFile());
        assertEquals(64, image.getWidth());
        assertEquals(64, image.getHeight());
        int opaque = 0;
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int pixel = image.getRGB(x, y);
            int alpha = pixel >>> 24;
            assertTrue(alpha == 0 || alpha == 255, "Translucent textbook texel at " + x + "," + y);
            assertEquals(image.getRGB(x & ~1, y & ~1), pixel, "Split 2x2 textbook texel at " + x + "," + y);
            if (alpha > 0) opaque++;
        }
        assertTrue(opaque > 0 && opaque < 4096, "Missing cover or transparent margin");
    }
}
