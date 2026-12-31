package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.ResourceLocation;

abstract class PaperScreen extends Screen {
    static final int INK = 0xff283c35, MUTED = 0xff526657, RULE = 0xffad9e7a, GREEN = 0xff375b50;
    private static final ResourceLocation WATER_ARROW_ART = art("water_water_arrow");
    private static final ResourceLocation WATER_SHIELD_ART = art("water_water_shield");
    private static final ResourceLocation ICE_SMASH_ART = art("water_ice_smash");
    private static final ResourceLocation ICE_BLADE_ART = art("water_ice_blade");
    private static final ResourceLocation FIELD_ART = art("water_icicle_field");
    private static final ResourceLocation ABSOLUTE_ZERO_ART = art("water_absolute_zero");
    private static final ResourceLocation ICE_FORTRESS_ART = art("water_ice_fortress");
    private static final ResourceLocation WATER_CANNON_ART = art("water_water_cannon");
    private static final ResourceLocation SPLASH_ART = art("water_splash");
    private static final ResourceLocation ICICLE_ART = art("water_icicle_break");
    private static final ResourceLocation ICE_LANCE_ART = art("water_ice_lance");
    private static final ResourceLocation EDGE_ART = art("water_icicle_edge");
    private static final ResourceLocation ICE_PILLAR_ART = art("water_ice_pillar");
    private static final ResourceLocation SQUALL_ART = art("water_squall");
    private static final ResourceLocation BLIZZARD_ART = art("blizzard_storm");
    static final ResourceLocation PAPER = art("paper"), CUBE = art("water_cube"), CUMULONIMBUS = art("cumulonimbus"),
            LIGHTNING_ART = art("lightning"), LANCE_ART = art("earth_lance"), FORTRESS_ART = art("earth_fortress"),
            FIREBALL_ART = art("fire_fireball"),
            BURNING_ART = art("fire_burning_place"), FLAME_ART = art("fire_ex_flame"),
            BOOKMARK = art("bookmark"), ICONS = art("schools");
    private static final ResourceLocation HEAT_ART = art("fire_heat_hand");
    private static final ResourceLocation EX_HEALING_ART = art("healing_ex_healing");
    private static final ResourceLocation HEALING_ART = art("healing_healing");
    private static final ResourceLocation BOOM_ART = art("wind_sonic_boom");
    private static final ResourceLocation WIND_BLAST_ART = art("wind_wind_blast");
    private static final ResourceLocation SLICE_ART = art("fire_flame_slice");
    private static final ResourceLocation SPRAY_ART = art("fire_flamethrower");
    private static final ResourceLocation CANNON_ART = art("earth_stone_cannon");
    private static final ResourceLocation PILLAR_ART = art("earth_pillar");
    private static final ResourceLocation BLAST_ART = art("wind_sonic_blast");
    private static final ResourceLocation ROCK_BULLET_ART = art("earth_rock_bullet");
    private static final ResourceLocation TORNADO_ART = art("wind_tornado");
    private static final ResourceLocation SANDSTORM_ART = art("earth_sandstorm");
    private static final ResourceLocation HEDGEHOG_ART = art("earth_hedgehog");
    private static final ResourceLocation PHYSICAL_SHIELD_ART = art("barrier_physical_shield");
    private static final ResourceLocation CONFINEMENT_ART = art("barrier_confinement_barrier");
    private static final ResourceLocation EXODUS_ART = art("fire_exodus_flame");
    private static final ResourceLocation WATERFALL_ART = art("water_waterfall");
    private static final ResourceLocation FLOOD_ART = art("flood_flush");
    private static final ResourceLocation MIST_ART = art("deep_mist");
    int left, top, w, h;
    float pageScale = 1;
    private record PaperTooltip(List<FormattedCharSequence> lines, ClientTooltipPositioner positioner) {}
    private PaperTooltip tooltip;

