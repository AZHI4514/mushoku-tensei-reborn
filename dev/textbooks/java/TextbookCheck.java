package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellBook;
import com.azhi.mushoku.registry.ModCreativeTabs;
import com.azhi.mushoku.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Check the real inventory, Open packets, visible text, narrow controls and command sync in one new world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class TextbookCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.textbooks.report"));
    private static final boolean TOOLTIPS = Boolean.getBoolean("mushoku.textbooks.tooltips");
    private static final List<String> LOG = new ArrayList<>();
    private static int ticks, phase, index;
    private static String capture;
    private static boolean done;
    private static List<SpellBook> shelf;

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("pages.txt"), LOG);
        Files.writeString(REPORT, result);
        mc.stop();
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (capture == null || done) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(capture + ".png"));
        }
        capture = null;
    }

    private static void openShelf(CreativeModeInventoryScreen gui) {
        var tab = ModCreativeTabs.MAIN.get();
        if (!gui.getCurrentPage().getVisibleTabs().contains(tab)) {
            gui.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b -> b.getMessage().getString().equals(">")).findFirst().orElseThrow().onPress();
        }
        var page = gui.getCurrentPage();
        require(page.getVisibleTabs().contains(tab), "Missing creative tab");
        int x = gui.getGuiLeft() + page.getColumn(tab) * 27 + 13 + (tab.isAlignedRight() ? 7 : 0);
        int y = gui.getGuiTop() + (page.isTop(tab) ? -16 : 150);
        gui.mouseClicked(x, y, 0);
        gui.mouseReleased(x, y, 0);
        var displayed = gui.getMenu().items.stream().map(ItemStack::getItem).toList();
        require(displayed.size() == ModItems.TEXTBOOKS.size() && displayed.stream().allMatch(SpellBook.class::isInstance),
                "Unexpected creative items " + displayed);
        shelf = displayed.stream().map(SpellBook.class::cast).toList();
        require(shelf.stream().map(SpellBook::spellId).toList().equals(
                MagicUi.view.entries().stream().map(SpellView.Entry::id).toList()), "Shelf differs from synced catalog");
        LOG.add("shelf " + gui.getGuiLeft() + " " + gui.getGuiTop() + " " + displayed);
    }

    private static final class Trace extends GuiGraphics {
        final List<String> rows = new ArrayList<>();
        final List<ResourceLocation> art = new ArrayList<>();
        Trace(Minecraft mc) { super(mc, mc.renderBuffers().bufferSource()); }

        @Override public int drawString(Font font, FormattedCharSequence chars, int x, int y, int color, boolean shadow) {
            var text = new StringBuilder();
            chars.accept((i, style, code) -> { text.appendCodePoint(code); return true; });
            rows.add(text.toString());
            return super.drawString(font, chars, x, y, color, shadow);
        }

        @Override public void blit(ResourceLocation texture, int x, int y, int w, int h,
                                   float u, float v, int sw, int sh, int tw, int th) {
            art.add(texture);
            super.blit(texture, x, y, w, h, u, v, sw, sh, tw, th);
        }
    }

    private static void inspect(Minecraft mc, SpellBook book, boolean right, boolean learned) {
        require(mc.screen instanceof PrimerScreen, "Book screen missing");
        var page = (PrimerScreen) mc.screen;
        var entry = MagicUi.view.find(book.spellId()).orElseThrow();
        var trace = new Trace(mc);
        page.render(trace, -1, -1, 0);
        trace.flush();
        var lines = trace.rows;
        LOG.add(page.width + " " + entry.id() + " " + lines);
        require(page.getTitle().equals(book.getDescription()) && entry.learned() == learned, "Wrong book or progress");
        boolean narrow = page.width < 390;
        require(page.children().size() == (narrow ? 2 : 0), "Unexpected learning or chapter controls");
        if (!narrow || !right) {
            require(lines.contains(Component.translatable(entry.name()).getString()), "Wrong name " + lines);
            require(lines.contains(MagicUi.text("mana", entry.mana()).getString()), "Wrong cost " + lines);
        }
        if (!narrow || right) {
            require(trace.art.contains(PaperScreen.spellArt(entry.id())), "Wrong illustration " + entry.id());
            require(lines.contains(MagicUi.text(learned ? "known" : "command_only").getString()), "Status " + lines);
            if (!learned) require(lines.contains("/mushoku spell learn @s")
                    && lines.contains(ResourceLocation.parse(entry.id()).getPath()), "Wrong command " + lines);
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (done) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            require(++ticks < 2400, "Timed out at " + phase + " book " + index);
            if (mc.getOverlay() != null || capture != null) return;
            if (phase == 0 && mc.screen instanceof TitleScreen title) {
                phase++;
                var settings = new LevelSettings("Textbooks", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("Textbooks", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
                return;
            }
            if (mc.level == null || mc.player == null || MagicUi.view == null || ClientMana.current().isEmpty()) return;
            mc.setWindowActive(true);
            var player = mc.player;
            switch (phase) {
                case 1 -> {
                    if (mc.screen != null || !player.onGround()) return;
                    require(player.isCreative() && ClientMana.current().get() == 10 && ClientMana.cap() == 10
                            && MagicUi.view.entries().stream().noneMatch(SpellView.Entry::learned), "Fresh player");
                    mc.setScreen(TOOLTIPS ? new TooltipCheck(mc)
                            : new CreativeModeInventoryScreen(player, mc.level.enabledFeatures(), false) {
                                // The third row now reaches the screen centre. A real cursor there
                                // opens a tooltip over later covers. Hover is tested separately.
                                @Override public void render(GuiGraphics g, int x, int y, float partial) {
                                    super.render(g, -1, -1, partial);
                                }
                            });
                }
                case 2 -> {
                    openShelf((CreativeModeInventoryScreen) mc.screen);
                    if (TOOLTIPS) {
                        phase = 16;
                        return;
                    }
                    capture = "creative";
                }
                case 3 -> {
                    mc.screen.onClose();
                    player.connection.sendCommand("gamemode survival @s");
                }
                case 4 -> {
                    if (player.isCreative() || mc.screen != null) return;
                    require(ClientMana.current().get() == 10 && ClientMana.cap() == 10, "Fresh HUD");
                    capture = "initial-mana";
                }
                case 5 -> {
                    var holder = ModItems.TEXTBOOKS.get(index);
                    player.connection.sendCommand("item replace entity @s weapon.mainhand with " + holder.getId());
                }
                case 6 -> {
                    if (!player.getMainHandItem().is(shelf.get(index))) return;
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                }
                case 7 -> {
                    if (mc.screen == null) return;
                    inspect(mc, shelf.get(index), false, false);
                    capture = "page-" + index;
                }
                case 8 -> {
                    if (++index < shelf.size()) {
                        mc.screen.onClose();
                        phase = 5;
                        return;
                    }
                    require(MagicUi.view.entries().stream().noneMatch(SpellView.Entry::learned), "Reading granted a spell");
                    mc.options.guiScale().set(3);
                    mc.resizeDisplay();
                }
                case 9 -> {
                    require(mc.screen.width < 390, "Expected narrow layout");
                    inspect(mc, shelf.getLast(), false, false);
                    capture = "narrow-left";
                }
                case 10 -> {
                    mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b -> b.active && b.getMessage().equals(MagicUi.text("next")))
                            .findFirst().orElseThrow().onPress();
                    inspect(mc, shelf.getLast(), true, false);
                    capture = "narrow-right";
                }
                case 11 -> player.connection.sendCommand("mushoku spell learn @s barrier_confinement_barrier");
                case 12 -> {
                    if (!MagicUi.view.selected().orElse("").equals(Spell.CONFINEMENT)) return;
                    inspect(mc, shelf.getLast(), true, true);
                    require(MagicUi.view.entries().stream().filter(SpellView.Entry::learned).count() == 1, "Extra grants");
                    capture = "narrow-granted";
                }
                case 13 -> {
                    mc.screen.onClose();
                    player.connection.sendCommand("mushoku mana max @s 100");
                    player.connection.sendCommand("mushoku mana fill @s");
                }
                case 14 -> {
                    if (ClientMana.current().get() != 100 || ClientMana.cap() != 100) return;
                    capture = "raised";
                }
                case 15 -> finish(mc, "PASS creative order, " + shelf.size() + " read-only books, narrow pages, command sync, 10/10 -> 100/100");
                case 16 -> {
                    if (index < shelf.size() * 2) {
                        var screen = (TooltipCheck) mc.screen;
                        if (index == shelf.size()) {
                            mc.getLanguageManager().setSelected("en_us");
                            mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
                            mc.options.guiScale().set(3);
                            mc.resizeDisplay();
                            require(screen.width == 320, "Expected 320 GUI pixels");
                        }
                        int slot = index++ % shelf.size();
                        capture = screen.pointAt(slot, shelf.get(slot));
                        return;
                    }
                    mc.screen.onClose();
                    player.connection.sendCommand("gamemode survival @s");
                    player.connection.sendCommand("item replace entity @s weapon.mainhand with " + ModItems.TEXTBOOKS.stream()
                            .filter(item -> item.get().spellId().equals(Spell.LIGHTNING)).findFirst().orElseThrow().getId());
                    player.connection.sendCommand("mushoku spell learn @s water_lightning");
                    player.connection.sendCommand("mushoku mastery set @s water all 365");
                    player.connection.sendCommand("mushoku mana max @s 100");
                    player.connection.sendCommand("mushoku mana fill @s");
                }
                case 17 -> {
                    if (player.isCreative() || !(player.getMainHandItem().getItem() instanceof SpellBook book)
                            || !book.spellId().equals(Spell.LIGHTNING)
                            || !MagicUi.view.find(Spell.LIGHTNING).orElseThrow().learned()
                            || MagicUi.view.practice(Spell.School.WATER).mastery().silent() != 365
                            || ClientMana.current().get() != 100) return;
                    capture = TooltipCheck.backpack(mc);
                }
                case 18 -> {
                    TooltipCheck.verify(REPORT);
                    finish(mc, "PASS " + shelf.size() + " creative hovers per language, narrow layout, survival and live stats");
                }
            }
            phase++;
        } catch (Throwable t) {
            t.printStackTrace();
            finish(mc, "FAIL phase=" + phase + " index=" + index + " " + t);
        }
    }
}
