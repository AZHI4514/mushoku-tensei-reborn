package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.Cooldown;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Render the production HUD against deterministic owner snapshots, without joining a world. */
final class PanelCheckBar extends GuiGraphics {
    private static final List<String> SPELLS = List.of(Spell.WATER, Spell.DEEP_MIST, Spell.BLIZZARD,
            Spell.STORM, Spell.LIGHTNING, Spell.BURNING_PLACE, Spell.EX_FLAME, Spell.EXODUS, Spell.LANCE, Spell.FORTRESS);
    private final List<ResourceLocation> art = new ArrayList<>();
    private final List<Integer> widths = new ArrayList<>();
    private final List<Integer> markers = new ArrayList<>();

    private PanelCheckBar(Minecraft mc) { super(mc, mc.renderBuffers().bufferSource()); }

    static void checkPillar(Minecraft mc) {
        var icons = new ArrayList<>(SPELLS);
        icons.add(Spell.PILLAR);
        var art = icons.stream().map(PaperScreen::spellArt).toList();
        if (art.stream().distinct().count() != icons.size()
                || mc.getResourceManager().getResource(PaperScreen.spellArt(Spell.PILLAR)).isEmpty())
            throw new AssertionError("Pillar icon missing or reused");
        var trace = new PanelCheckBar(mc);
        var view = MagicUi.view;
        var bar = List.of(Spell.LANCE, Spell.PILLAR, Spell.FORTRESS);
        var layout = PanelLayout.bar(trace.guiHeight(), bar.size());
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.PILLAR), 110, 10));
        trace.sample(new SpellView(view.entries(), view.schools(), Optional.of(Spell.PILLAR), bar),
                trace.guiHeight(), 100, bar.stream().map(PaperScreen::spellArt).toList(), 1, List.of(layout.size() - 4));
        SpellBarHud.clear();
    }

    static void check(Minecraft mc) {
        var original = MagicUi.view;
        var bar = new ArrayList<>(SPELLS);
        bar.remove(Spell.WATER);
        bar.add(Spell.FLAME_SLICE);
        if (bar.size() != SpellProgress.BAR_SIZE) throw new AssertionError("Wrong bar capacity");
        MagicUi.view = new SpellView(original.entries(), original.schools(), Optional.of(Spell.BURNING_PLACE), bar);
        var panel = new MagicPanel(request -> { throw new AssertionError("Full bar accepted edit"); });
        panel.init(mc, 320, 240);
        PanelCheck.click(panel, MagicUi.label(Spell.School.WATER));
        var full = panel.children().stream().filter(PaperScreen.PaperButton.class::isInstance)
                .map(PaperScreen.PaperButton.class::cast)
                .filter(b -> b.getMessage().equals(MagicUi.text("bar_full"))).findFirst().orElseThrow();
        if (full.active) throw new AssertionError("Full bar still active");

        var trace = new PanelCheckBar(mc);
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.DEEP_MIST), 110, 20));
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.LIGHTNING), 175, 100));
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.WATER), 100, 10));
        var view = new SpellView(original.entries(), original.schools(), Optional.of(Spell.BLIZZARD), SPELLS);
        var icons = SPELLS.stream().map(PaperScreen::spellArt).toList();
        if (icons.stream().distinct().count() != SPELLS.size() || icons.stream().anyMatch(t -> mc.getResourceManager().getResource(t).isEmpty()))
            throw new AssertionError("Missing or reused spell thumbnail");
        int height = trace.guiHeight();
        var layout = PanelLayout.bar(height, SPELLS.size());
        int width = layout.size() - 4;
        trace.sample(view, height, 100, icons, 2, List.of(width / 2, width * 3 / 4));
        trace.sample(new SpellView(view.entries(), view.schools(), Optional.of(Spell.STORM), SPELLS),
                height, 110, icons, 3, List.of((int) Math.ceil(width * 0.65f)));
        SpellBarHud.clear();
        // The two fire spells share practice, but must never share a timer or a selected slot.
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.EX_FLAME), 104, 10));
        SpellBarHud.receive(new Cooldown(ResourceLocation.parse(Spell.EXODUS), 114, 20));
        trace.sample(new SpellView(view.entries(), view.schools(), Optional.of(Spell.EX_FLAME), SPELLS),
                height, 100, icons, SPELLS.indexOf(Spell.EX_FLAME),
                List.of((int) Math.ceil(width * .4f), (int) Math.ceil(width * .7f)));
        trace.sample(new SpellView(view.entries(), view.schools(), Optional.of(Spell.EXODUS), SPELLS),
                height, 104, icons, SPELLS.indexOf(Spell.EXODUS), List.of((int) Math.ceil(width * .5f)));
        SpellBarHud.clear();
        trace.sample(view, height, 110, icons, 2, List.of());
        // Swap one slot at a time. Compare with every previous icon, including the other new spells.
        var seen = new java.util.HashSet<>(icons);
        var replacements = Map.ofEntries(
                Map.entry(Spell.FLAME_SLICE, 4), Map.entry(Spell.FIREBALL, 10),
                Map.entry(Spell.ROCK_BULLET, 10),
                Map.entry(Spell.STONE_CANNON, 10),
                Map.entry(Spell.SQUALL, 20),
                Map.entry(Spell.SANDSTORM, 60), Map.entry(Spell.TORNADO, 60),
                Map.entry(Spell.PILLAR, 10), Map.entry(Spell.HEDGEHOG, 20),
                Map.entry(Spell.FLAMETHROWER, 10),
                Map.entry(Spell.HEAT_HAND, 10),
                Map.entry(Spell.HEALING, 10), Map.entry(Spell.EX_HEALING, 10),
                Map.entry(Spell.SONIC_BOOM, 10),
                Map.entry(Spell.WIND_BLAST, 10),
                Map.entry(Spell.FLOOD, 10), Map.entry(Spell.WATERFALL, 10),
                Map.entry(Spell.WATER_ARROW, 10),
                Map.entry(Spell.WATER_SHIELD, 10),
                Map.entry(Spell.ICE_SMASH, 10),
                Map.entry(Spell.ICE_BLADE, 10),
                Map.entry(Spell.SONIC_BLAST, 20),
                Map.entry(Spell.ICE_FORTRESS, 10),
                Map.entry(Spell.ICICLE_FIELD, 10),
                Map.entry(Spell.ABSOLUTE_ZERO, 160),
                Map.entry(Spell.WATER_CANNON, 10),
                Map.entry(Spell.WATER_SPLASH, 10),
                Map.entry(Spell.ICICLE_BREAK, 10),
                Map.entry(Spell.ICE_LANCE, 10),
                Map.entry(Spell.ICE_PILLAR, 10),
                Map.entry(Spell.ICICLE_EDGE, 10),
                Map.entry(Spell.PHYSICAL_SHIELD, 12), Map.entry(Spell.CONFINEMENT, 100));
        for (var replacement : replacements.entrySet()) {
            var id = replacement.getKey();
            int ticks = replacement.getValue();
            var swapped = new ArrayList<>(SPELLS);
            int slot = id.equals(Spell.HEDGEHOG) ? 0 : SpellProgress.BAR_SIZE - 1;
            swapped.set(slot, id);
            var art = PaperScreen.spellArt(id);
            if (art == null || !seen.add(art) || mc.getResourceManager().getResource(art).isEmpty())
                throw new AssertionError("Missing or reused thumbnail: " + id);
            SpellBarHud.receive(new Cooldown(ResourceLocation.parse(id), 100 + ticks, ticks));
            trace.sample(new SpellView(view.entries(), view.schools(), Optional.of(id), swapped),
                    height, 100 + ticks / 2, swapped.stream().map(PaperScreen::spellArt).toList(), slot,
                    List.of((int) Math.ceil(width * .5f)));
            SpellBarHud.clear();
        }
        checkPillar(mc);
        MagicUi.view = original;
    }

    private void sample(SpellView view, int height, long now, List<ResourceLocation> icons, int selected,
                        List<Integer> expected) {
        art.clear();
        widths.clear();
        markers.clear();
        SpellBarHud.draw(this, view, height, now);
        flush();
        var layout = PanelLayout.bar(height, icons.size());
        if (!art.equals(icons) || !widths.equals(expected)
                || !markers.equals(List.of(layout.y(selected) + layout.size() / 2)))
            throw new AssertionError("HUD at " + now + " icons=" + art + " bars=" + widths + " selection=" + markers);
    }

    @Override public void blit(ResourceLocation texture, int x, int y, int w, int h, float u, float v,
                               int sw, int sh, int tw, int th) {
        if (x <= 0 || x + w > 30 || y < 0 || y + h > guiHeight() - 28 || w != h || w <= 0)
            throw new AssertionError("HUD icon out of bounds");
        art.add(texture);
        super.blit(texture, x, y, w, h, u, v, sw, sh, tw, th);
    }

    @Override public void fill(int x1, int y1, int x2, int y2, int color) {
        if (color == 0xff6ee8f5) widths.add(x2 - x1);
        if (color == 0xffffd677 && x1 == 1 && y2 - y1 == 7) markers.add(y1 + 3);
        super.fill(x1, y1, x2, y2, color);
    }
}
