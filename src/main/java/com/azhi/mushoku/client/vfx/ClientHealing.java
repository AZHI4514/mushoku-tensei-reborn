package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Healing;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.HealingBloom;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A soft chartreuse palm, an ivory flash, then points of light drifting up the healed surface. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientHealing extends RenderType {
    private record Bloom(HealingBloom hit, long start, int count) {}
    private static final List<Bloom> BLOOMS = new ArrayList<>();
    private static ShaderInstance shader;
    private static final RenderType LIGHT = create("healing", DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS, 16384, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private ClientHealing() {
        super("healing_unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 0,
                false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "healing"),
                DefaultVertexFormat.POSITION_TEX_COLOR), instance -> shader = instance);
    }

    static int live() { return BLOOMS.stream().mapToInt(Bloom::count).sum(); }

    @SubscribeEvent public static void receive(HealingBloom.Received event) {
        var level = Minecraft.getInstance().level;
        var hit = event.bloom;
        if (level == null || !level.dimension().location().equals(hit.dimension())) return;
        long now = level.getGameTime();
        if (now - hit.tick() >= Healing.BLOOM) return;
        BLOOMS.add(new Bloom(hit, Math.min(now, hit.tick()), hit.fullHeal() ? 0 : ClientWater.budget(28, true)));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) BLOOMS.removeIf(b -> level.getGameTime() - b.start >= Healing.BLOOM);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BLOOMS.clear();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (shader == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        Brush brush = null;
        for (var player : mc.level.players()) {
            if (!ClientChant.healing(player) || player.isSpectator() || player.isInvisibleTo(mc.player)) continue;
            double p = ClientChant.progress(player, partial);
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (p <= 0 || first && !FirstPersonCastEffects.localView()) continue;
            if (brush == null) brush = new Brush(buffers.getBuffer(LIGHT), new Vec3(camera.getLeftVector()), new Vec3(camera.getUpVector()));
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            var centre = hand.subtract(eye).add(player.getViewVector(partial).scale(first ? .06 : .1));
            double age = p * ClientChant.duration(player);
            if (ClientChant.exHealing(player)) brush.radiance(centre, first ? .21 : .48, smooth(p * 5), age);
            else brush.gather(centre, p, age, first ? .17 : .42);
        }
        for (var bloom : BLOOMS) {
            double age = mc.level.getGameTime() - bloom.start + partial;
            if (age < 0 || age >= Healing.BLOOM) continue;
            var hit = bloom.hit;
            var target = hit.target() < 0 ? null : mc.level.getEntity(hit.target());
            boolean first = target == mc.player && !camera.isDetached();
            Vec3 centre;
            if (first) {
                centre = FirstPersonCastEffects.projectedWorldPalm(event, partial).subtract(eye);
            } else if (target != null) {
                centre = target.getPosition(partial).add(0, target.getBbHeight() * .55, 0).subtract(eye);
                var towards = centre.normalize();
                double front = target.getBbWidth() * .48;
                if (hit.fullHeal()) {
                    // Snouts extend past the collision box. Keep the glow on the visible surface,
                    // including steep views, without moving it through a nearby camera.
                    double surface = .9 * target.getBbWidth() * towards.horizontalDistance()
                            + .55 * target.getBbHeight() * Math.abs(towards.y);
                    front = Math.min(surface, centre.length() * .65);
                }
                centre = centre.subtract(towards.scale(front));
            } else {
                centre = hit.centre().subtract(eye);
                if (hit.target() < 0) centre = centre.add(0, .32, 0).subtract(centre.normalize().scale(.7));
            }
            if (brush == null) brush = new Brush(buffers.getBuffer(LIGHT), new Vec3(camera.getLeftVector()), new Vec3(camera.getUpVector()));
            if (hit.fullHeal()) {
                // Hold the light against the patient, then let it fall away in place.
                double size = first ? .28 : target == null ? .9 : Math.clamp(target.getBbHeight() * .64, .72, 1.35);
                if (!first) size = Math.min(size, centre.length() * .42);
                double fade = 1 - smooth((age - 5) / (Healing.BLOOM - 5));
                brush.radiance(centre, size * (1.12 - .24 * smooth(age / Healing.BLOOM)), fade, age);
            } else {
                brush.release(centre, age, first ? .23 : hit.target() < 0 ? 1.4 : .89, bloom.count);
            }
        }
        if (brush != null) buffers.endBatch(LIGHT);
    }

    private record Brush(VertexConsumer out, Vec3 left, Vec3 up) {
        // X-Healing's steady yellow-green contact light. No travelling particles or screen flash.
        void radiance(Vec3 centre, double size, double gain, double age) {
            double r = size * (.98 + .02 * Math.cos(age * .3));
            spot(centre, 1.5 * r, 0x9ae765, .76 * gain, 6);
            spot(centre, r, 0xc2ee88, .94 * gain, 6);
            spot(centre.add(up.scale(.08 * r)), .57 * r, 0xe3ffac, .82 * gain, 6);
        }

        void gather(Vec3 centre, double p, double age, double size) {
            double gain = smooth(p * 5);
            double breath = .94 + .06 * Math.sin(age * .36);
            double r = size * (.45 + .55 * smooth(p)) * breath;
            spot(centre, 1.65 * r, 0xbafa67, gain * .72, 0);
            spot(centre, r, 0xfff38b, gain * .92, 0);
            for (int i = 0; i < 7; i++) {
                double cycle = (i / 7.0 + age * .032) % 1;
                double a = i * 2.4 + cycle * 1.8;
                var orbit = new Vec3(Math.cos(a), Math.sin(i * 5 + cycle * 2), Math.sin(a));
                spot(centre.add(orbit.scale(r * (1 - cycle))), .23 * r, 0xfffe9c,
                        gain * Math.sin(Math.PI * cycle), 3);
            }
        }

        void release(Vec3 centre, double age, double size, int count) {
            double p = age / Healing.BLOOM;
            double opening = smooth(age / 6);
            double fade = 1 - smooth((p - .24) / .76);
            double radius = size * (.62 + .9 * opening);
            spot(centre, radius * 1.45, 0xb1ff65, .8 * fade, 0);
            spot(centre, radius, 0xfff488, fade, 0);
            spot(centre, radius * .87, 0xffffdf, 1 - smooth(age / 15), 3);
            for (int i = 0; i < count; i++) {
                double phase = i * 2.39996;
                double drift = .24 + (i * 17 % 29) / 38.0;
                double arc = phase + p * 1.7;
                double r = drift * size * (.3 + .65 * opening);
                var point = centre.add(Math.cos(arc) * r, size * (.34 * Math.sin(phase * 3)
                        + p * (drift + .42) - .24), Math.sin(arc) * r);
                double shine = .64 + .36 * Math.sin(age * .62 + phase);
                spot(point, size * (.08 + .16 * shine), i % 2 == 0 ? 0xfaff99 : 0xc2ff77, shine * fade, 3);
            }
        }

        void spot(Vec3 point, double radius, int rgb, double alpha, int u) {
            if (alpha < .005) return;
            Vec3 x = left.scale(radius), y = up.scale(radius);
            vertex(point.subtract(x).subtract(y), u - 1, -1, rgb, alpha);
            vertex(point.add(x).subtract(y), u + 1, -1, rgb, alpha);
            vertex(point.add(x).add(y), u + 1, 1, rgb, alpha);
            vertex(point.subtract(x).add(y), u - 1, 1, rgb, alpha);
        }

        void vertex(Vec3 p, float u, float v, int rgb, double alpha) {
            out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(u, v)
                    .setColor(rgb >> 16, (rgb >> 8) & 255, rgb & 255, (int) (255 * alpha));
        }
    }
}
