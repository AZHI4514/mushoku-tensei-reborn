package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.magic.core.Mana;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ManaHud {
    private static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,
            "textures/gui/magic/mana.png");
    private static final int ATLAS = 96;
    private static final int IVORY = 0xfffff6d4, GOLD = 0xffffd677, ICE = 0xffb7dcfb;

    private ManaHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "mana"),
                (graphics, delta) -> ClientMana.current().ifPresent(value -> draw(graphics, value)));
    }

    private static void draw(GuiGraphics g, int value) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (mc.options.hideGui || player == null || player.isSpectator()) return;
        int reserved = 0;
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) reserved = 29;
        else if (player.getMainArm() == HumanoidArm.RIGHT && mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR
                && player.getAttackStrengthScale(0) < 1) reserved = 24;

        int cap = ClientMana.cap();
        value = Mana.clamp(value, cap);
        String limit = Integer.toString(cap);
        // Reserve the width of the cap on both sides so spending mana never switches plates.
        int lineWidth = mc.font.width("/") + mc.font.width(limit);
        var gauge = ManaGauge.layout(g.guiWidth(), g.guiHeight(), reserved, mc.font.width(limit) + lineWidth, lineWidth);
        drawBar(g, gauge, gauge.filled(value, cap));
        numbers(g, gauge, mc.font, Integer.toString(value), limit);

        if (MagicUi.fortressSelected()) {
            var mode = ClientChant.modeLabel();
            int x = Math.min(gauge.left() + 2, g.guiWidth() - mc.font.width(mode) - 4);
            int y = gauge.top() - 11;
            g.fill(x - 2, y - 2, x + mc.font.width(mode) + 2, y + 9, 0xe611182a);
            g.drawString(mc.font, mode, x, y, GOLD, false);
        }
    }

    private static void drawBar(GuiGraphics g, ManaGauge gauge, int filled) {
        var frame = gauge.frame();
        int body = gauge.width() - ManaGauge.TAIL;
        int x = gauge.trackLeft(), y = gauge.bottom() - 8;
        RenderSystem.enableBlend();
        // Keep both the crest and the pointed ferrule at 1:1 scale.
        g.blit(ART, gauge.left(), gauge.top(), 0, frame.v, body, frame.height, ATLAS, ATLAS);
        g.blit(ART, gauge.left() + body, gauge.top(), ManaGauge.WIDTH - ManaGauge.TAIL, frame.v,
                ManaGauge.TAIL, frame.height, ATLAS, ATLAS);
        if (filled > 0) {
            g.blit(ART, x, y, 0, 80, filled, 5, ATLAS, ATLAS);
            if (filled < gauge.length()) g.blit(ART, x + filled - 1, y, 72, 80, 1, 5, ATLAS, ATLAS);
        }
        for (int i = 1; i <= 3; i++) {
            int mark = x + gauge.length() * i / 4;
            g.blit(ART, mark - 1, y + 5, i == 2 ? 78 : 74, 80, 3, 2, ATLAS, ATLAS);
        }
        RenderSystem.disableBlend();
    }

    private static void numbers(GuiGraphics g, ManaGauge gauge, Font font, String current, String limit) {
        int y = gauge.top() + 3;
        int left = gauge.left() + gauge.frame().textLeft;
        int space = gauge.frame().textRoom(gauge.width());
        if (gauge.frame() == ManaGauge.Frame.STACKED) {
            g.drawString(font, current, left + (space - font.width(current)) / 2, y, IVORY, false);
            String lower = "/" + limit;
            g.drawString(font, lower, left + (space - font.width(lower)) / 2, y + 10, ICE, false);
            return;
        }
        int width = font.width(current) + font.width("/") + font.width(limit);
        int gap = Math.clamp((space - width) / 2, 0, 3);
        int x = left + (space - width) / 2 - gap;
        g.drawString(font, current, x, y, IVORY, false);
        x += font.width(current) + gap;
        g.drawString(font, "/", x, y, GOLD, false);
        g.drawString(font, limit, x + font.width("/") + gap, y, ICE, false);
    }
}
