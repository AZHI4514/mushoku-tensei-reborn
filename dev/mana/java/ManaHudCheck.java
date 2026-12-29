package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** Real HUD in a fresh survival world. No calls to the HUD renderer or its layout helpers. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ManaHudCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.mana.report"));
    private record Shot(String name, int scale, int mana, int cap, int reserved) {}
    private static final List<Shot> SHOTS = List.of(
            new Shot("full", 2, 100, 100, 0),
            new Shot("fireball", 2, 97, 100, 0),
            new Shot("partial", 2, 65, 100, 0),
            new Shot("empty", 2, 0, 100, 0),
            new Shot("last", 2, 1, 9999, 0),
            new Shot("almost", 2, 9998, 9999, 0),
            new Shot("compact", 3, 4321, 9999, 0),
            new Shot("attack", 3, 76, 100, 24),
            new Shot("offhand", 3, 9999, 9999, 29),
            new Shot("hidden", 3, 9999, 9999, 29),
            new Shot("spectator", 3, 9999, 9999, 29));
    private static final List<String> samples = new ArrayList<>();
    private static boolean started, done, failed;
    private static int ticks, index, age;
    private static final InputConstants.Key R = InputConstants.getKey("key.keyboard.r");

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 1800) {
            finish(mc, "FAIL timeout at " + SHOTS.get(index).name + " mana=" + ClientMana.current());
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Mana", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Mana", settings, new WorldOptions(7961L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.player == null || mc.screen != null || mc.getOverlay() != null || !mc.player.onGround()
                && !mc.player.isSpectator()) return;
        mc.setWindowActive(true);
        var shot = SHOTS.get(index);
        if (++age == 1) prepare(mc, shot);
        if (shot.name.equals("attack")) mc.player.resetAttackStrengthTicker();
        if (shot.name.equals("fireball") && age == 22) KeyMapping.set(R, false);
    }

    private static void prepare(Minecraft mc, Shot shot) {
        if (mc.options.guiScale().get() != shot.scale) {
            mc.options.guiScale().set(shot.scale);
            mc.resizeDisplay();
        }
        mc.options.hideGui = shot.name.equals("hidden");
        if (shot.name.equals("fireball")) {
            KeyMapping.set(R, true);
            KeyMapping.click(R);
            return; // 97 must come from casting, never from the test setter.
        }
        if (shot.name.equals("attack")) mc.options.attackIndicator().set(AttackIndicatorStatus.HOTBAR);
        if (shot.name.equals("offhand")) mc.options.mainHand().set(HumanoidArm.LEFT);
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var catalog = SpellData.catalog();
            if (shot.name.equals("full")) {
                p.serverLevel().setDayTime(11500);
                p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, -5);
                p.getInventory().setItem(1, new ItemStack(ModItems.WATER_BOOK.get()));
                p.getInventory().setItem(2, new ItemStack(ModItems.FIRE_BOOK.get()));
                p.getInventory().setItem(3, new ItemStack(ModItems.EARTH_BOOK.get()));
                p.getInventory().setItem(7, new ItemStack(Items.BREAD, 8));
                p.getInventory().setItem(8, new ItemStack(Items.TORCH, 16));
                var progress = PlayerSpells.current(p).withMastery(Spell.School.FIRE, new ChantMastery(20, 20, 20));
                for (var spell : List.of(Spell.FIREBALL, Spell.WATER, Spell.FORTRESS, Spell.LIGHTNING))
                    progress = progress.grant(catalog.find(spell), catalog).setSlot(spell, true, catalog);
                p.setData(PlayerSpells.KNOWN, progress.select(Spell.FIREBALL, catalog));
                PlayerSpells.sync(p);
            } else if (shot.name.equals("offhand")) {
                p.setMainArm(HumanoidArm.LEFT);
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).select(Spell.FORTRESS, catalog));
                PlayerSpells.sync(p);
            } else if (shot.name.equals("spectator")) {
                p.setGameMode(GameType.SPECTATOR);
            }
            PlayerMana.setCap(p, shot.cap);
            PlayerMana.set(p, shot.mana);
        });
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (done || age < 8 || index == 0 && age < 45) return;
        var mc = Minecraft.getInstance();
        var shot = SHOTS.get(index);
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null
                || ClientMana.current().orElse(-1) != shot.mana || ClientMana.cap() != shot.cap
                || shot.name.equals("fireball") && age < 25
                || shot.name.equals("spectator") != mc.player.isSpectator()
                || shot.reserved == 29 && (mc.player.getMainArm() != HumanoidArm.LEFT
                    || mc.player.getOffhandItem().isEmpty() || !MagicUi.fortressSelected())) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(shot.name + ".png"));
            String result = inspect(shot, image);
            samples.add(shot.name + " " + shot.mana + "/" + shot.cap + " " + result);
            failed |= result.startsWith("FAIL");
        }
        age = 0;
        if (++index == SHOTS.size()) finish(mc, (failed ? "FAIL " : "PASS ") + samples.size() + " mana captures");
    }

    private static int rgb(NativeImage image, int scale, int x, int y) {
        int abgr = image.getPixelRGBA(x * scale + scale / 2, y * scale + scale / 2);
        return Integer.reverseBytes(abgr) >>> 8;
    }

    // The font shader modulates the ink by a few RGB levels. The atlas uses an unlit blit.
    private static boolean ink(int pixel, int target) {
        return Math.abs((pixel >> 16) - (target >> 16)) <= 4
                && Math.abs((pixel >> 8 & 255) - (target >> 8 & 255)) <= 4
                && Math.abs((pixel & 255) - (target & 255)) <= 4;
    }

    // Match the actual shapes and order of the vanilla digits, including the slash.
    private static boolean read(NativeImage image, Shot shot, NativeImage font, int start, int y, String text, int color) {
        int x = start;
        while (x < image.getWidth() / shot.scale - 2) {
            boolean found = false;
            for (int row = 0; row < 7; row++) found |= ink(rgb(image, shot.scale, x, y + row), color);
            if (found) break;
            x++;
        }
        if (x + text.length() * 6 - 1 > image.getWidth() / shot.scale) return false;
        for (int i = 0; i < text.length(); i++) {
            int c = text.charAt(i);
            for (int row = 0; row < 7; row++) for (int col = 0; col < 5; col++) {
                boolean glyph = (font.getPixelRGBA(c % 16 * 8 + col, c / 16 * 8 + row) >>> 24) != 0;
                if (glyph != ink(rgb(image, shot.scale, x + i * 6 + col, y + row), color)) return false;
            }
        }
        return true;
    }

    private static String inspect(Shot s, NativeImage image) throws Exception {
        if (image.getWidth() != 960 || image.getHeight() != 720) return "FAIL unexpected window size";
        int w = 960 / s.scale, bottom = 720 / s.scale, left = w / 2 + 94 + s.reserved;
        int width = Math.min(85, w - left - 2);
        boolean hidden = s.name.equals("hidden") || s.name.equals("spectator");
        boolean wide = s.scale == 2, split = s.reserved != 0;
        int top = bottom - (wide ? 22 : split ? 34 : 24);
        int stars = 0, gold = 0, mode = 0;
        for (int y = top - 13; y < bottom; y++) for (int x = left; x < left + width; x++) {
            int c = rgb(image, s.scale, x, y);
            if (y < top && ink(c, 0xffd677)) mode++;
            if (x < left + (wide ? 21 : 13) && y >= bottom - (wide ? 21 : 13)) {
                if (c == 0xf4fffa) stars++;
                if (c == 0xffda89 || c == 0xcea264) gold++;
            }
        }
        if (hidden) return stars + gold + mode == 0 ? "hidden" : "FAIL HUD visible";
        if (stars < 4 || gold < 8) return "FAIL missing crystal star or gold bezel at x=" + left;
        if (s.name.equals("offhand") && mode < 8) return "FAIL missing fortress mode";
        var ascii = ResourceLocation.withDefaultNamespace("textures/font/ascii.png");
        try (var in = Minecraft.getInstance().getResourceManager().open(ascii); var font = NativeImage.read(in)) {
            int textLeft = left + (wide ? 21 : 3);
            if (!read(image, s, font, textLeft, top + 3, Integer.toString(s.mana), 0xfff6d4)
                    || !split && !read(image, s, font, textLeft, top + 3, "/", 0xffd677)
                    || !read(image, s, font, textLeft, top + (split ? 13 : 3),
                        (split ? "/" : "") + s.cap, 0xb7dcfb)) return "FAIL unreadable mana digits";
        }
        int start = left + (wide ? 19 : 13), length = left + width - 7 - start;
        int expected = s.mana == 0 ? 0 : s.mana == s.cap ? length
                : Math.clamp(Math.round((double) length * s.mana / s.cap), 1, length - 1);
        for (int x = 0; x < length; x++) {
            int light = rgb(image, s.scale, start + x, bottom - 8);
            int base = rgb(image, s.scale, start + x, bottom - 4);
            boolean lit = (light & 255) > 220 && (base & 255) > 110 && (light >> 8 & 255) > (base >> 8 & 255);
            if (lit != (x < expected)) return "FAIL blue fill at " + x + ", expected " + expected + "/" + length;
        }
        return "star=" + stars + " gold=" + gold + " digits=OK mode=" + mode
                + " blue=" + expected + "/" + length;
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.writeString(REPORT, result + "\n" + String.join("\n", samples));
        mc.stop();
    }
}