    PaperScreen(Component title) { super(title); }
    private static ResourceLocation art(String name) {
        return ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "textures/gui/magic/" + name + ".png");
    }
    private int logicalWidth() { return Math.round(width / pageScale); }
    private int logicalHeight() { return Math.round(height / pageScale); }

    void layout(int preferredWidth) {
        int width = logicalWidth(), height = logicalHeight();
        w = Math.min(preferredWidth, width - 12);
        h = Math.min(232, height - 14);
        left = (width - w) / 2;
        top = (height - h) / 2;
    }
    @Override public boolean isPauseScreen() { return false; }

    void refresh() {
        var focus = getFocused() instanceof AbstractWidget widget ? widget.getMessage() : null;
        rebuildWidgets();
        if (focus != null) children().stream().filter(e -> e instanceof AbstractWidget b && b.active && b.getMessage().equals(focus))
                .findFirst().ifPresent(this::setFocused);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fill(left + 2, top + 4, left + w + 3, top + h + 3, 0x880b1514);
        g.fill(left, top, left+w, top+h, INK);
        g.renderOutline(left+1, top+1, w-2, h-2, GREEN);
        drawPaper(g);
        g.renderOutline(left+6, top+6, w-12, h-12, RULE);
        paint(g);
    }
    void drawPaper(GuiGraphics g) {
        image(g, PAPER, left+5, top+5, w-10, h-10, 64, 32);
    }
    abstract void paint(GuiGraphics g);

    @Override public void setTooltipForNextRenderPass(List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, boolean replace) {
        if (replace || tooltip == null) tooltip = new PaperTooltip(lines, positioner);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // Draw the world/menu backdrop at native size before scaling the paper and its controls.
        super.renderBackground(g, mouseX, mouseY, partial);
        if (pageScale == 1) {
            renderPage(g, mouseX, mouseY, partial);
            return;
        }
        g.pose().pushPose();
        try {
            g.pose().scale(pageScale, pageScale, 1);
            renderPage(g, (int) Math.floor(mouseX / pageScale), (int) Math.floor(mouseY / pageScale), partial);
        } finally {
            g.pose().popPose();
        }
    }

    private void renderPage(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (tooltip == null) return;
        var tip = tooltip;
        tooltip = null;
        if (tip.lines().isEmpty()) return;
        int textWidth = tip.lines().stream().mapToInt(font::width).max().orElse(0);
        int textHeight = font.lineHeight * tip.lines().size();
        var pos = tip.positioner().positionTooltip(logicalWidth(), logicalHeight(), mouseX, mouseY, textWidth, textHeight);
        TooltipRenderUtil.renderTooltipBackground(g, pos.x(), pos.y(), textWidth, textHeight, 400);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        int y = pos.y();
        for (var line : tip.lines()) {
            g.drawString(font, line, pos.x(), y, 0xffffffff, false);
            y += font.lineHeight;
        }
        g.pose().popPose();
    }

    /** Center short labels and scroll long ones inside their original widget bounds. */
    static void drawLabel(GuiGraphics g, Font font, Component text, int left, int top, int right, int bottom, int color) {
        int span = right - left;
        if (span <= 0) return;
        int overflow = font.width(text) - span;
        int y = (top + bottom - font.lineHeight) / 2 + 1;
        if (overflow <= 0) {
            g.drawString(font, text, left - overflow / 2, y, color, false);
            return;
        }
        double period = Math.max(overflow * 0.5, 3.0);
        double phase = Util.getMillis() / 1000.0 * 2.0 * Math.PI / period;
        int shift = (int) (overflow * (0.5 + 0.5 * Math.sin(Math.PI / 2 * Math.cos(phase))));
        // Minecraft 1.21.1 takes screen coordinates here, ignoring the current pose scale.
        float scale = g.pose().last().pose().m00();
        g.enableScissor(Math.round(left * scale), Math.round(top * scale),
                Math.round(right * scale), Math.round(bottom * scale));
        g.drawString(font, text, left - shift, y, color, false);
        g.disableScissor();
    }


    static void image(GuiGraphics g, ResourceLocation res, int x, int y, int w, int h, int tw, int th) {
        RenderSystem.enableBlend();
        g.blit(res, x, y, w, h, 0, 0, tw, th, tw, th);
        RenderSystem.disableBlend();
    }
    static ResourceLocation spellArt(String id) {
        return switch (id) {
            case Spell.WATER_SHIELD -> WATER_SHIELD_ART;
            case Spell.ICE_SMASH -> ICE_SMASH_ART;
            case Spell.ICE_BLADE -> ICE_BLADE_ART;
            case Spell.WATER_ARROW -> WATER_ARROW_ART;
            case Spell.WATER -> CUBE;
            case Spell.HEALING -> HEALING_ART;
            case Spell.EX_HEALING -> EX_HEALING_ART;
            case Spell.SONIC_BLAST -> BLAST_ART;
            case Spell.ROCK_BULLET -> ROCK_BULLET_ART;
            case Spell.TORNADO -> TORNADO_ART;
            case Spell.SANDSTORM -> SANDSTORM_ART;
            case Spell.HEDGEHOG -> HEDGEHOG_ART;
            case Spell.PHYSICAL_SHIELD -> PHYSICAL_SHIELD_ART;
            case Spell.CONFINEMENT -> CONFINEMENT_ART;
            case Spell.EXODUS -> EXODUS_ART;
            case Spell.ICICLE_FIELD -> FIELD_ART;
            case Spell.ABSOLUTE_ZERO -> ABSOLUTE_ZERO_ART;
            case Spell.ICE_FORTRESS -> ICE_FORTRESS_ART;
            case Spell.WATER_CANNON -> WATER_CANNON_ART;
            case Spell.WATER_SPLASH -> SPLASH_ART;
            case Spell.ICICLE_BREAK -> ICICLE_ART;
            case Spell.ICE_LANCE -> ICE_LANCE_ART;
            case Spell.ICICLE_EDGE -> EDGE_ART;
            case Spell.ICE_PILLAR -> ICE_PILLAR_ART;
            case Spell.BLIZZARD -> BLIZZARD_ART;
            case Spell.SQUALL -> SQUALL_ART;
            case Spell.STORM -> CUMULONIMBUS;
            case Spell.LIGHTNING -> LIGHTNING_ART;
            case Spell.DEEP_MIST -> MIST_ART;
            case Spell.WATERFALL -> WATERFALL_ART;
            case Spell.FLOOD -> FLOOD_ART;
            case Spell.STONE_CANNON -> CANNON_ART;
            case Spell.PILLAR -> PILLAR_ART;
            case Spell.LANCE -> LANCE_ART;
            case Spell.HEAT_HAND -> HEAT_ART;
            case Spell.SONIC_BOOM -> BOOM_ART;
            case Spell.WIND_BLAST -> WIND_BLAST_ART;
            case Spell.FLAME_SLICE -> SLICE_ART;
            case Spell.FLAMETHROWER -> SPRAY_ART;
            case Spell.FIREBALL -> FIREBALL_ART;
            case Spell.BURNING_PLACE -> BURNING_ART;
            case Spell.EX_FLAME -> FLAME_ART;
            case Spell.FORTRESS -> FORTRESS_ART;
            default -> null;
        };
    }
    static void icon(GuiGraphics g, int index, int x, int y, int size, int color) {
        RenderSystem.enableBlend();
        g.setColor((color>>16 & 255)/255f, (color>>8 & 255)/255f, (color & 255)/255f, 1);
        g.blit(ICONS,x,y,size,size,index*16,0,16,16,144,16);
        g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
    }
    void line(GuiGraphics g, Component text, int x, int y) { g.drawString(font,text,x,y,INK,false); }
    void wrap(GuiGraphics g, Component text, int x, int y, int width) { g.drawWordWrap(font,text,x,y,width,INK); }

    void description(GuiGraphics g, SpellView.Entry entry, int x, int y, int width, int bottom) {
        // SpellView carries the next automatic cast. Both reference pages show full timings.
        var full = ChantMode.FULL.timing(entry.rank());
        var intro = MagicUi.introduction(entry);
        wrap(g, intro, x, y, width);
        y += font.split(intro, width).size() * font.lineHeight;
        int gap = Math.clamp((bottom - y) / 3 - font.lineHeight, 1, 7);
        int step = font.lineHeight + gap;
        line(g, MagicUi.text("mana", entry.mana()), x, y + gap);
        line(g, MagicUi.text("duration", seconds(full.chantTicks())), x, y + gap + step);
        line(g, MagicUi.text("recovery", seconds(full.recoveryTicks())), x, y + gap + 2 * step);
    }

    static String seconds(int ticks) {
        return java.math.BigDecimal.valueOf(ticks).divide(java.math.BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString();
    }

    PaperButton button(int x, int y, int width, int height, Component label, boolean selected, Runnable action) {
        return addRenderableWidget(new PaperButton(x,y,width,height,label,selected,action));
    }

    static final class PaperButton extends Button {
        final boolean selected;
        int glyph = -1;
        Component caption, shortLabel;
        /** Opt-in palette used by the K panel's academy-style controls. */
        boolean academyStyle;
        PaperButton(int x,int y,int width,int height,Component label,boolean selected,Runnable action) {
            super(x,y,width,height,label,b -> action.run(),DEFAULT_NARRATION);
            this.selected = selected;
        }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            int x=getX(), y=getY(), w=getWidth(), h=getHeight();
            int fg = academyStyle ? (selected ? 0xfffff0c8 : INK) : (selected ? 0xfff4ecd4 : INK);
            var font = Minecraft.getInstance().font;
            int fill = academyStyle
                    ? selected ? 0xff27304e : isHovered() && active ? 0xffc9c3a8 : 0xffe3d9bc
                    : selected ? GREEN : isHovered() && active ? 0xffddd7b8 : 0xffecdfbf;
            int edge = academyStyle ? (selected ? 0xffe0b96b : 0xff89734d) : (selected ? INK : RULE);
            g.fill(x,y,x+w,y+h,fill);
            g.renderOutline(x,y,w,h,edge);
            if (isFocused()) g.renderOutline(x+2,y+2,w-4,h-4,
                    academyStyle ? (selected ? 0xffffe6a4 : 0xff6c8b9b) : (selected ? 0xffffdf94 : 0xff476f93));
            int inset = 3;
            if (glyph >= 0) {
                icon(g,glyph,x+4,y+(caption == null ? (h-12)/2 : 4),12,fg);
                inset=18;
            }
            if (caption == null) drawLabel(g,font,shortLabel == null ? getMessage() : shortLabel,x+inset,y,x+w-3,y+h,fg);
            else {
                drawLabel(g,font,getMessage(),x+inset,y+1,x+w-3,y+18,fg);
                drawLabel(g,font,caption,x+3,y+15,x+w-3,y+h-1,fg);
            }
        }
    }
}
