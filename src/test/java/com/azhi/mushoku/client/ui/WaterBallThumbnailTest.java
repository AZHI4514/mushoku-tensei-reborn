package com.azhi.mushoku.client.ui;

import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaterBallThumbnailTest {
    @Test void waterBallKeepsHardEdgesAndALimitedPalette() throws IOException {
        String path = "/assets/mushoku_tensei_reborn/textures/gui/magic/water_cube.png";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            var image = ImageIO.read(stream);
            assertNotNull(image, "Unreadable thumbnail " + path);
            assertEquals(96, image.getWidth());
            assertEquals(96, image.getHeight());

            int[] pixels = image.getRGB(0, 0, 96, 96, null, 0, 96);
            long transparent = Arrays.stream(pixels).filter(p -> (p >>> 24) == 0).count();
            long opaque = Arrays.stream(pixels).filter(p -> (p >>> 24) == 255).count();
            long colors = Arrays.stream(pixels).filter(p -> (p >>> 24) == 255).distinct().count();

            // The other spell thumbnails use 8–40 opaque colors on a transparent background.
            assertAll(
                    () -> assertEquals(0, pixels.length - transparent - opaque, "Water ball has partially transparent pixels"),
                    () -> assertTrue(transparent > 0, "Water ball needs a transparent background"),
                    () -> assertTrue(colors >= 8 && colors <= 40,
                            "Expected 8–40 solid colors for the water ball, found " + colors));
        }
    }
}
