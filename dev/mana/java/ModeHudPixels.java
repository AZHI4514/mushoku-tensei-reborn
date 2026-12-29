package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import static com.azhi.mushoku.magic.runtime.ManaHudCheck.ink;
import static com.azhi.mushoku.magic.runtime.ManaHudCheck.rgb;

/** Match the two actual icon tiles, including the active bezel, without asking the HUD for its state. */
final class ModeHudPixels {
    private static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,
            "textures/gui/magic/spell_modes.png");

    private static boolean tile(NativeImage image, int scale, int x, int y, NativeImage art,
                                int u, int v, int width, int height) {
        for (int dy = 0; dy < height; dy++) for (int dx = 0; dx < width; dx++) {
            int abgr = art.getPixelRGBA(u + dx, v + dy);
            if ((abgr >>> 24) != 0 && rgb(image, scale, x + dx, y + dy) != (Integer.reverseBytes(abgr) >>> 8))
                return false;
        }
        return true;
    }

    static String inspect(String name, int scale, NativeImage image) throws Exception {
        int w = image.getWidth() / scale, h = image.getHeight() / scale;
        int expected = switch (name) {
            case "full", "rebound", "partial" -> 0;
            case "wall" -> 2;
            case "castle", "locked", "cancel", "offhand", "longKey" -> 3;
            case "water", "hidden", "spectator" -> -1;
            default -> 1;
        };
        var mc = Minecraft.getInstance();
        try (var in = mc.getResourceManager().open(ART); var art = NativeImage.read(in)) {
            int count = 0, lock = 0, ix = 0, iy = 0;
            for (int y = h - 82; y < h - 24; y++) for (int x = w / 2 + 94; x < w - 2; x++) {
                int pixel = rgb(image, scale, x, y);
                if (x <= w - 18 && pixel == 0xffd677) {
                    // The first gold pixel in an active 18px tile is at (3, 1).
                    for (int slot = 0; slot < 4; slot++) {
                        if (!tile(image, scale, x - 3, y - 1, art, slot * 18, 0, 18, 18)) continue;
                        if (slot != expected) return "FAIL expected mode=" + expected + " visible=" + slot;
                        ix = x - 3;
                        iy = y - 1;
                        int other = ix + (slot % 2 == 0 ? 19 : -19);
                        if (other < w / 2 + 94 || other + 18 > w - 2
                                || !tile(image, scale, other, iy, art, (slot ^ 1) * 18, 18, 18, 18))
                            return "FAIL inactive mode missing";
                        count++;
                    }
                }
                if (x + 8 <= w && pixel == 0xfffce2 && tile(image, scale, x, y, art, 72, 4, 8, 5)) lock++;
            }
            if (expected < 0) return count == 0 ? "no mode" : "FAIL unexpected Alt HUD";
            if (count != 1 || lock != (name.equals("locked") ? 1 : 0))
                return "FAIL active=" + count + " lock=" + lock;
            int left = ix - (expected % 2 == 1 ? 19 : 0);
            boolean chinese = mc.getLanguageManager().getSelected().equals("zh_cn");
            int line = iy + (chinese ? 5 : 20);
            int title = 0;
            for (int y = line; y < line + 9; y++)
                for (int x = chinese ? left + 37 : w / 2 + 94; x < w - 2; x++) {
                    int pixel = rgb(image, scale, x, y);
                    if (pixel != 0xffd677 && ink(pixel, 0xffd677)) title++;
                }
            if (title < 10) return "FAIL missing mode title on " + (chinese ? "single" : "second") + " row";
            String key = switch (name) {
                case "rebound", "partial", "empty", "last", "almost", "compact", "attack" -> "F9";
                case "locked" -> "lock";
                case "longKey" -> "right control";
                default -> "ALT";
            };
            if (key.equals("ALT") || key.equals("F9")) {
                var ascii = ResourceLocation.withDefaultNamespace("textures/font/ascii.png");
                try (var file = mc.getResourceManager().open(ascii); var font = NativeImage.read(file)) {
                    if (!ManaHudCheck.read(image, scale, font, left + 37, iy + 5, key, 0xfff6d4))
                        return "FAIL incorrect keycap, expected " + key;
                }
            } else if (key.equals("right control")) {
                int letters = 0;
                for (int y = iy - 12; y < iy - 3; y++) for (int x = w / 2 + 94; x < w - 2; x++)
                    if (ink(rgb(image, scale, x, y), 0xfff6d4)) letters++;
                if (letters < 60) return "FAIL missing long binding";
            }
            return "active=" + expected + " at=" + ix + "," + iy + " title=" + title + " key=" + key;
        }
    }
}
