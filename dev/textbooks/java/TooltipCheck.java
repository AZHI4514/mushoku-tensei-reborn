package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.SpellBook;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/** Pass slot coordinates to the actual screens. Gather captures the text, Color the final wrapped bounds. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class TooltipCheck extends CreativeModeInventoryScreen {
    // Check the visible values independently of the production stat selector. Use display units.
    private static final Map<String, String> EFFECTS = Map.ofEntries(
            Map.entry(Spell.ICE_SMASH, "6 24 1 20 2"),
            Map.entry(Spell.ICE_BLADE, "6 12"),
            Map.entry(Spell.WATER_ARROW, "6 32 0.2 32"),
            Map.entry(Spell.WATER_SHIELD, "2 7 4 12"),
            Map.entry(Spell.WATER, "6 24 18 2"),
            Map.entry(Spell.WATERFALL, "32 24 7"),
            Map.entry(Spell.FLOOD, "20 17 5 5"),
            Map.entry(Spell.DEEP_MIST, "16 24 9 2 2.1 2.75 1"),
            Map.entry(Spell.SONIC_BLAST, "15 32 15 40 3 7"),
            Map.entry(Spell.ICE_FORTRESS, "7 4 1 24 24"),
            Map.entry(Spell.WATER_SPLASH, "32 6 24 2"),
            Map.entry(Spell.ICICLE_FIELD, "1 1 32 6 5 24"),
            Map.entry(Spell.ABSOLUTE_ZERO, "16 6"),
            Map.entry(Spell.WATER_CANNON, "14 32 1 40 4 2"),
            Map.entry(Spell.ICICLE_BREAK, "14 32 7 40 3"),
            Map.entry(Spell.ICE_LANCE, "14 32 4 0.4"),
            Map.entry(Spell.ICE_PILLAR, "2 2 4 32 0.2 24"),
            Map.entry(Spell.ICICLE_EDGE, "11 32 5 32"),
            Map.entry(Spell.BLIZZARD, "20 12 0.8 1 128 15"),
            Map.entry(Spell.SQUALL, "64 48 36 50"),
            Map.entry(Spell.STORM, "38 1 128 6 256 28 28.1 4 48 50"),
            // Independent of the production profile. The strike is at 4 s and clearing ends at 7 s.
            Map.entry(Spell.LIGHTNING, "60 1 128 12 96 4 4.1 1.2 7 50 24"),
            Map.entry(Spell.BURNING_PLACE, "2 3 6 3 9 3 0.2"),
            Map.entry(Spell.FIREBALL, "5 24 0.5 20 3 0 2.4 144"),
            Map.entry(Spell.HEAT_HAND, "4 5 2 12"),
            Map.entry(Spell.SONIC_BOOM, "11 32 4 40 4"),
            Map.entry(Spell.WIND_BLAST, "8 8"),
            Map.entry(Spell.FLAME_SLICE, "5 24 4 25"),
            Map.entry(Spell.FLAMETHROWER, "11 16 60 1.2 10"),
            Map.entry(Spell.EX_FLAME, "11 48 2 30 6 6 2"),
            Map.entry(Spell.EXODUS, "20 80 5 25 10 0.6 5"),
            Map.entry(Spell.ROCK_BULLET, "6 24 0.125 60"),
            Map.entry(Spell.LANCE, "3 3 4 36 1 15"),
            Map.entry(Spell.STONE_CANNON, "14 48 0.5 80"),
            Map.entry(Spell.PILLAR, "11 48 4 10 1.1 1"),
            Map.entry(Spell.FORTRESS, "11 5 5 7 4 4"),
            Map.entry(Spell.TORNADO, "48 48"),
            Map.entry(Spell.SANDSTORM, "2 23 46 3 2 48 24 12 3 2 48"),
            Map.entry(Spell.HEDGEHOG, "20 48 0.5 30 5 0.3 0.55 1.8"),
            Map.entry(Spell.HEALING, "6 5 5"), Map.entry(Spell.EX_HEALING, "5 5"),
            Map.entry(Spell.PHYSICAL_SHIELD, "24 4 8 1 4"),
            Map.entry(Spell.CONFINEMENT, "24 4 8 1 4"));
    private static final List<String> log = new ArrayList<>(), errors = new ArrayList<>();
    private static String pending;
    private static SpellBook expected;
    private static int samples;
    private static int expectedRows;
    private int index;

    TooltipCheck(Minecraft mc) {
        super(mc.player, mc.level.enabledFeatures(), false);
    }

    String pointAt(int slot, SpellBook book) {
        index = slot;
        expected = book;
        pending = minecraft.getLanguageManager().getSelected() + "-" + slot;
        return pending;
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        var slot = getMenu().slots.get(index);
        super.render(g, getGuiLeft() + slot.x + 8, getGuiTop() + slot.y + 8, partial);
    }

    static String backpack(Minecraft mc) {
        expected = (SpellBook) mc.player.getMainHandItem().getItem();
        var saved = MagicUi.view;
        try {
            MagicUi.view = null;
            require(Screen.getTooltipFromItem(mc, expected.getDefaultInstance()).contains(MagicUi.text("sync").copy()
                    .withColor(TextbookTooltip.LABEL)), "unsynced");
            MagicUi.view = new com.azhi.mushoku.magic.core.SpellView(List.of(), saved.schools(), java.util.Optional.empty(), List.of());
            require(Screen.getTooltipFromItem(mc, expected.getDefaultInstance()).get(1).getString()
                    .equals(MagicUi.text("empty_book").getString()), "unavailable");
            require(Screen.getTooltipFromItem(mc, new ItemStack(Items.BOOK)).size() == 1, "vanilla book changed");
        } finally {
            MagicUi.view = saved;
        }
        mc.options.advancedItemTooltips = true;
        mc.setScreen(new InventoryScreen(mc.player) {
            @Override public void render(GuiGraphics g, int x, int y, float partial) {
                var slot = getMenu().slots.get(36 + minecraft.player.getInventory().selected);
                super.render(g, getGuiLeft() + slot.x + 8, getGuiTop() + slot.y + 8, partial);
            }
        });
        return pending = "survival";
    }

    private static void require(boolean ok, String message) {
        if (!ok) errors.add(pending + " " + message);
    }

    @SubscribeEvent public static void text(RenderTooltipEvent.GatherComponents e) {
        if (pending == null || !e.getItemStack().is(expected)) return;
        var mc = Minecraft.getInstance();
        var entry = MagicUi.view.find(expected.spellId()).orElseThrow();
        var rows = new ArrayList<String>();
        Set<Integer> colors = new HashSet<>();
        log.add(pending + " " + entry.id() + " " + e.getScreenWidth());
        for (var element : e.getTooltipElements()) {
            var line = element.left().orElseThrow();
            String value = line.getString();
            line.visit((style, span) -> {
                if (style.getColor() != null && !span.isBlank()) colors.add(style.getColor().getValue());
                return java.util.Optional.empty();
            }, net.minecraft.network.chat.Style.EMPTY);
            int w = mc.font.width(line);
            log.add(w + "\t" + value);
            if (!rows.isEmpty() && !value.contains(Mushoku.MOD_ID + ":"))
                require(w <= 140, "too wide " + w + " " + value);
            require(!value.contains("tooltip." + Mushoku.MOD_ID) && !value.contains("%s"), "bad translation " + value);
            rows.add(value.strip().replaceAll(" +", " "));
        }
        require(rows.size() >= 11 && rows.getFirst().equals(expected.getDescription().getString()), "incomplete " + rows);
        expectedRows = rows.size();
        if (rows.size() < 11) return;
        require(rows.get(1).contains(MagicUi.text(entry.learned() ? "known" : "unknown").getString()), "learned");
        require(rows.get(2).startsWith(TextbookTooltip.text("cost").getString() + " " + entry.mana() + " "), "cost");
        require(colors.containsAll(Set.of(0xB6B6C6, 0x70BEFF, 0xFFD06B, 0x88E5A2)), "missing stat colors");
        if (!Set.of(Spell.LANCE, Spell.FORTRESS, Spell.DEEP_MIST, Spell.CONFINEMENT,
                Spell.HEAT_HAND, Spell.HEALING, Spell.EX_HEALING, Spell.ICE_FORTRESS,
                Spell.PHYSICAL_SHIELD, Spell.FLOOD, Spell.ABSOLUTE_ZERO, Spell.ICE_PILLAR,
                Spell.SQUALL, Spell.TORNADO, Spell.WATER_SHIELD, Spell.WATER_SPLASH,
                Spell.WATERFALL, Spell.WIND_BLAST).contains(entry.id()))
            require(colors.contains(0xFF817B), "missing damage color");
        if (entry.id().equals(Spell.SQUALL))
            require(!colors.contains(0xFF817B), "Squall cannot advertise damage");
        if (entry.id().equals(Spell.WATER_SHIELD))
            require(!colors.contains(0xFF817B), "Water Shield must not advertise damage");
        int header = rows.indexOf("") + 1;
        require(header >= 6 && header + 4 < rows.size(), "missing effects or timings");
        if (header < 6 || header + 4 >= rows.size()) return;
        String stats = String.join(" ", rows.subList(3, header - 1));
        boolean zh = pending.startsWith("zh_cn-");
        var values = java.util.regex.Pattern.compile("[0-9]+(?:\\.[0-9]+)?")
                .matcher(stats).results()
                .map(java.util.regex.MatchResult::group).toList();
        require(String.join(" ", values).equals(EFFECTS.get(entry.id())), "wrong effect values " + values);
        // Numeric order alone cannot detect swapped labels, especially when radius and height both equal 4.
        if (entry.id().equals(Spell.ICE_LANCE)) {
            require(stats.contains(zh ? "直击伤害 14" : "Direct dmg 14")
                    && stats.contains(zh ? "射程 32格" : "Range 32m")
                    && stats.contains(zh ? "最大高度 4格" : "Max height 4m")
                    && stats.contains(zh ? "结霜 0.4秒" : "Frost 0.4s"), "wrong Ice Lance labels " + stats);
        }
        if (entry.id().equals(Spell.WIND_BLAST)) {
            require(stats.contains(zh ? "平冲约 8格" : "Dash ≈ 8m")
                    && stats.contains(zh ? "直上约 8格" : "Rise ≈ 8m")
                    && stats.contains(zh ? "跌落起点 最近一次发动处" : "Fall from Last launch")
                    && !colors.contains(0xFF817B), "wrong Wind Blast movement stats " + stats);
        }
        if (entry.id().equals(Spell.SONIC_BOOM)) {
            require(stats.contains(zh ? "贯穿伤害 11" : "Pierce 11")
                    && stats.contains(zh ? "波宽 4格" : "Width 4m")
                    && stats.contains(zh ? "击退约 4格" : "Knockback ≈ 4m"),
                    "wrong Sonic Boom damage, width or knockback " + stats);
        }
        if (entry.id().equals(Spell.SONIC_BLAST)) {
            require(stats.contains(zh ? "范围伤害 15" : "Area dmg 15")
                    && stats.contains(zh ? "最宽 15格" : "Max width 15m")
                    && stats.contains(zh ? "破墙层数 3" : "Wall layers 3")
                    && stats.contains(zh ? "平射掀高约 7格" : "Lift ≈ 7m"),
                    "wrong Sonic Blast damage, width, breach or lift " + stats);
        }
        if (entry.id().equals(Spell.ABSOLUTE_ZERO)) {
            require(stats.contains(zh ? "半径 16格" : "Radius 16m")
                    && stats.contains(zh ? "冻结时长 6秒" : "Freeze duration 6s")
                    && stats.contains(zh ? "直击伤害 —" : "Direct dmg —") && !colors.contains(0xFF817B),
                    "wrong Absolute Zero freeze or damage " + stats);
        }
        if (entry.id().equals(Spell.ICE_FORTRESS)) {
            require(stats.contains(zh ? "墙宽 7格" : "Width 7m")
                    && stats.contains(zh ? "墙高 4格" : "Height 4m")
                    && stats.contains(zh ? "墙厚 1格" : "Thickness 1m")
                    && stats.contains(zh ? "24格" : "24m") && stats.contains(zh ? "24秒" : "24s")
                    && !colors.contains(0xFF817B), "wrong ice wall dimensions, range or duration " + stats);
        }
        if (entry.id().equals(Spell.ICE_PILLAR)) {
            require(stats.contains(zh ? "冰柱尺寸 2×2×4" : "Size 2×2×4")
                    && stats.contains(zh ? "射程 32格" : "Range 32m")
                    && !colors.contains(0xFF817B), "wrong cover size, range or damage color " + stats);
        }
        if (entry.id().equals(Spell.WATER_SPLASH)) {
            require(stats.contains(zh ? "射程 32格" : "Range 32m") && stats.contains(zh ? "半径 6格" : "Radius 6m")
                    && stats.contains(zh ? "水膜 24秒" : "Water film 24s")
                    && stats.contains(zh ? "冰术定身 2秒" : "Ice bind 2s") && !colors.contains(0xFF817B),
                    "wrong Water Splash range, radius or film " + stats);
        }
        if (entry.id().equals(Spell.WATERFALL)) {
            require(stats.contains(zh ? "出水 24秒" : "Flow 24s")
                    && stats.contains(zh ? "每层 7格" : "Per level 7m")
                    && stats.contains(zh ? "无直接伤害" : "No direct dmg")
                    && !colors.contains(0xFF817B), "wrong Waterfall stats " + stats);
        }
        if (entry.id().equals(Spell.ICICLE_FIELD)) {
            require(stats.contains(zh ? "冰冻伤害 1" : "Freeze damage 1")
                    && stats.contains(zh ? "间隔 1秒" : "Interval 1s"),
                    "wrong freeze damage or interval " + stats);
        }
        if (entry.id().equals(Spell.WATER_SHIELD)) {
            require(stats.contains(zh ? "前方距离 2格" : "Ahead 2m") && stats.contains(zh ? "墙宽 7格" : "Wall 7m")
                    && stats.contains(zh ? "盾高 4格" : "Height 4m") && stats.contains(zh ? "持续 12秒" : "Lasts 12s"),
                    "wrong shield dimensions or duration " + stats);
        }
        if (entry.id().equals(Spell.HEAT_HAND)) {
            require(stats.contains(zh ? "瞄准距离 4格" : "Reach 4m")
                    && stats.contains(zh ? "冰雪半径 5格" : "Thaw radius 5m")
                    && stats.contains(zh ? "取暖半径 2格" : "Heat radius 2m")
                    && stats.contains(zh ? "防冻时长 12秒" : "Warmth 12s")
                    && !colors.contains(0xFF817B), "wrong warmth or melt range " + stats);
        }
        if (entry.id().equals(Spell.TORNADO)) {
            require(stats.contains(zh ? "射程 48格" : "Range 48m")
                    && stats.contains(zh ? "持续 48秒" : "Lasts 48s")
                    && stats.contains(zh ? "天候范围 整个主世界" : "Weather Overworld")
                    && !colors.contains(0xFF817B), "wrong Tornado weather scope or units " + stats);
        }
        if (entry.id().equals(Spell.HEALING) || entry.id().equals(Spell.EX_HEALING)) {
            String amount = entry.id().equals(Spell.HEALING) ? "6" : zh ? "回满" : "Full";
            require(stats.contains((zh ? "回复生命 " : "Heal ") + amount) && !colors.contains(0xFF817B)
                    && stats.contains(zh ? "射程 5格" : "Range 5m")
                    && stats.contains(zh ? "接树时限 5 分钟" : "Rejoin tree 5 min"), "wrong Healing units " + stats);
        }
        if (Set.of(Spell.PHYSICAL_SHIELD, Spell.CONFINEMENT).contains(entry.id())) {
            require(stats.contains(zh ? "布阵净空 1格" : "Clearance 1m")
                    && stats.contains(zh ? "封锁高度 4格" : "Seal height 4m"), "wrong seal dimensions " + stats);
        }
        require(rows.get(1).contains(MagicUi.label(entry.rank()).getString()), "rank");
        if (Set.of(Spell.FORTRESS, Spell.LANCE, Spell.PHYSICAL_SHIELD, Spell.CONFINEMENT).contains(entry.id()))
            require(rows.stream().anyMatch(row -> row.contains(TextbookTooltip.text("permanent").getString())), "permanent");
        boolean release = entry.id().equals(Spell.LIGHTNING) || entry.id().equals(Spell.LANCE);
        require(rows.stream().anyMatch(row -> row.contains(TextbookTooltip.text("on_release").getString())) == release,
                "cooldown trigger");
        for (var mode : ChantMode.values()) {
            var row = rows.get(header + mode.ordinal() + 1);
            var timing = mode.timing(entry.rank());
            require(row.contains(" " + TextbookTooltip.seconds(timing.chantTicks()).getString() + " "
                    + TextbookTooltip.seconds(timing.recoveryTicks()).getString() + " "), "timing " + row);
            require(row.startsWith("▶") == (mode == MagicUi.plan(entry).automatic()), "automatic " + row);
        }
        if (pending.equals("survival")) {
            require(rows.get(2).contains("100/100") && rows.get(header + 3).endsWith(" 365"), "live data");
            require(rows.stream().anyMatch(row -> row.contains(":spell_book_water_lightning")), "lost advanced info");
        }
    }

    @SubscribeEvent public static void bounds(RenderTooltipEvent.Color e) {
        if (pending == null || !e.getItemStack().is(expected)) return;
        int width = e.getComponents().stream().mapToInt(c -> c.getWidth(e.getFont())).max().orElseThrow();
        int height = e.getComponents().stream().mapToInt(c -> c.getHeight()).sum();
        log.add("draw " + e.getX() + " " + e.getY() + " " + width + " " + height);
        // One extra line for a long English title and one for an advanced ID. The stats must not wrap.
        int extra = pending.equals("survival") ? 2 : pending.startsWith("en_us") ? 1 : 0;
        require(e.getComponents().size() <= expectedRows + extra, "wrapped stat rows " + expectedRows
                + " -> " + e.getComponents().size());
        // DefaultTooltipPositioner leaves three pixels below the text, including when clamped.
        require(e.getX() >= 4 && e.getY() >= 4 && e.getX() + width <= e.getGraphics().guiWidth()
                && e.getY() + height + 3 <= e.getGraphics().guiHeight(), "clipped");
        samples++;
        pending = null;
    }

    static void verify(Path report) throws IOException {
        Files.write(report.resolveSibling("hover.txt"), log);
        int expectedSamples = 2 * EFFECTS.size() + 1;
        require(samples == expectedSamples, "drawn " + samples + " of " + expectedSamples);
        if (!errors.isEmpty()) {
            Files.write(report.resolveSibling("errors.txt"), errors);
            throw new AssertionError(errors.size() + " issues, first " + errors.getFirst());
        }
    }
}
