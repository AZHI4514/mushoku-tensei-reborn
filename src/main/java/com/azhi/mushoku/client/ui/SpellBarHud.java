package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.Cooldown;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SpellBarHud {
    // Membership can change while a spell is recovering. Never index timers by slot.
    private static final Map<String, Cooldown> cooldowns = new HashMap<>();
    private static final int GOLD = 0xffffd677;

    private SpellBarHud() {}

    static void receive(Cooldown cooldown) {
        cooldowns.put(cooldown.spell().toString(), cooldown);
    }

    static void clear() { cooldowns.clear(); }

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "spell_bar"),
                (g, delta) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.level == null
                            || mc.screen instanceof PaperScreen || MagicUi.view == null) return;
                    draw(g, MagicUi.view, g.guiHeight(), mc.level.getGameTime());
                });
    }

    static void draw(GuiGraphics g, SpellView view, int height, long now) {
        if (view.bar().isEmpty()) return;
        var layout = PanelLayout.bar(height, view.bar().size());
        int size = layout.size();
        if (size < 8) return;
        for (int i = 0; i < view.bar().size(); i++) {
            drawSlot(g, view, view.bar().get(i), layout.x(i), layout.y(i), size, now, false);
        }
    }

    static void drawSlot(GuiGraphics g, SpellView view, String id, int x, int y, int size, long now, boolean horizontal) {
        boolean current = id.equals(view.selected().orElse(null));
        g.fill(x, y, x + size, y + size, current ? 0xf52e3859 : 0xc71a2034);
        g.renderOutline(x, y, size, size, current ? GOLD : 0xbbad9e7a);
        if (current && horizontal) {
            int mid = x + size / 2;
            g.fill(mid - 4, y - 3, mid + 4, y - 2, GOLD);
            g.fill(mid - 3, y - 2, mid + 3, y - 1, GOLD);
            g.fill(mid - 2, y - 1, mid + 2, y, GOLD);
            g.fill(x + 1, y + 1, x + size - 1, y + 2, GOLD);
        } else if (current) {
            int mid = y + size / 2;
            g.fill(x - 4, mid - 3, x - 3, mid + 4, GOLD);
            g.fill(x - 3, mid - 2, x - 2, mid + 3, GOLD);
            g.fill(x - 2, mid - 1, x - 1, mid + 2, GOLD);
            g.fill(x + 1, y + 1, x + 2, y + size - 1, GOLD);
        }
        var art = PaperScreen.spellArt(id);
        if (art != null) PaperScreen.image(g, art, x + 2, y + 2, size - 4, size - 4, 96, 96);
        else view.find(id).ifPresent(e -> PaperScreen.icon(g, e.school().ordinal(), x + 2, y + 2, size - 4, 0xffe9ddc1));

        var timer = cooldowns.get(id);
        if (timer == null || now >= timer.endTick()) return;
        int width = (int) Math.ceil((size - 4) * timer.fraction(now));
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, 0x66081325);
        g.fill(x + 1, y + size - 5, x + size - 1, y + size - 1, 0xff0d1925);
        g.fill(x + 2, y + size - 4, x + 2 + width, y + size - 2, 0xff6ee8f5);
    }
}
