package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.ChantText;
import com.azhi.mushoku.magic.core.ChantText.Beat;
import com.azhi.mushoku.magic.core.ChantText.Reading;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
    private static final int GOLD = 0xffdf9c;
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
        var eye = camera.getPosition();
        var forward = new Vec3(camera.getLookVector());
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var player : mc.level.players()) {
            if (player == camera.getEntity() && !camera.isDetached()) continue;
            Reading reading = ClientChant.reading(player, partial);
            if (reading == null || player.isInvisibleTo(mc.player) || player.distanceToSqr(mc.player) > 48 * 48) continue;
            var center = player.getPosition(partial).add(0, player.getEyeHeight() * .91, 0);
            var delta = center.subtract(eye);
            if (delta.dot(forward) <= 0) continue;
            if (mc.level.clip(new ClipContext(eye, center, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS) continue;
            var pose = new PoseStack();
            pose.translate(delta.x, delta.y, delta.z);
            float scale = player.getScale();
            pose.scale(scale, scale, scale);
            var ink = new Ink(mc.font, pose, buffers, reading, ClientChant.isEarth(player), ClientChant.burningPlace(player));
            double distance = delta.length() / scale;
            if (distance < 24) {
                for (int index = 0; index < ChantText.RUNE_COUNT; index++) {
                    var rune = reading.rune(index);
                    double radius = .68 + .23 * rune.life() + .24 * reading.fade();
                    pose.pushPose();
                    pose.translate(radius * Math.cos(rune.angle()), 1.42 * rune.life() - .99 + .33 * reading.fade(),
                            radius * Math.sin(rune.angle()));
                    pose.mulPose(camera.rotation());
                    pose.scale(.015f, -.015f, .015f);
                    ink.rune(index, rune.angle(), rune.opacity() * CastingPose.smooth((24 - distance) / 6));
                    pose.popPose();
                }
            }
            pose.mulPose(camera.rotation());
            float size = (float) Math.clamp(.013 + (distance - 4) * .0015, .011, .038);
            pose.scale(size, -size, size);
            ink.verses(.72f / size, 0, 142);
        }
        if (drawn > 0) buffers.endBatch();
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
        var ink = new Ink(mc.font, pose, graphics.bufferSource(), reading, ClientChant.isEarth(mc.player), ClientChant.burningPlace(mc.player));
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
        ink.verses(width * .112f, -height * .087f, Math.min(158, width * .32f));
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

    private record Ink(Font font, PoseStack pose, MultiBufferSource buffers, Reading reading, boolean earth, boolean fire) {
        private int tint() { return fire ? 0xff7832 : earth ? 0xffb16a : reading.storm() ? 0xd6c6ff : 0x91f3ff; }

        void rune(int index, double angle, double alpha) {
            if (alpha < .04) return;
            float size = (float) (.57 + .6 * alpha);
            pose.mulPose(Axis.ZP.rotation((float) (.34 * Math.cos(angle))));
            pose.scale(size, size, size);
            Component glyph = RUNES.get((index * 7 + (reading.storm() ? 11 : 0)) % RUNES.size());
            int color = index % 4 == 0 ? GOLD : tint();
            font.drawInBatch(glyph, -font.width(glyph) * .5f, -4, argb(color, alpha), true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }

        void verses(float margin, float baseline, float limit) {
            verse(reading.frame().current(), margin, baseline, limit);
            if (reading.frame().fading() != null) verse(reading.frame().fading(), margin, baseline, limit);
        }

        private void verse(Beat beat, float margin, float baseline, float limit) {
            var line = reading.text().lines().get(beat.index());
            String lead = line.lead().isBlank() ? "" : line.lead() + " ";
            String tail = line.tail().isBlank() ? "" : " " + line.tail();
            float english = font.width(lead) + font.width(line.stress()) + font.width(tail);
            float chinese = font.width(line.zh()) * 1.42f;
            float width = Math.max(english, chinese + 26);
            float scale = Math.min(1.10f, limit / width);
            double drift = beat.fraction() + reading.fade() * .55;
            double center = beat.side() * (margin + width * scale * .5 + 9 * drift);
            pose.pushPose();
            pose.translate(center, baseline - 22 * drift + 2 * Math.sin(reading.age() * .12), 0);
            pose.scale(scale, scale, scale);
            float start = -english * .5f;
            double accent = lead.isEmpty() ? 0 : .18;
            words(beat, lead, start, 0, 0xe1edff);
            words(beat, line.stress(), start + font.width(lead), accent, GOLD);
            words(beat, tail, start + font.width(lead) + font.width(line.stress()), accent + .17, 0xe1edff);
            float reveal = beat.reveal(accent, .16);
            text(line.zh(), -chinese * .5f, -10, 1.42f, reveal, 0xfff4d6);
            float ornament = chinese * .5f + 6 + reveal * 2;
            text("◇", -ornament - font.width("◇"), -8, 1, reveal, tint());
            text("◇", ornament, -8, 1, reveal, tint());
            pose.popPose();
            drawn++;
        }

        private void words(Beat beat, String phrase, float start, double delay, int color) {
            if (phrase.isBlank()) return;
            String[] words = phrase.strip().split(" ");
            float cursor = start + (phrase.startsWith(" ") ? font.width(" ") : 0);
            for (int index = 0; index < words.length; index++) {
                float reveal = beat.reveal(delay + .15 * index / words.length, .1);
                float wave = (float) Math.sin(reading.age() * .16 + cursor * .065);
                text(words[index], cursor, 6 + wave, 1, reveal, color);
                cursor += font.width(words[index]) + font.width(" ");
            }
        }

        private void text(String value, float left, float top, float size, double reveal, int color) {
            double alpha = reveal * reading.opacity();
            if (alpha < .04) return;
            pose.pushPose();
            pose.translate(left * (1 + .09 * reading.fade()), top + 4 * (1 - reveal), 0);
            pose.scale(size, size, size);
            font.drawInBatch(value, 0, 0, argb(color, alpha), true, pose.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }

        private static int argb(int color, double alpha) { return (int) (alpha * 240) << 24 | color; }
    }
}
