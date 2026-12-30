package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Disposable world. Use key mappings, the actual server handler, packets and rendered framebuffer. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HealingCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.healing.report"));
    private static final InputConstants.Key R = InputConstants.getKey("key.keyboard.r");
    private static final InputConstants.Key ALT = InputConstants.getKey("key.keyboard.left.alt");
    private static final List<String> trace = new ArrayList<>();
    private static final Set<String> captured = new HashSet<>();
    private static boolean started, done;
    private static int age, ticks, hits, cancelled, completed, step;
    private static volatile String failure, success;
    private static String shot;
    private static BlockPos base, root;
    private static Pig pig;
    private static int treeSize;

    @SubscribeEvent public static void bloom(HealingBloom.Received event) {
        hits++;
        trace.add("bloom " + event.bloom.target() + " " + event.bloom.centre());
    }

    @SubscribeEvent public static void state(ChantPackets.StateReceived event) {
        var s = event.state;
        if (!s.spell().toString().equals(Spell.HEALING)) return;
        if (s.phase() == ChantPackets.Phase.INTERRUPTED) cancelled++;
        if (s.phase() == ChantPackets.Phase.COMPLETED) completed++;
        trace.add(ticks + " " + s.phase() + " " + s.remainingTicks() + "/" + s.totalTicks());
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> task) {
        var s = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        s.execute(() -> {
            try { task.accept(s.getPlayerList().getPlayer(id)); }
            catch (Throwable t) { failure = t.toString(); }
        });
    }

    private static void setup(ServerPlayer p) {
        var level = p.serverLevel();
        level.setDayTime(12200);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        base = p.blockPosition();
        for (var pos : BlockPos.betweenClosed(base.offset(-9, -1, -8), base.offset(9, -1, 13)))
            level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
        p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 8);
        p.setHealth(9);
        PlayerMana.setCap(p, 20);
        PlayerMana.fill(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEALING));
        PlayerSpells.editBar(p, net.minecraft.resources.ResourceLocation.parse(Spell.HEALING), true);
        for (var pos : List.of(base.offset(-5, 0, 8), base.offset(6, 0, 9), base.offset(8, 0, 4))) plant(p, pos);
    }

    private static void plant(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        level.setBlockAndUpdate(pos, Blocks.OAK_SAPLING.defaultBlockState());
        if (!TreeGrower.OAK.growTree(level, level.getChunkSource().getGenerator(), pos,
                level.getBlockState(pos), RandomSource.create(47))) throw new AssertionError("No oak at " + pos);
    }

    private static void animal(ServerPlayer p) {
        if (p.getHealth() != 15) throw new AssertionError("Self " + p.getHealth());
        pig = EntityType.PIG.create(p.serverLevel());
        pig.setNoAi(true);
        pig.moveTo(base.getX() + .5, base.getY(), base.getZ() + 3.5, 180, 0);
        pig.setHealth(2);
        p.serverLevel().addFreshEntity(pig);
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 21);
    }

    private static void fell(ServerPlayer p) {
        if (pig.getHealth() != 8) throw new AssertionError("Pig " + pig.getHealth());
        pig.discard();
        root = base.south(4);
        plant(p, root);
        if (!p.gameMode.destroyBlock(root)) throw new AssertionError("Cannot chop");
        var states = TreeHistory.get(p.serverLevel(), root);
        if (states == null || states.size() < 30) throw new AssertionError("Missing tree origin");
        treeSize = states.size();
        states.forEach((pos, state) -> {
            if (state.is(BlockTags.LOGS)) p.gameMode.destroyBlock(pos);
            else p.serverLevel().removeBlock(pos, false);
        });
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 22);
    }

    private static void press() { KeyMapping.set(R, true); KeyMapping.click(R); }
    private static void next() { step++; age = 0; }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (done || Boolean.getBoolean("mushoku.healing.forest")) return;
        var mc = Minecraft.getInstance();
        if (failure != null || ++ticks > 2100) {
            finish(mc, "FAIL " + failure + " step " + step + " age " + age + " mana " + ClientMana.current());
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Healing", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Healing", settings, new WorldOptions(7961L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.player == null || mc.screen != null || mc.getOverlay() != null || shot != null) return;
        mc.setWindowActive(true);
        int mana = ClientMana.current().orElse(-1);
        var p = mc.player;
        age++;
        switch (step) {
            case 0 -> {
                if (!p.onGround() || age < 25) return;
                server(mc, HealingCheck::setup);
                next();
            }
            case 1 -> {
                if (mana != 20 || !Spell.HEALING.equals(MagicUi.selectedSpell()) || age < 32) return;
                shot = "self";
                next();
            }
            case 2 -> {
                if (age == 1) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                if (age == 6) press();
                if (age == 62) shot = "third";
                if (age == 70) KeyMapping.set(R, false);
                if (age > 91 && cancelled == 1 && hits == 0 && mana == 20) {
                    shot = "cancelled";
                    next();
                }
            }
            case 3, 5, 7 -> {
                int index = (step - 1) / 2;
                String name = List.of("self", "other", "tree").get(index - 1);
                if (age == 1) mc.options.setCameraType(CameraType.FIRST_PERSON);
                if (age == 9) press();
                if (age == 32) KeyMapping.click(ALT); // Locked during the chant.
                if (age == 81 && ClientChant.progress(p, 0) > 0) shot = name + "-palm";
                if (hits == index && completed == index && mana == 20 - index * 4) {
                    KeyMapping.set(R, false);
                    next();
                }
            }
            case 4, 6, 8 -> {
                String name = List.of("self", "other", "tree").get(step / 2 - 2);
                if (age == 4) shot = name + "-flash";
                if (age == 13) shot = name + "-stars";
                if (age == 34) shot = name + "-after";
                if (age == 40) {
                    if (step == 8) {
                        server(mc, caster -> {
                            if (!caster.level().getBlockState(root).is(Blocks.OAK_LOG)
                                    || TreeHistory.get(caster.serverLevel(), root) != null
                                    || PlayerSpells.current(caster).practice(Spell.School.HEALING) != 3)
                                throw new AssertionError("Tree or practice missing");
                            success = "self 9→15, pig 2→8, oak " + treeSize + " blocks, mana 20→16→12→8";
                        });
                        next();
                        return;
                    }
                    KeyMapping.click(ALT);
                    if (step == 4) server(mc, HealingCheck::animal);
                    else server(mc, HealingCheck::fell);
                }
                if (age == 68) {
                    shot = step == 4 ? "other" : "tree";
                    next();
                }
            }
            case 9 -> {
                if (age == 1) shot = "labels";
                if (age == 2) { mc.options.guiScale().set(3); mc.resizeDisplay(); }
                if (age == 6) shot = "labels-compact";
                if (age == 8) shot = "tree-compact";
                if (age == 10) KeyMapping.click(ALT);
                if (age == 16) shot = "self-compact";
                if (age == 18) KeyMapping.click(ALT);
                if (age == 25) shot = "other-compact";
                if (age > 28 && success != null) finish(mc, (hits == 3 && cancelled == 1 && captured.size() == 22
                        ? "PASS " : "FAIL ") + success + " captures=" + captured.size());
            }
        }
    }

    /** Reference frames for verify.py use the active font, independent of the HUD and language keys. */
    @SubscribeEvent public static void labels(RenderGuiEvent.Post event) {
        if (shot == null || !shot.startsWith("labels")) return;
        var g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        g.fill(0, 0, 64, 48, 0xff1a223c);
        int y = 8;
        for (String label : List.of("自己", "他人", "植物")) {
            g.drawString(font, label, 32 - font.width(label) / 2, y, 0xffffd677, false);
            y += 12;
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (done || shot == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(shot + ".png"));
        }
        trace.add(ticks + " " + shot + " mana " + ClientMana.current().orElse(-1) + " hits " + hits);
        captured.add(shot);
        shot = null;
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        KeyMapping.set(R, false);
        Files.writeString(REPORT, result + "\n" + String.join("\n", trace));
        mc.stop();
    }
}
