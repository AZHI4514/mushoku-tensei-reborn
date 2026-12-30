package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellBook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Plain tooltip lines keep the vanilla title, advanced information and other mods' additions intact. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class TextbookTooltip {
    static final int LABEL = 0xB6B6C6, MANA = 0x70BEFF, DAMAGE = 0xFF817B, TIME = 0xFFD06B, RANGE = 0x88E5A2;
    static final int DETAIL = 0xDFCAFF;
    private final Font font;
    private final List<Component> lines = new ArrayList<>();

    private TextbookTooltip(Font font) { this.font = font; }

    @SubscribeEvent public static void hover(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof SpellBook book) || event.getToolTip().isEmpty()) return;
        // Search indexing can request tooltips without a player and off the render thread.
        var mc = Minecraft.getInstance();
        if (!mc.isSameThread() || mc.player == null || event.getEntity() != mc.player) return;
        var view = MagicUi.view;
        var entry = view == null ? null : view.find(book.spellId())
                .filter(spell -> spell.school() == book.school()).orElse(null);
        if (entry == null) {
            event.getToolTip().add(1, MagicUi.text(view == null ? "sync" : "empty_book").copy().withColor(LABEL));
            return;
        }
        var tip = new TextbookTooltip(mc.font);
        tip.compose(entry, view.practice(book.school()).mastery());
        event.getToolTip().addAll(1, tip.lines);
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("tooltip." + Mushoku.MOD_ID + "." + key, args);
    }

    static Component field(String key, MutableComponent value, int color) {
        return text(key).withColor(LABEL).append(" ").append(value.withColor(color));
    }

    static MutableComponent seconds(int ticks) { return text("seconds", PaperScreen.seconds(ticks)); }

    private void compose(SpellView.Entry entry, ChantMastery practice) {
        var rank = MagicUi.label(entry.rank());
        var title = Component.literal("◆ ").append(rank).withColor(DETAIL);
        var state = MagicUi.text(entry.learned() ? "known" : "unknown").copy().withColor(entry.learned() ? RANGE : LABEL);
        var cost = field("cost", Component.literal(Integer.toString(entry.mana())), MANA);
        var pool = field("pool", ClientMana.current().map(mana -> Component.literal(mana + "/" + ClientMana.cap()))
                .orElseGet(() -> Component.literal("–")), MANA);
        var effects = BookEffects.rows(entry);
        var table = timings(entry, practice);

        columns(title, state);
        columns(cost, pool);
        for (var pair : effects) columns(pair.left(), pair.right());
        lines.add(Component.empty());
        table.appendTo(lines);
        columns(field("window", seconds(ChantPlan.WINDOW_TICKS), TIME),
                field("goal", Component.literal(Long.toString(ChantMastery.THRESHOLD)), DETAIL));
        boolean onRelease = entry.id().equals(Spell.LIGHTNING) || entry.id().equals(Spell.LANCE);
        columns(text("auto").withColor(TIME), text(onRelease ? "on_release" : "read").withColor(LABEL));
    }

    // NeoForge can wrap a line at 141 px when the cursor sits near the middle of a 320 px GUI.
    // Leave a few pixels for rounding to whole spaces. Vanilla still wraps the long English item names.
    private static final int WIDTH = 136;

    private String gap(int pixels) {
        return " ".repeat(Math.max(1, Math.round((float) pixels / Math.max(1, font.width(" ")))));
    }

    private void columns(Component left, Component right) {
        if (right.getString().isEmpty()) {
            lines.add(left);
            return;
        }
        int space = WIDTH - font.width(left) - font.width(right);
        if (space < 4) {
            lines.add(left);
            lines.add(right);
        } else {
            lines.add(Component.empty().append(left).append(gap(space)).append(right));
        }
    }

    private TimingTable timings(SpellView.Entry entry, ChantMastery practice) {
        var table = new TimingTable();
        table.add(text("mode").withColor(LABEL), text("cast").withColor(LABEL), text("cooldown").withColor(LABEL),
                text("practice").withColor(LABEL));
        var automatic = ChantPlan.forCaster(entry.rank(), practice).automatic();
        for (var mode : ChantMode.values()) {
            if (!mode.available(entry.rank())) continue;
            boolean active = mode == automatic;
            // Only the next automatic cast has a synchronized override. Other rows use the rank table.
            var timing = active ? new ChantMode.Timing(entry.chantTicks(), entry.recoveryTicks()) : mode.timing(entry.rank());
            var name = switch (mode) {
                case FULL -> text("full");
                case SHORTENED -> text("short");
                case SILENT -> text("silent");
            };
            var label = Component.literal(active ? "▶ " : "   ").append(name).withColor(active ? TIME : LABEL);
            long n = practice.count(mode);
            var count = Component.literal(n > 9999 ? "9999+" : Long.toString(n)).withColor(practice.unlocked(mode) ? DETAIL : LABEL);
            table.add(label, seconds(timing.chantTicks()).withColor(TIME), seconds(timing.recoveryTicks()).withColor(TIME), count);
        }
        return table;
    }

    /** Right-align numeric columns, including fractional and zero-second casts. */
    private final class TimingTable {
        private final List<Component[]> rows = new ArrayList<>();
        private final int[] widths = new int[4];

        void add(Component... cells) {
            rows.add(cells);
            for (int i = 0; i < cells.length; i++) widths[i] = Math.max(widths[i], font.width(cells[i]));
        }

        void appendTo(List<Component> lines) {
            int space = WIDTH - widths[0] - widths[1] - widths[2] - widths[3];
            for (var row : rows) {
                var line = Component.empty().append(row[0]);
                int end = widths[0];
                for (int i = 1; i < row.length; i++) {
                    end += widths[i];
                    int target = end + space * i / 3;
                    line.append(gap(target - font.width(line) - font.width(row[i]))).append(row[i]);
                }
                lines.add(line);
            }
        }
    }
}
