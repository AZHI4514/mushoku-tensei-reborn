package com.azhi.mushoku.client.ui;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IceBladeArtTest {
    private BufferedImage texture(String path) throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/mushoku_tensei_reborn/textures/" + path + ".png")) {
            assertNotNull(stream, path);
            return ImageIO.read(stream);
        }
    }

    @Test void coverUsesLogicalPixels() throws Exception {
        // At GUI scale 2 a 64x64 book is sampled into 32x32 pixels. Either texel must give the same colour.
        var cover = texture("item/spell_book_water_ice_blade");
        assertEquals(64, cover.getWidth());
        assertEquals(64, cover.getHeight());
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                assertEquals(cover.getRGB(x & ~1, y & ~1), cover.getRGB(x, y),
                        "Ice Blade cover splits a 2x2 pixel at " + x + "," + y);
            }
        }
    }

    @Test void illustrationIsNotAnExistingIceSpell() throws Exception {
        var blade = texture("gui/magic/water_ice_blade");
        assertEquals(96, blade.getWidth());
        assertEquals(96, blade.getHeight());
        for (var id : new String[]{"water_ice_smash", "water_icicle_edge"}) {
            var other = texture("gui/magic/" + id);
            int different = 0;
            for (int y = 0; y < 96; y++)
                for (int x = 0; x < 96; x++)
                    if (blade.getRGB(x, y) != other.getRGB(x, y)) different++;
            assertTrue(different > 96, "Ice Blade duplicates " + id);
        }
    }
}
