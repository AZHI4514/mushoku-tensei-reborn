package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ui.MagicUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ManaHud {
    private ManaHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "mana"),
                (graphics, delta) -> ClientMana.current().ifPresent(value -> draw(graphics, value)));
    }

    private static void draw(GuiGraphics graphics, int value) {
        int cap = ClientMana.cap();
        value = Math.min(value, cap);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui) return;
        var player = minecraft.player;
        if (player == null || player.isSpectator()) return;
        int right = graphics.guiWidth() / 2 + 91;
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) right += 29;
        else if (player.getMainArm() == HumanoidArm.RIGHT && minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR
                && player.getAttackStrengthScale(0) < 1) right += 24;
        int left = right + 3;
        int width = Math.min(85, graphics.guiWidth() - left - 2);
        if (width < 3) return;
        int bottom = graphics.guiHeight();
        int top = bottom - 5;
        graphics.fill(left, top, left + width, bottom, 0xff293f51);
        graphics.fill(left + 1, top + 1, left + width - 1, bottom - 1, 0xff152935);
        graphics.fill(left + 1, top + 1, left + 1 + (int) ((long) (width-2)*value/cap), bottom - 1, 0xff66b8ea);
        var font = minecraft.font;
        if (MagicUi.fortressSelected()) {
            var mode = ClientChant.modeLabel();
            int x = Math.min(left, graphics.guiWidth() - font.width(mode) - 3);
            int y = top - (width < font.width(value + "/" + cap) ? 31 : 21);
            graphics.fill(x - 2, y - 2, x + font.width(mode) + 2, y + 9, 0xa32c2118);
            graphics.drawString(font, mode, x, y, 0xffffd998, false);
        }
        String label = value + " / " + cap;
        if (width >= font.width(label) + 12) {
            int x = left + 3, y = top - 6;
            graphics.fill(x-1,y-3,x+2,y+3,0xff99d4ef);
            graphics.fill(x-3,y-1,x+4,y+1,0xff99d4ef);
            graphics.drawString(font,label,x+8,top-10,0xffffffff, false);
        } else {
            label = value + "/" + cap;
            if (font.width(label) <= width) graphics.drawString(font,label,left,top-10,0xffffffff, false);
            else {
                graphics.drawString(font,String.valueOf(value),left,top-20,0xffffffff, false);
                graphics.drawString(font,"/" + cap,left,top-10,0xffffffff, false);
            }
        }
    }
}
