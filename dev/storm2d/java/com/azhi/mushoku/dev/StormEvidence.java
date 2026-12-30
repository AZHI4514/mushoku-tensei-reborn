package com.azhi.mushoku.dev;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.ClientStorm;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.azhi.mushoku.magic.runtime.StormStrikes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33;

/** Dev-only observations of genuine client frames. Missed ages never get a substitute image. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StormEvidence {
    private static final Path OUT = Path.of(System.getProperty("mushoku.storm2c.out", "capture"));
    private static final boolean RECORD = Boolean.getBoolean("mushoku.storm2d.record");
    private static final Set<Integer> STILLS = Set.of(0, 1, 5, 60, 80, 100, 120, 200, 250, 300, 375, 399, 520, 545, 560, 561, 562, 565, 570, 675, 700, 959, 960, 980, 1199, 1200, 1280);
    private static int clearEnd = StormParams.DEFAULT.clearEnd();
    private static long lastTick = -1, lastFrame, activated = -1, cancelled = -1;
    private static String id = "empty";
    private static final ArrayDeque<Sample> gpu = new ArrayDeque<>();
    private record Sample(int start, int end, String frame) {}
    private static int start;
    private static boolean captureImpact;

    private static void log(String line) {
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve(Minecraft.getInstance().getUser().getName()+"-frames.log"), line + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    @SubscribeEvent public static void strikes(StormStrikes.Received e) {
        log("HITS " + e.batch);
        if (e.batch.strikes().stream().anyMatch(strike -> strike.index() == 0)) captureImpact = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void before(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || !GL.getCapabilities().OpenGL33) return;
        while (!gpu.isEmpty() && GL33.glGetQueryObjecti(gpu.getFirst().end, GL33.GL_QUERY_RESULT_AVAILABLE) != 0) {
            var q = gpu.removeFirst();
            long elapsed = GL33.glGetQueryObjectui64(q.end, GL33.GL_QUERY_RESULT) - GL33.glGetQueryObjectui64(q.start, GL33.GL_QUERY_RESULT);
            if (q.frame != null) log("GPU " + q.frame + " ms=" + elapsed / 1e6);
            GL33.glDeleteQueries(q.start);
            GL33.glDeleteQueries(q.end);
        }
        start = GL33.glGenQueries();
        GL33.glQueryCounter(start, GL33.GL_TIMESTAMP);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void after(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || start == 0) return;
        int end = GL33.glGenQueries();
        GL33.glQueryCounter(end, GL33.GL_TIMESTAMP);
        var level = Minecraft.getInstance().level;
        var storm = newest();
        String frame = storm == null ? "empty" : phase(storm, level.getGameTime());
        gpu.addLast(new Sample(start, end, frame));
        start = 0;
    }

    private static CumulonimbusEntity newest() {
        CumulonimbusEntity newest = null;
        for (var e : Minecraft.getInstance().level.entitiesForRendering())
            if (e instanceof CumulonimbusEntity storm && storm.plan() != null && (newest == null || storm.born() > newest.born())) newest = storm;
        return newest;
    }

    private static String phase(CumulonimbusEntity storm, long now) {
        return storm.active() ? "S" + storm.ageTicks() : storm.cancelled() ? "X" + (now - storm.cancelledAt()) : "C" + (now - storm.born());
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = mc.level.getGameTime();
        long frame = System.nanoTime();
        double interval = (frame - lastFrame) / 1e6;
        lastFrame = frame;
        if (now == lastTick && !captureImpact) return;
        lastTick = now;
        var s = newest();
        String phase;
        if (s != null) {
            id = s.getUUID().toString().substring(0, 8);
            clearEnd = s.plan().params().clearEnd();
            activated = s.active() ? now - s.ageTicks() : -1;
            cancelled = s.cancelled() ? s.cancelledAt() : -1;
            phase = phase(s, now);
        } else if (activated >= 0) phase = "S" + (now - activated);
        else if (cancelled >= 0) phase = "X" + (now - cancelled);
        else return;
        int age = Integer.parseInt(phase.substring(1));
        var camera = mc.gameRenderer.getMainCamera();
        log("FRAME " + id + " " + phase + " dt=" + interval + " " + (s == null ? "absent" : s.position() + " " + s.cloud(0) + " seed=" + s.seed()
                + " pairedHits=" + s.strikes().size()) + " camera=" + camera.getPosition() + " yaw=" + camera.getYRot() + " pitch=" + camera.getXRot()
                + " " + ClientStorm.metrics());
        boolean sequence = mc.getUser().getName().equals("StormB") && (phase.startsWith("C") && age % 8 == 0
                || phase.startsWith("X") && age <= 120 && age % 4 == 0 || phase.startsWith("S") && age < clearEnd && age % 10 == 0);
        boolean recording = RECORD && switch (phase.charAt(0)) {
            case 'C' -> true;
            case 'X' -> age < 120;
            default -> age < clearEnd;
        };
        if (!sequence && !STILLS.contains(age) && !captureImpact && !recording) return;
        var path = OUT.resolve(mc.getUser().getName()+"-"+id+"-"+phase+(captureImpact ? "-received" : "")+".png");
        captureImpact = false;
        var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        Util.ioPool().execute(() -> {
            try (image) { image.writeToFile(path.toFile()); }
            catch (IOException ex) { throw new IllegalStateException(ex); }
        });
    }
}
