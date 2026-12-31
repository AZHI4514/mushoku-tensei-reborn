package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.Cooldown;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.EditBar;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.ResourceLocation;

/** Use the centers of the rendered squares, independently of the panel's layout and hit boxes. */
final class PanelCheckRow extends GuiGraphics {
    private static final List<String> ORDER = List.of(Spell.WATER, Spell.LIGHTNING, Spell.LANCE,
            Spell.ICE_SMASH, Spell.FLAME_SLICE, Spell.STORM, Spell.PILLAR, Spell.ICICLE_BREAK,
            Spell.FLOOD, Spell.CONFINEMENT);
    private final MagicPanel panel;
    private final TreeMap<Integer, Integer> centers = new TreeMap<>();
    private final TreeMap<Integer, ResourceLocation> icons = new TreeMap<>();
    private final List<Integer> selected = new ArrayList<>(), cooling = new ArrayList<>();
    private ResourceLocation detail;
    private float scale;

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void check(Minecraft mc, SpellCatalog catalog) {
        var saved = MagicUi.view;
        var tab = MagicUi.practiceTab;
        try {
            var progress = SpellProgress.EMPTY;
            for (var id : ORDER) progress = progress.grant(catalog.find(id), catalog).setSlot(id, true, catalog);
            progress = progress.select(Spell.PILLAR, catalog);
            SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.PILLAR), 5, 10));
            for (var size : List.of(new int[]{640, 480}, new int[]{427, 320}, new int[]{320, 240},
                    new int[]{150, 240}, new int[]{320, 120})) {
                var edits = new ArrayList<EditBar>();
                MagicUi.practiceTab = true;
                MagicUi.view = SpellView.of(catalog, progress);
                var panel = new MagicPanel(edits::add);
                panel.init(mc, size[0], size[1]);
                var row = new PanelCheckRow(mc, panel);
                // Same school and rank. Browse both ways without changing the cast selection.
                row.click(ORDER.indexOf(Spell.WATER), true);
                row = new PanelCheckRow(mc, panel);
                row.expectDetail(Spell.WATER);
                var beginners = List.of(Spell.ICE_BLADE, Spell.ICE_SMASH, Spell.WATER_ARROW, Spell.WATER_SHIELD, Spell.WATER);
                require(catalog.at(Spell.School.WATER, Spell.Rank.BEGINNER).stream().map(Spell::id).toList().equals(beginners),
                        "Update K panel paging for the shipped water beginners");
                for (int i = beginners.size() - 2; i >= 0; --i) {
                    PanelCheck.click(panel, net.minecraft.network.chat.Component.literal("‹"));
                    new PanelCheckRow(mc, panel).expectDetail(beginners.get(i));
                }
                for (int i = 1; i < beginners.size(); ++i) {
                    PanelCheck.click(panel, net.minecraft.network.chat.Component.literal("›"));
                    new PanelCheckRow(mc, panel).expectDetail(beginners.get(i));
                }
                row = new PanelCheckRow(mc, panel);
                row.click(ORDER.indexOf(Spell.ICE_SMASH), true);
                row = new PanelCheckRow(mc, panel);
                row.expectDetail(Spell.ICE_SMASH);
                // Visit both storms and both kinds of ground spell
                // before reopening the third fire beginner page. None of these clicks edits a slot.
                for (var id : List.of(Spell.CONFINEMENT, Spell.LANCE, Spell.STORM, Spell.LIGHTNING, Spell.ICICLE_BREAK, Spell.FLOOD, Spell.FLAME_SLICE)) {
                    row.click(ORDER.indexOf(id), true);
                    row = new PanelCheckRow(mc, panel);
                    row.expectDetail(id);
                }
                require(edits.isEmpty() && MagicUi.view.bar().equals(ORDER)
                        && Spell.PILLAR.equals(MagicUi.selectedSpell()), "Browsing edited the bar or changed spell");

                var slice = ResourceLocation.parse(Spell.FLAME_SLICE);
                PanelCheck.click(panel, MagicUi.text("bar_remove"));
                require(edits.equals(List.of(new EditBar(slice, false))), "Wrong removal " + edits);
                var removed = progress.setSlot(Spell.FLAME_SLICE, false, catalog);
                MagicUi.view = SpellView.of(catalog, removed);
                panel.refresh();
                row = new PanelCheckRow(mc, panel);
                row.click(9, false);
                PanelCheck.click(panel, MagicUi.text("bar_add"));
                require(edits.equals(List.of(new EditBar(slice, false), new EditBar(slice, true))), "Wrong edit " + edits);
                MagicUi.view = SpellView.of(catalog, removed.setSlot(Spell.FLAME_SLICE, true, catalog));
                panel.refresh();
                new PanelCheckRow(mc, panel).click(9, true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.FLAME_SLICE);

                var withArrow = removed.grant(catalog.find(Spell.WATER_ARROW), catalog)
                        .setSlot(Spell.WATER_ARROW, true, catalog);
                MagicUi.view = SpellView.of(catalog, withArrow);
                panel.refresh();
                new PanelCheckRow(mc, panel).click(9, true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.WATER_ARROW);
                PanelCheck.click(panel, net.minecraft.network.chat.Component.literal("›"));
                new PanelCheckRow(mc, panel).expectDetail(Spell.WATER_SHIELD);
                PanelCheck.click(panel, net.minecraft.network.chat.Component.literal("›"));
                new PanelCheckRow(mc, panel).expectDetail(Spell.WATER);
                require(Spell.PILLAR.equals(MagicUi.selectedSpell()), "Browsing Water Arrow changed the active slot");

                // Check another water beginner in the last slot without removing coverage of Ice Smash.
                var withBlade = removed.grant(catalog.find(Spell.ICE_BLADE), catalog)
                        .setSlot(Spell.ICE_BLADE, true, catalog);
                MagicUi.view = SpellView.of(catalog, withBlade);
                panel.refresh();
                new PanelCheckRow(mc, panel).click(9, true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.ICE_BLADE);

                // Add an earth beginner alongside both intermediate earth pages at full capacity.
                var withRock = removed.grant(catalog.find(Spell.ROCK_BULLET), catalog)
                        .setSlot(Spell.ROCK_BULLET, true, catalog);
                MagicUi.view = SpellView.of(catalog, withRock);
                panel.refresh();
                new PanelCheckRow(mc, panel).click(9, true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.ROCK_BULLET);
                require(Spell.PILLAR.equals(MagicUi.selectedSpell()), "Browsing Rock Bullet changed the active slot");

                var withFalls = removed.grant(catalog.find(Spell.WATERFALL), catalog)
                        .setSlot(Spell.WATERFALL, true, catalog);
                MagicUi.view = SpellView.of(catalog, withFalls);
                panel.refresh();
                new PanelCheckRow(mc, panel).click(9, true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.WATERFALL);
                new PanelCheckRow(mc, panel).click(withFalls.bar().indexOf(Spell.FLOOD), true);
                new PanelCheckRow(mc, panel).expectDetail(Spell.FLOOD);
                require(Spell.PILLAR.equals(MagicUi.selectedSpell()), "Browsing Waterfall changed the active slot");

                MagicUi.view = SpellView.of(catalog, SpellProgress.EMPTY);
                panel.refresh();
                new PanelCheckRow(mc, panel).click(0, false);
                require(edits.size() == 2, "Unexpected slot edit " + edits);
            }
        } finally {
            MagicUi.view = saved;
            MagicUi.practiceTab = tab;
            SpellBarHud.clear();
        }
    }

    private PanelCheckRow(Minecraft mc, MagicPanel panel) {
        super(mc, mc.renderBuffers().bufferSource());
        this.panel = panel;
        panel.render(this, -1, -1, 0);
        flush();
        require(centers.size() == 10 && centers.values().stream().distinct().count() == 1,
                "Expected ten visible slots in one row above K panel, got " + centers);
        var bar = MagicUi.view.bar();
        var xs = List.copyOf(centers.keySet());
        require(List.copyOf(icons.keySet()).equals(xs.subList(0, bar.size()))
                && List.copyOf(icons.values()).equals(bar.stream().map(PaperScreen::spellArt).toList()),
                "K slot thumbnails out of order " + icons);
        var cursor = bar.isEmpty() ? List.of() : List.of(xs.get(bar.indexOf(Spell.PILLAR)));
        require(selected.equals(cursor) && cooling.equals(cursor), "K marker or cooldown moved off its spell");
        for (int i = 0; i < bar.size(); i++) {
            int x = xs.get(i);
            var name = net.minecraft.network.chat.Component.translatable(MagicUi.view.find(bar.get(i)).orElseThrow().name());
            require(panel.children().stream().anyMatch(c -> c instanceof Button b && b.isMouseOver(x, centers.get(x))
                    && b.getTooltip() != null && b.getMessage().equals(MagicUi.text("bar_view", name))),
                    "Missing name or hit box at " + x);
        }
    }

    private void expectDetail(String id) {
        require(!MagicUi.practiceTab && PaperScreen.spellArt(id).equals(detail),
                "K slot opened wrong detail: expected " + id + " but saw " + detail);
    }

    private void click(int index, boolean occupied) {
        int cx = List.copyOf(centers.keySet()).get(index);
        double x = cx * scale, y = centers.get(cx) * scale;
        require(panel.mouseClicked(x, y, 0) == occupied, "Wrong hit at K slot " + index);
        panel.mouseReleased(x, y, 0);
    }

    @Override public void fill(int x1, int y1, int x2, int y2, int color) {
        if (y2 < panel.top) {
            if (x2 - x1 == y2 - y1 && x2 - x1 >= 16) {
                scale = pose().last().pose().m00();
                require(x1 >= 0 && y1 >= 0 && x2 * scale <= panel.width && (panel.top + panel.h) * scale <= panel.height,
                        "K panel or slot outside screen");
                centers.put((x1 + x2) / 2, (y1 + y2) / 2);
            }
            if (color == 0xffffd677 && x2 - x1 == 8) selected.add((x1 + x2) / 2);
            if (color == 0xff6ee8f5) cooling.add(x2); // half the icon width at menu tick zero
        }
        super.fill(x1, y1, x2, y2, color);
    }

    @Override public void blit(ResourceLocation texture, int x, int y, int w, int h, float u, float v,
                               int sw, int sh, int tw, int th) {
        if (y < panel.top && w == h) icons.put(x + w / 2, texture);
        if (y >= panel.top && w == h && tw == 96) detail = texture;
        super.blit(texture, x, y, w, h, u, v, sw, sh, tw, th);
    }
}
