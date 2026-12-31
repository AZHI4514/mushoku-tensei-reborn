package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.registry.ModItems;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.client.ui.MagicUi.text;

/** Exercise the real client font, wrapping and chapter navigation without opening a world. */
final class PanelCheckDescriptions extends GuiGraphics {
    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry(Spell.HEAT_HAND, "heat_hand_hint"),
            Map.entry(Spell.SONIC_BOOM, "sonic_boom_hint"),
            Map.entry(Spell.WIND_BLAST, "wind_blast_hint"),
            Map.entry(Spell.FLAME_SLICE, "flame_slice_hint"),
            Map.entry(Spell.FIREBALL, "fireball_hint"),
            Map.entry(Spell.STONE_CANNON, "stone_cannon_hint"),
            Map.entry(Spell.PILLAR, "pillar_hint"),
            Map.entry(Spell.TORNADO, "tornado_hint"),
            Map.entry(Spell.HEALING, "healing_hint"),
            Map.entry(Spell.EX_HEALING, "ex_healing_hint"),
            Map.entry(Spell.PHYSICAL_SHIELD, "physical_shield_hint"),
            Map.entry(Spell.CONFINEMENT, "confinement_hint"),
            Map.entry(Spell.ICE_SMASH, "ice_smash_hint"),
            Map.entry(Spell.ICE_BLADE, "ice_blade_hint"),
            Map.entry(Spell.WATER_ARROW, "water_arrow_hint"),
            Map.entry(Spell.WATER_SHIELD, "water_shield_hint"),
            Map.entry(Spell.WATER, "water_hint"),
            Map.entry(Spell.STORM, "storm_hint"),
            Map.entry(Spell.SQUALL, "squall_hint"),
            Map.entry(Spell.SONIC_BLAST, "sonic_hint"),
            Map.entry(Spell.ICE_FORTRESS, "ice_fortress_hint"),
            Map.entry(Spell.ICICLE_FIELD, "field_hint"),
            Map.entry(Spell.ABSOLUTE_ZERO, "absolute_zero_hint"),
            Map.entry(Spell.WATER_CANNON, "water_cannon_hint"),
            Map.entry(Spell.WATER_SPLASH, "splash_hint"),
            Map.entry(Spell.ICICLE_BREAK, "icicle_hint"),
            Map.entry(Spell.ICE_LANCE, "ice_lance_hint"),
            Map.entry(Spell.ICE_PILLAR, "ice_pillar_hint"),
            Map.entry(Spell.ICICLE_EDGE, "edge_hint"),
            Map.entry(Spell.BLIZZARD, "blizzard_hint"),
            Map.entry(Spell.EXODUS, "exodus_hint"),
            Map.entry(Spell.WATERFALL, "waterfall_hint"),
            Map.entry(Spell.FLOOD, "flood_hint"),
            Map.entry(Spell.DEEP_MIST, "mist_hint"),
            Map.entry(Spell.LIGHTNING, "lightning_hint"),
            Map.entry(Spell.ROCK_BULLET, "rock_bullet_hint"),
            Map.entry(Spell.LANCE, "lance_hint"),
            Map.entry(Spell.FORTRESS, "earth_hint"),
            Map.entry(Spell.BURNING_PLACE, "burning_hint"),
            Map.entry(Spell.FLAMETHROWER, "flamethrower_hint"),
            Map.entry(Spell.EX_FLAME, "ex_flame_hint"),
            Map.entry(Spell.SANDSTORM, "sandstorm_hint"),
            Map.entry(Spell.HEDGEHOG, "hedgehog_hint"));

    static SpellCatalog load(Path directory) throws IOException {
        var spells = new ArrayList<Spell>();
        try (var files = Files.newDirectoryStream(directory, "*.json")) {
            for (var file : files) {
                var data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                spells.add(new Spell(data.get("id").getAsString(), data.get("name").getAsString(),
                        Spell.School.valueOf(data.get("school").getAsString().toUpperCase(Locale.ROOT)),
                        Spell.Rank.valueOf(data.get("rank").getAsString().toUpperCase(Locale.ROOT)),
                        data.get("mana").getAsInt(), data.get("chant_ticks").getAsInt(),
                        data.get("recovery_ticks").getAsInt(), data.get("activation").getAsString(), data.get("effect").getAsString(),
                        data.has("direct_study") && data.get("direct_study").getAsBoolean()));
            }
        }
        var catalog = new SpellCatalog(spells, Map.of());
        if (spells.size() != HINTS.size() || HINTS.keySet().stream().anyMatch(id -> catalog.find(id) == null))
            throw new AssertionError("Missing or unexpected shipped spell");
        return catalog;
    }

    static String chapter() {
        return switch (System.getProperty("mushoku.panel.chapter", "")) {
            case "" -> null;
            case "waterfall" -> Spell.WATERFALL;
            case "flood" -> Spell.FLOOD;
            case "waterArrow" -> Spell.WATER_ARROW;
            case "waterShield" -> Spell.WATER_SHIELD;
            case "iceSmash" -> Spell.ICE_SMASH;
            case "iceBlade" -> Spell.ICE_BLADE;
            case "sonic" -> Spell.SONIC_BLAST;
            case "iceFortress" -> Spell.ICE_FORTRESS;
            case "field" -> Spell.ICICLE_FIELD;
            case "absoluteZero" -> Spell.ABSOLUTE_ZERO;
            case "waterCannon" -> Spell.WATER_CANNON;
            case "splash" -> Spell.WATER_SPLASH;
            case "icicle" -> Spell.ICICLE_BREAK;
            case "iceLance" -> Spell.ICE_LANCE;
            case "icePillar" -> Spell.ICE_PILLAR;
            case "edge" -> Spell.ICICLE_EDGE;
            case "lightning" -> Spell.LIGHTNING;
            case "exodus" -> Spell.EXODUS;
            case "flamethrower" -> Spell.FLAMETHROWER;
            case "exFlame" -> Spell.EX_FLAME;
            case "heatHand" -> Spell.HEAT_HAND;
            case "sonicBoom" -> Spell.SONIC_BOOM;
            case "windBlast" -> Spell.WIND_BLAST;
            case "flameSlice" -> Spell.FLAME_SLICE;
            case "fireball" -> Spell.FIREBALL;
            case "stoneCannon" -> Spell.STONE_CANNON;
            case "pillar" -> Spell.PILLAR;
            case "rockBullet" -> Spell.ROCK_BULLET;
            case "squall" -> Spell.SQUALL;
            case "sandstorm" -> Spell.SANDSTORM;
            case "hedgehog" -> Spell.HEDGEHOG;
            case "tornado" -> Spell.TORNADO;
            case "healing" -> Spell.HEALING;
            case "exHealing" -> Spell.EX_HEALING;
            case "shield" -> Spell.PHYSICAL_SHIELD;
            case "barrier" -> Spell.CONFINEMENT;
            default -> throw new AssertionError("Unknown panel chapter");
        };
    }

    static String check(Minecraft mc, Path directory, Path evidence) throws IOException {
        var catalog = load(directory);
        var chapter = chapter();
        var samples = catalog.all().stream().filter(s -> chapter == null || chapter.equals(s.id())
                || Spell.WATER_SPLASH.equals(chapter) && (Spell.ICE_SMASH.equals(s.id()) || Spell.ICICLE_EDGE.equals(s.id())))
                .toList();
        if (samples.isEmpty()) throw new AssertionError("No matching spells");
        var chant = mapping(mc, "chant");
        var mode = mapping(mc, "fortress_mode");
        var rows = new ArrayList<String>();
        var orphans = new ArrayList<String>();
        rows.add("language\twidth\tmode\tspell\tscreen\tvisible rows");
        var languages = Boolean.getBoolean("mushoku.panel.zhOnly") ? List.of("zh_cn") : List.of("zh_cn", "en_us");
        for (var lang : languages) {
            mc.getLanguageManager().setSelected(lang);
            mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
            for (var mastery : List.of(ChantMastery.EMPTY, new ChantMastery(THRESHOLD, THRESHOLD, 0), new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD))) {
                // Keep both endpoints on the defaults and check rebinding during shortened casting.
                boolean rebound = mastery.shortened() > 0 && mastery.silent() == 0;
                chant.setKey(rebound ? InputConstants.getKey("key.keyboard.f8") : chant.getDefaultKey());
                mode.setKey(rebound ? InputConstants.getKey("key.keyboard.f9") : mode.getDefaultKey());
                for (var spell : samples) {
                    var progress = SpellProgress.EMPTY.grant(spell, catalog).withMastery(spell.school(), mastery);
                    MagicUi.view = SpellView.of(catalog, progress);
                    var cast = chant.getTranslatedKeyMessage();
                    boolean hasMode = spell.id().equals(Spell.HEALING) || spell.id().equals(Spell.EX_HEALING)
                            || spell.id().equals(Spell.TORNADO) || spell.id().equals(Spell.FORTRESS) || spell.id().equals(Spell.FIREBALL);
                    var hint = hasMode ? text(HINTS.get(spell.id()), mode.getTranslatedKeyMessage(), cast)
                            : text(HINTS.get(spell.id()), cast);
                    var intro = text("intro", hint).getString();
                    if (!intro.startsWith(lang.equals("zh_cn") ? "介绍：" : "Intro: ")
                            || !intro.contains(cast.getString()) || hasMode
                            && !intro.contains(mode.getTranslatedKeyMessage().getString()))
                        throw new AssertionError("Missing localized key prompt: " + intro);
                    var expected = List.of(intro, text("mana", spell.mana()).getString(),
                            text("duration", seconds(spell.chantTicks())).getString(),
                            text("recovery", seconds(spell.recoveryTicks())).getString());
                    for (int width : new int[]{640, 390, 320}) {
                        for (var screen : open(mc, spell, width)) {
                            String id = String.join("\t", lang, "" + width, mastery.automatic().name(), spell.id(), screen.getClass().getSimpleName());
                            var trace = new PanelCheckDescriptions(mc, screen, spell, id);
                            screen.render(trace, -1, -1, 0);
                            trace.flush();
                            // The seventh intro row at 320 pushes the last stat below the panel.
                            if (screen instanceof MagicPanel && width == 320 && spell.id().equals(Spell.PHYSICAL_SHIELD)
                                    && !trace.lines.contains(expected.getLast()))
                                throw new AssertionError("Physical Shield lost the cooldown at 320: " + id + " " + trace.lines);
                            trace.assertRows(expected);
                            if (spell.id().equals(Spell.SQUALL) && trace.lines.stream().noneMatch(
                                    row -> row.contains(lang.equals("zh_cn") ? "36秒" : "36-second")))
                                orphans.add("Squall duration split across lines: " + id + " " + trace.lines);
                            if (lang.equals("zh_cn")) {
                                var introRows = trace.lines.subList(0, trace.lines.size() - 3);
                                if (spell.id().equals(Spell.WATERFALL) && introRows.stream().noneMatch(line -> line.contains("24秒")))
                                    orphans.add("Waterfall duration split across lines: " + id + " " + introRows);
                                if (spell.id().equals(Spell.FLAMETHROWER) && introRows.size() > 2)
                                    orphans.add("Flamethrower intro exceeds two lines: " + id + " " + introRows);
                                if (introRows.stream().anyMatch(row -> row.matches("^[，、。].*|^.$|^.。$")))
                                    orphans.add(id + " " + introRows);
                            }
                            rows.add(id + "\t" + String.join(" | ", trace.lines));
                        }
                    }
                }
            }
        }
        Files.write(evidence, rows);
        if (!orphans.isEmpty())
            throw new AssertionError("Orphaned punctuation or final character:\n" + String.join("\n", orphans));
        if (rows.size() != 1 + languages.size() * 3 * samples.size() * 3 * 2) throw new AssertionError("Incomplete coverage");
        return "PASS " + (rows.size() - 1) + " spell descriptions. See " + evidence;
    }

    static List<PaperScreen> open(Minecraft mc, Spell spell, int width) {
        int height = width == 640 ? 480 : 240;
        var item = ModItems.TEXTBOOKS.stream().map(holder -> holder.get())
                .filter(book -> book.spellId().equals(spell.id())).findFirst().orElseThrow();
        var book = new PrimerScreen(item);
        book.init(mc, width, height);
        var panel = new MagicPanel();
        panel.init(mc, width, height);
        return List.of(book, panel);
    }

    // The shipped definitions contain each rank's full timings, independently of SpellView.
    private static String seconds(int ticks) {
        return ticks % 20 == 0 ? Integer.toString(ticks / 20) : Double.toString(ticks / 20.0);
    }

    private static KeyMapping mapping(Minecraft mc, String name) {
        return Arrays.stream(mc.options.keyMappings).filter(m -> m.getName().equals("key." + Mushoku.MOD_ID + "." + name))
                .findFirst().orElseThrow();
    }

    private final List<String> lines = new ArrayList<>();
    private final String sample;
    private final int left, right, top, bottom;
    private final ResourceLocation art;
    private final boolean panel, hasArtPage;
    private final PaperScreen.PaperButton barButton;
    private boolean sawRemove;
    private int nextY, artRight;

    private PanelCheckDescriptions(Minecraft mc, PaperScreen screen, Spell spell, String sample) {
        super(mc, mc.renderBuffers().bufferSource());
        this.sample = sample;
        panel = screen instanceof MagicPanel;
        barButton = panel ? screen.children().stream().filter(PaperScreen.PaperButton.class::isInstance)
                .map(PaperScreen.PaperButton.class::cast)
                .filter(b -> b.getMessage().equals(text("bar_remove"))).findFirst().orElseThrow() : null;
        boolean narrow = screen.width < 390;
        hasArtPage = panel || !narrow;
        left = screen.left + (panel ? screen.w / 3 : 18);
        right = screen.left + (panel ? screen.w - 13 : (narrow ? screen.w : screen.w / 2) - 18);
        top = screen.top + (panel ? 129 : 94);
        bottom = screen.top + screen.h - (panel ? 14 : narrow ? 44 : 24);
        art = PaperScreen.spellArt(spell.id());
    }

    @Override public void blit(ResourceLocation texture, int x, int y, int w, int h, float u, float v,
                               int sw, int sh, int tw, int th) {
        if (texture.equals(art) && (!panel || y >= top - 10)) artRight = x + w;
        super.blit(texture, x, y, w, h, u, v, sw, sh, tw, th);
    }

    /** Both drawWordWrap and ordinary Components reach this overload, one visible row at a time. */
    @Override public int drawString(Font font, FormattedCharSequence chars, int x, int y, int color, boolean shadow) {
        if (x >= left && x < right && y >= top && y < bottom) {
            var text = new StringBuilder();
            chars.accept((index, style, code) -> { text.appendCodePoint(code); return true; });
            // The new shortcut button is under the thumbnail, inside the old text sampling rectangle.
            // Exclude only its own label inside its widget, never an intro drawn into the illustration.
            if (barButton != null && barButton.isMouseOver(x, y) && text.toString().equals(barButton.getMessage().getString())) {
                sawRemove = true;
                return super.drawString(font, chars, x, y, color, shadow);
            }
            int end = x + font.width(chars);
            if ((panel && x < Math.max(artRight, barButton.getX() + barButton.getWidth()))
                    || y < nextY || end > right || y + font.lineHeight > bottom
                    || !containsPointInScissor(x, y) || !containsPointInScissor(end - 1, y + font.lineHeight - 1))
                throw new AssertionError(sample + " clipped or overlapping row at " + x + "," + y + ": " + text);
            nextY = y + font.lineHeight;
            lines.add(text.toString());
        }
        return super.drawString(font, chars, x, y, color, shadow);
    }

    private void assertRows(List<String> expected) {
        if (panel && sample.startsWith("zh_cn\t390\tFULL\t") && !sawRemove)
            throw new AssertionError(sample + " missing separate remove button under thumbnail");
        int n = lines.size() - 3;
        if ((hasArtPage && artRight == 0) || n < 1 || !expected.subList(1, 4).equals(lines.subList(n, lines.size()))
                || !String.join("", lines.subList(0, n)).replace(" ", "").equals(expected.getFirst().replace(" ", "")))
            throw new AssertionError(sample + " expected " + expected + ", rendered " + lines);
    }
}
