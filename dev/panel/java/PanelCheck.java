package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.PanelChants;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Drive real widgets at the main menu. No server, world, player or desktop input. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class PanelCheck {
    private static final List<String> failures = new ArrayList<>();
    private static boolean finished;
    private static int frames;
    private static List<PaperScreen> pages;
    private static int page, shown;
    private static String pageResult;

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (finished) return;
        if (pageResult != null) {
            capturePages(mc);
            return;
        }
        if (++frames < 2400 && (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen))) return;
        finished = true;
        var report = Path.of(System.getProperty("mushoku.panel.report"));
        try {
            if (!(mc.screen instanceof TitleScreen) || mc.level != null) throw new IllegalStateException("No clean main menu");
            var spells = Path.of(System.getProperty("mushoku.panel.catalog"));
            if (Boolean.getBoolean("mushoku.panel.rowOnly")) {
                PanelCheckRow.check(mc, PanelCheckDescriptions.load(spells));
                Files.writeString(report, "PASS ten K slots, both tabs, exact page, safe removal and reinsertion");
                return;
            }
            PanelChants.checkSpells();
            String outcome = null;
            if (Boolean.getBoolean("mushoku.panel.descriptions")) {
                outcome = PanelCheckDescriptions.check(mc, spells, report.resolveSibling("descriptions.tsv"));
                if (PanelCheckDescriptions.chapter() != null && java.util.Set.of(
                        Spell.FLOOD, Spell.SONIC_BLAST, Spell.ABSOLUTE_ZERO,
                        Spell.ICE_BLADE, Spell.WATER_CANNON, Spell.WATERFALL).contains(PanelCheckDescriptions.chapter())) {
                    PanelCheckRow.check(mc, PanelCheckDescriptions.load(spells));
                } else checkFirePaging(mc, PanelCheckDescriptions.load(spells));
                if (PanelCheckDescriptions.chapter() == null || (Boolean.getBoolean("mushoku.panel.zhOnly")
                        && !Boolean.getBoolean("mushoku.panel.pages"))) {
                    Files.writeString(report, outcome);
                    return;
                }
            }
            var water = beginner(Spell.WATER, Spell.School.WATER);
            var fire = beginner(Spell.BURNING_PLACE, Spell.School.FIRE);
            var catalog = new SpellCatalog(List.of(water, fire), Map.of());
            MagicUi.view = SpellView.of(catalog, SpellProgress.EMPTY.grant(water, catalog).grant(fire, catalog)
                    .select(Spell.WATER, catalog));
            if (outcome != null) {
                PanelCheckBar.check(mc);
                outcome += " + paging, HUD thumbnails, capacity and cooldowns";
                if (Boolean.getBoolean("mushoku.panel.pages")) {
                    mc.getLanguageManager().setSelected("zh_cn");
                    mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
                    pageResult = outcome;
                    finished = false;
                    return;
                }
                Files.writeString(report, outcome);
                return;
            }
            for (var lang : List.of("en_us", "zh_cn")) {
                mc.getLanguageManager().setSelected(lang);
                mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
                check(mc, 640, 480);
                check(mc, 427, 320);
                check(mc, 320, 240);
                check(mc, 150, 240);
                check(mc, 320, 120);
                PanelCheckRow.check(mc, PanelCheckDescriptions.load(spells));
            }
            PanelCheckBar.check(mc);
        } catch (Throwable failure) {
            failure.printStackTrace();
            failures.add(failure.toString());
        } finally {
            if (finished) mc.stop();
        }
        Files.writeString(report,
                failures.isEmpty() ? "PASS all chants, current spell, fire details and bar clicks at five panel sizes in English and Chinese, all HUD thumbnails, cooldowns, selection, capacity, ten K slots, both tabs, exact page, safe removal and reinsertion" : String.join("\n", failures));
    }

    private static void checkFirePaging(Minecraft mc, SpellCatalog catalog) {
        var progress = SpellProgress.EMPTY.grant(catalog.find(Spell.BURNING_PLACE), catalog)
                .grant(catalog.find(Spell.FIREBALL), catalog).grant(catalog.find(Spell.FLAME_SLICE), catalog)
                .grant(catalog.find(Spell.HEAT_HAND), catalog)
                .grant(catalog.find(Spell.EX_FLAME), catalog).grant(catalog.find(Spell.FLAMETHROWER), catalog);
        MagicUi.view = SpellView.of(catalog, progress);
        var edits = new ArrayList<SpellUiPackets.EditBar>();
        var panel = new MagicPanel(edits::add);
        panel.init(mc, 320, 240);
        for (int i = 0; i < 3; i++) {
            click(panel, Component.literal("›"));
            click(panel, MagicUi.text("bar_add"));
        }
        for (int i = 0; i < 3; i++) click(panel, Component.literal("‹"));
        click(panel, MagicUi.text("bar_remove"));
        if (!edits.equals(List.of(new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.FIREBALL), true),
                new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.FLAME_SLICE), true),
                new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.HEAT_HAND), true),
                new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.BURNING_PLACE), false))))
            throw new AssertionError("Wrong fire beginner page " + edits);
        edits.clear();
        click(panel, MagicUi.label(Spell.Rank.INTERMEDIATE));
        click(panel, Component.literal("›"));
        click(panel, MagicUi.text("bar_add"));
        click(panel, Component.literal("‹"));
        click(panel, MagicUi.text("bar_add"));
        if (!edits.equals(List.of(new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.FLAMETHROWER), true),
                new SpellUiPackets.EditBar(ResourceLocation.parse(Spell.EX_FLAME), true))))
            throw new AssertionError("Wrong fire intermediate page " + edits);
    }

    // Real screens need a presented frame each. A draw trace alone leaves the old menu in the main target.
    private static void capturePages(Minecraft mc) throws Exception {
        var report = Path.of(System.getProperty("mushoku.panel.report"));
        if (++frames > 2400) throw new AssertionError("No visible page");
        if (mc.getOverlay() != null) return;
        if (pages == null) {
            if (!(mc.screen instanceof TitleScreen)) return;
            var catalog = PanelCheckDescriptions.load(Path.of(System.getProperty("mushoku.panel.catalog")));
            var spell = catalog.find(PanelCheckDescriptions.chapter());
            var progress = SpellProgress.EMPTY.grant(spell, catalog);
            MagicUi.view = SpellView.of(catalog, progress);
            pages = PanelCheckDescriptions.open(mc, spell, mc.getWindow().getGuiScaledWidth());
            mc.setScreen(pages.getFirst());
            return;
        }
        if (mc.screen != pages.get(page) || ++shown < 8) return;
        var file = report.resolveSibling(mc.screen.getClass().getSimpleName() + ".png");
        try (var frame = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(file);
        }
        if (++page == pages.size()) {
            finished = true;
            boolean distinct = Files.mismatch(report.resolveSibling("PrimerScreen.png"),
                    report.resolveSibling("MagicPanel.png")) != -1;
            String pass = pageResult;
            Files.writeString(report, distinct ? pass + " distinct book and panel frames" : "FAIL duplicate menu frames");
            mc.stop();
        } else {
            shown = 0;
            mc.setScreen(pages.get(page));
        }
    }

    private static Spell beginner(String id, Spell.School school) {
        return new Spell(id, "spell." + id.replace(':', '.'), school, Spell.Rank.BEGINNER, 1, 100, 0, "hold", id);
    }

    private static void check(Minecraft mc, int width, int height) {
        MagicUi.practiceTab = false;
        var edits = new ArrayList<SpellUiPackets.EditBar>();
        var panel = new MagicPanel(edits::add);
        panel.init(mc, width, height);
        String size = width + "x" + height + " ";
        click(panel, MagicUi.text("panel_practice"));
        click(panel, MagicUi.label(Spell.School.FIRE));
        click(panel, MagicUi.text("panel_catalog"));
        if (MagicUi.practiceTab || !MagicUi.view.selected().orElseThrow().equals(Spell.WATER))
            failures.add(size + "switching tabs changed the current spell or failed to return");
        var trace = new Trace(mc);
        panel.render(trace, -1, -1, 0);
        trace.flush();
        if (trace.currentLeft < panel.left + 180 || trace.currentRight > panel.left + panel.w - 10)
            failures.add(size + "current Waterball missing or overlapped by tabs");
        if (!trace.fireArt || !trace.fireHint)
            failures.add(size + "fire thumbnail or description missing after practice tab");
        var initial = MagicUi.view;
        click(panel, MagicUi.text("bar_add"));
        MagicUi.view = new SpellView(initial.entries(), initial.schools(), initial.selected(),
                List.of(Spell.WATER, Spell.BURNING_PLACE));
        panel.refresh();
        click(panel, MagicUi.text("bar_remove"));
        var fire = ResourceLocation.parse(Spell.BURNING_PLACE);
        if (!edits.equals(List.of(new SpellUiPackets.EditBar(fire, true), new SpellUiPackets.EditBar(fire, false))))
            failures.add(size + "wrong bar edit payloads " + edits);
        MagicUi.view = initial;
    }

    static void click(MagicPanel panel, Component label) {
        double scale = panel.pageScale;
        var button = panel.children().stream().filter(PaperScreen.PaperButton.class::isInstance)
                .map(PaperScreen.PaperButton.class::cast).filter(b -> b.getMessage().equals(label)).findFirst().orElseThrow();
        double x = (button.getX() + button.getWidth() / 2.0) * scale;
        double y = (button.getY() + button.getHeight() / 2.0) * scale;
        if (!panel.mouseClicked(x, y, 0)) throw new AssertionError("Cannot click " + label.getString());
        panel.mouseReleased(x, y, 0);
    }

    /** Record what reaches the renderer, including a label dropped because its available width is negative. */
    private static final class Trace extends GuiGraphics {
        int currentLeft = -1, currentRight = -1;
        boolean fireArt, fireHint;

        Trace(Minecraft mc) { super(mc, mc.renderBuffers().bufferSource()); }

        @Override public int drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
            var selected = MagicUi.view.find(Spell.WATER).orElseThrow();
            if (text.getString().equals(MagicUi.text("current", Component.translatable(selected.name())).getString())) {
                currentLeft = x;
                currentRight = x + font.width(text);
            }
            return super.drawString(font, text, x, y, color, shadow);
        }

        @Override public void drawWordWrap(Font font, FormattedText text, int x, int y, int width, int color) {
            var hint = MagicUi.text("intro", MagicUi.text("burning_hint", Component.keybind("key." + Mushoku.MOD_ID + ".chant")));
            if (text.getString().equals(hint.getString())) fireHint = true;
            super.drawWordWrap(font, text, x, y, width, color);
        }

        @Override public void blit(ResourceLocation texture, int x, int y, int w, int h, float u, float v,
                int sw, int sh, int tw, int th) {
            if (texture.equals(PaperScreen.spellArt(Spell.BURNING_PLACE)) && w > 0 && h > 0) fireArt = true;
            super.blit(texture, x, y, w, h, u, v, sw, sh, tw, th);
        }
    }
}
