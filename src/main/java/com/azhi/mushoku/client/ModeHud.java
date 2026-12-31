package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** All symbols stay in place as the gold bezel moves between them. */
final class ModeHud {
    private static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,
            "textures/gui/magic/spell_modes.png");
    private static final ResourceLocation HEALING = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,
            "textures/gui/magic/healing_modes.png");
    private static final ResourceLocation TORNADO = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,
            "textures/gui/magic/tornado_modes.png");
    private static final int ATLAS = 96;

    private ModeHud() {}

    private static Component label(SpellMode mode) {
        return Component.translatable("magic." + Mushoku.MOD_ID + "." + switch (mode) {
            case WALL -> "earth_wall";
            case FORTRESS -> "earth_dome";
            case ATTACK -> "fire_attack";
            case FIREWORKS -> "fire_fireworks";
            case SELF -> "heal_self";
            case OTHER -> "heal_other";
            case TREE -> "heal_tree";
            case RAIN -> "tornado_rain";
            case CLEAR -> "tornado_clear";
            case THUNDER -> "tornado_thunder";
            case SNOW -> "tornado_snow";
            case DEFAULT -> throw new IllegalArgumentException("No spell mode");
        });
    }

    static void draw(GuiGraphics g, ManaGauge mana, SpellMode mode, String key, boolean locked) {
        var font = Minecraft.getInstance().font;
        var title = label(mode);
        // Keep the plate fixed across each mode cycle, even with custom bindings.
        boolean healing = mode.matches(com.azhi.mushoku.magic.core.Spell.HEALING);
        boolean weather = mode.matches(com.azhi.mushoku.magic.core.Spell.TORNADO);
        int count = 1, room = font.width(title);
        for (var other = mode.alternate(); other != mode; other = other.alternate()) {
            room = Math.max(room, font.width(label(other)));
            count++;
        }
        var plate = ModeLayout.layout(g.guiWidth(), mana, room, font.width(key), count);
        int x = plate.left(), y = plate.top(), w = plate.width();
        int height = plate.stacked() ? 34 : 22;
        int row = plate.stacked() ? 58 : 36;
        boolean first = mode == SpellMode.ATTACK || mode == SpellMode.WALL;
        int u = mode == SpellMode.ATTACK || mode == SpellMode.FIREWORKS ? 0 : 36;

        RenderSystem.enableBlend();
        g.blit(ART, x, y, 0, row, w - 8, height, ATLAS, ATLAS);
        g.blit(ART, x + w - 8, y, ATLAS - 8, row, 8, height, ATLAS, ATLAS);
        if (healing || weather) {
            int size = plate.iconSize();
            var choice = weather ? SpellMode.RAIN : SpellMode.SELF;
            for (int i = 0; i < count; i++, choice = choice.alternate()) {
                g.blit(weather ? TORNADO : HEALING, plate.iconsX() + i * (size + 1), y + (22 - size) / 2, size, size,
                        i * 18, mode == choice ? 0 : 18, 18, 18, count * 18, 36);
            }
        } else {
            g.blit(ART, plate.iconsX(), y + 2, u, first ? 0 : 18, 18, 18, ATLAS, ATLAS);
            g.blit(ART, plate.iconsX() + 19, y + 2, u + 18, first ? 18 : 0, 18, 18, ATLAS, ATLAS);
        }
        RenderSystem.disableBlend();

        int kx = plate.keyX(), ky = plate.keyY(), kw = plate.keyWidth(), kh = plate.keyHeight();
        g.fill(kx, ky + 1, kx + kw, ky + kh, 0xff0b1021);
        g.fill(kx + 1, ky, kx + kw - 1, ky + kh - 1, locked ? 0xff92623e : 0xff738caa);
        g.fill(kx + 1, ky + 1, kx + kw - 1, ky + kh - 2, locked ? 0xff18203c : 0xff2a385e);
        g.fill(kx + 2, ky + 1, kx + kw - 2, ky + 2, locked ? 0xff694531 : 0xff50678e);
        if (locked) {
            RenderSystem.enableBlend();
            g.blit(ART, kx + (kw - 8) / 2, ky + (kh - 9) / 2, 72, 0, 8, 9, ATLAS, ATLAS);
            RenderSystem.disableBlend();
        } else {
            centered(g, font, Component.literal(key), kx + kw / 2, ky + (kh - 7) / 2, kw - 4, 0xfffff6d4);
        }
        centered(g, font, title, plate.labelX(), plate.labelY(), plate.stacked() ? w - 14 : room, 0xffffd677);
    }

    private static void centered(GuiGraphics g, Font font, Component text, int cx, int y, int room, int color) {
        int width = font.width(text);
        if (width <= room) {
            g.drawString(font, text, cx - width / 2, y, color, false);
            return;
        }
        // A localized mouse binding or combination can be wider than the entire plate.
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx - room / 2, y, 0);
        pose.scale((float) room / width, 1, 1);
        g.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }
}
