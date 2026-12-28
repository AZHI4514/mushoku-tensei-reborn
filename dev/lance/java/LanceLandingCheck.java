package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.ClientFortress;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Replay the early completion packet before vanilla has delivered the final blocks. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class LanceLandingCheck {
    private static boolean started, done;
    private static int ticks;

    private static EarthRise rise;
    private static double before;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 1800) {
            finish(mc, "FAIL no grounded player in test world");
        } else if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Lift", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Lift", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
        } else if (started && mc.screen == null && mc.getOverlay() == null && mc.level != null
                && mc.player != null && mc.player.onGround()) {
            var base = mc.player.blockPosition();
            rise = new EarthRise(mc.level.dimension().location(), UUID.randomUUID(), base,
                    Direction.EAST, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS,
                    mc.level.getGameTime() - 17, 20, ChantPackets.Phase.CHANTING);
            ClientFortress.receive(new EarthRise.Received(rise));
            before = mc.player.getY() - base.getY();
            mc.player.setPos(mc.player.getX(), mc.player.getY() - .32, mc.player.getZ());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void check(ClientTickEvent.Pre event) throws Exception {
        if (done || rise == null) return;
        var mc = Minecraft.getInstance();
        var base = rise.origin();
        double moving = mc.player.getY() - base.getY();
        ClientFortress.receive(new EarthRise.Received(rise.stage(ChantPackets.Phase.COMPLETED)));
        double after = mc.player.getY() - base.getY();
        // Reproduce a late position sample just inside the top block, while
        // the client clock is still on tick 17. Support must not rewind.
        mc.player.setPos(mc.player.getX(), base.getY() + 3.87, mc.player.getZ());
        ClientFortress.tick(new ClientTickEvent.Post());
        double corrected = mc.player.getY() - base.getY();
        var top = new AABB(base.above(3)).deflate(.45).move(0, .45, 0);
        boolean solid = mc.level.getBlockCollisions(null, top).iterator().hasNext();
        var centre = rise.columns().stream().filter(c -> c.x() == 0 && c.z() == 0).findFirst().orElseThrow();
        double expected = rise.lift(centre, rise.progress(17));
        boolean pass = before > 3 && before < 4 && Math.abs(before - expected) < 1e-6
                && Math.abs(moving - before) < 1e-6
                && Math.abs(after - 4) < 1e-6 && solid && Math.abs(corrected - 4) < 1e-6;
        finish(mc, (pass ? "PASS " : "FAIL ") + "Lance tick 17 to completion: feet="
                + before + " -> " + after + ", expected 4 with solid top, solid=" + solid
                + ", late feet=3.87 -> " + corrected + ", moving=" + moving);
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.writeString(Path.of(System.getProperty("mushoku.lance.report")), result);
        mc.stop();
    }
}
