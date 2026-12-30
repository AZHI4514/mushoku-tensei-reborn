package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.ChantText;
import com.azhi.mushoku.magic.core.ChantText.Beat;
import com.azhi.mushoku.magic.core.ChantText.Reading;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ChantOverlay {
    private static final ResourceLocation SCRIPT = ResourceLocation.withDefaultNamespace("alt");
    private static final List<Component> RUNES = IntStream.rangeClosed('a', 'z')
            .mapToObj(letter -> (Component) Component.literal(Character.toString(letter))
                    .withStyle(style -> style.withFont(SCRIPT))).toList();
    private static int drawn;

    private ChantOverlay() {}
    public static int groups() { return drawn; }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        drawn = 0;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean worldRunes = false;
        for (var player : mc.level.players()) {
            Reading reading = ClientChant.reading(player, partial);
            if (reading == null || player.isInvisibleTo(mc.player) || player.distanceToSqr(mc.player) > 48 * 48) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            var ink = new Ink(mc.font, new PoseStack(), buffers, reading,
                    ClientChant.isEarth(player), ClientChant.fireChant(player), ClientChant.healing(player));
            // Capture the line even off camera. Looking back must not move it to the caster's new position.
            var beat = reading.frame().current();
            var track = ClientChant.verses(player);
            var verse = track.current(beat.index(), () -> {
                // At two blocks forward the outer edge can be 1.97 blocks off-axis.
                // Fit it once to the caster's horizontal field of view, including 4:3 windows.
                float fit = player == mc.player ? Math.min(1, .90f / event.getProjectionMatrix().m00()) : 1;
                return ink.spawn(player, partial, beat, fit);
            });
            if (first && !FirstPersonCastEffects.localView()) continue;
            ink.verse(camera, verse, beat);
            if (reading.frame().fading() != null && track.previous() != null)
                ink.verse(camera, track.previous(), reading.frame().fading());
            if (!first) worldRunes |= ink.worldRunes(camera, player, partial);
        }
        if (drawn > 0 || worldRunes) buffers.endBatch();
    }

    private static boolean visible(Camera camera, Vec3 point) {
        var mc = Minecraft.getInstance();
        var eye = camera.getPosition();
        return point.subtract(eye).dot(new Vec3(camera.getLookVector())) > 0
                && mc.level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    public static void firstPerson(RenderGuiEvent.Post event) {
        if (!FirstPersonCastEffects.localView()) return;
        var mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var reading = ClientChant.reading(mc.player, partial);
        if (reading == null) return;
        var graphics = event.getGuiGraphics();
        var pose = graphics.pose();
        var ink = new Ink(mc.font, pose, graphics.bufferSource(), reading, ClientChant.isEarth(mc.player), ClientChant.fireChant(mc.player), ClientChant.healing(mc.player));
        float width = graphics.guiWidth(), height = graphics.guiHeight();
        var palm = FirstPersonCastingArms.cameraPalm(mc.player, partial);
        pose.pushPose();
        pose.translate(width * .5, height * .5, 0);
        for (int index = 0; index < ChantText.RUNE_COUNT; index++) {
            var rune = reading.rune(index);
            int side = index % 2 == 0 ? -1 : 1;
            double spread = .09 + .18 * rune.life() + .042 * Math.cos(rune.angle());
            double rise = .22 - .5 * rune.life() + .034 * Math.sin(rune.angle()) - .12 * reading.fade();
            pose.pushPose();
            pose.translate(side * (width * spread + height * .26 * palm.x), height * (rise - .25 * palm.y), 0);
            ink.rune(index, rune.angle(), rune.opacity() * .78);
            pose.popPose();
        }
        pose.popPose();
        graphics.flush();
    }

    /** Draw after the drifting runes. Keep the player's own timer in both camera modes. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void progress(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var frame = ClientChant.gauge(mc, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (frame == null) return;
        var graphics = event.getGuiGraphics();
        var pose = graphics.pose();
        String timer = frame.gauge().countdown(frame.elapsed());
        int width = mc.font.width(timer);
        var layout = ChantGauge.layout(graphics.guiHeight(), Math.max(mc.gui.leftHeight, mc.gui.rightHeight), width);
        pose.pushPose();
        pose.translate((graphics.guiWidth() - ChantGauge.WIDTH) / 2, layout.baseline(), 0);
        var matrix = pose.last().pose();
        var pixels = graphics.bufferSource().getBuffer(RenderType.gui());
        int ink = frame.gauge().paint((left, top, right, bottom, from, to) -> {
            pixels.addVertex(matrix, left, top, 0).setColor(from);
            pixels.addVertex(matrix, left, bottom, 0).setColor(to);
            pixels.addVertex(matrix, right, bottom, 0).setColor(to);
            pixels.addVertex(matrix, right, top, 0).setColor(from);
        }, frame.elapsed(), width, layout);
        graphics.flush();
        graphics.drawString(mc.font, timer, layout.timerX(), layout.timerY(), ink, false);
        pose.popPose();
    }

    private record Ink(Font font, PoseStack pose, MultiBufferSource buffers, Reading reading, boolean earth, boolean fire, boolean healing) {
        private int tint() { return healing ? 0xd3ff83 : fire ? 0xff7832 : earth ? 0xffb16a : reading.storm() ? 0xd6c6ff : 0x91f3ff; }

        void rune(int index, double angle, double alpha) {
            if (alpha < .04) return;
            float size = (float) (.57 + .6 * alpha);
            pose.mulPose(Axis.ZP.rotation((float) (.34 * Math.cos(angle))));
            pose.scale(size, size, size);
            Component glyph = RUNES.get((index * 7 + (reading.storm() ? 11 : 0)) % RUNES.size());
            int color = index % 4 == 0 ? ChantVerse.GOLD : tint();
            font.drawInBatch(glyph, -font.width(glyph) * .5f, -4, argb(color, alpha), true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }

        boolean worldRunes(Camera camera, Player player, float partial) {
            var center = player.getPosition(partial).add(0, player.getEyeHeight() * .91, 0);
            var delta = center.subtract(camera.getPosition());
            float scale = player.getScale();
            double distance = delta.length() / scale;
            if (distance >= 24 || !visible(camera, center)) return false;
            pose.translate(delta.x, delta.y, delta.z);
            pose.scale(scale, scale, scale);
            for (int index = 0; index < ChantText.RUNE_COUNT; index++) {
                var rune = reading.rune(index);
                double radius = .68 + .23 * rune.life() + .24 * reading.fade();
                pose.pushPose();
                pose.translate(radius * Math.cos(rune.angle()), 1.42 * rune.life() - .99 + .33 * reading.fade(),
                        radius * Math.sin(rune.angle()));
                pose.mulPose(camera.rotation());
                pose.scale(.015f, -.015f, .015f);
                rune(index, rune.angle(), rune.opacity() * CastingPose.smooth((24 - distance) / 6));
                pose.popPose();
            }
            return true;
        }

        ChantVerse spawn(Player player, float partial, Beat beat, float fit) {
            var lines = reading.text().lines();
            var line = lines.get(beat.index());
            double ticks = (line.end() - line.start()) * (double) ClientChant.duration(player) / lines.getLast().end();
            var right = Vec3.directionFromRotation(0, player.getViewYRot(partial) + 90);
            var forward = player.getViewVector(partial);
            float scale = player.getScale();
            var center = player.getEyePosition(partial).add(forward.scale(2 * scale))
                    .add(right.cross(forward).scale(.27 * scale));
            return ChantVerse.spawn(line, ticks, beat.side(), tint(), font::width,
                    new Vector(center.x, center.y, center.z), new Vector(right.x, right.y, right.z), scale * fit);
        }

        void verse(Camera camera, ChantVerse verse, Beat beat) {
            double alpha = beat.opacity() * reading.opacity();
            var origin = verse.origin();
            var point = new Vec3(origin.x(), origin.y(), origin.z());
            if (alpha < .04 || !visible(camera, point)) return;
            var delta = point.subtract(camera.getPosition());
            pose.pushPose();
            pose.translate(delta.x, delta.y, delta.z);
            pose.mulPose(camera.rotation());
            pose.scale(verse.scale(), -verse.scale(), verse.scale());
            for (var glyph : verse.glyphs()) {
                if (!verse.visible(glyph, beat.fraction())) continue;
                float y = glyph.y() + verse.offsetY(glyph, beat.fraction(), reading.age());
                pose.pushPose();
                pose.translate(glyph.x(), y, 0);
                pose.scale(glyph.size(), glyph.size(), glyph.size());
                font.drawInBatch(glyph.value(), 0, 0, argb(glyph.color(), alpha), true, pose.last().pose(),
                        buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            pose.popPose();
            drawn++;
        }

        private static int argb(int color, double alpha) { return (int) (alpha * 240) << 24 | color; }
    }
}
