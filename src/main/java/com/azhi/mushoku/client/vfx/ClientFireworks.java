package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.fire.FireballBloom;
import com.azhi.mushoku.magic.core.fire.FireballBloom.Spark;
import com.azhi.mushoku.magic.runtime.FireballBurst;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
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

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFireworks extends RenderType {
    private record Bloom(Vec3 centre, long start, Spark[] sparks) {}
    private static final Map<UUID, Bloom> BLOOMS = new LinkedHashMap<>();
    private static ShaderInstance shader;
    private static final RenderType TYPE = create("fireball_burst", DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS, 1 << 17, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private ClientFireworks() {
        super("burst_unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 0,
                false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "fireball_burst"),
                DefaultVertexFormat.POSITION_TEX_COLOR), instance -> shader = instance);
    }

    static int live() {
        int count = 0;
        for (var bloom : BLOOMS.values()) count += bloom.sparks.length;
        return count;
    }

    @SubscribeEvent public static void receive(FireballBurst.Received event) {
        var level = Minecraft.getInstance().level;
        var burst = event.burst;
        if (level == null || !level.dimension().location().equals(burst.dimension())
                || BLOOMS.containsKey(burst.id()) || level.getGameTime() - burst.tick() >= FireballBloom.TICKS) return;
        int count = ClientWater.budget(FireballBloom.SPARKS, true);
        if (count == 0) return;
        long seed = burst.id().getMostSignificantBits() ^ burst.id().getLeastSignificantBits();
        BLOOMS.put(burst.id(), new Bloom(burst.centre(), Math.min(level.getGameTime(), burst.tick()),
                FireballBloom.sparks(seed, count)));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null && !BLOOMS.isEmpty())
            BLOOMS.values().removeIf(b -> level.getGameTime() - b.start >= FireballBloom.TICKS);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BLOOMS.clear();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (BLOOMS.isEmpty() || shader == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        var brush = new Brush(buffers.getBuffer(TYPE), new Vec3(camera.getLeftVector()), new Vec3(camera.getUpVector()));
        double partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var bloom : BLOOMS.values()) {
            var centre = bloom.centre.subtract(camera.getPosition());
            double age = mc.level.getGameTime() - bloom.start + partial;
            if (age < 0 || age >= FireballBloom.TICKS || centre.lengthSqr() > 80 * 80) continue;
            brush.draw(bloom, centre, age);
        }
        buffers.endBatch(TYPE);
    }

    /** Camera-facing light cores and world-space ribbons, all in one depth-tested batch. */
    private record Brush(VertexConsumer out, Vec3 left, Vec3 up) {
        // Horizontal UV centres in fireball_burst.fsh, batched without changing render state.
        private static final int STAR = 0, STREAK = 3, HALO = 6;

        void draw(Bloom bloom, Vec3 centre, double age) {
            // Spread the rose afterglow behind the stars.
            double near = smooth(centre.length() / 6);
            double open = smooth((age - 2) / 5);
            double fade = smooth((29 - age) / 19);
            glow(centre, 1.2 + 12 * smooth(age / 15), 0xff42b8, .6 * open * fade * near, HALO);
            for (var s : bloom.sparks) {
                double light = s.opacity(age);
                if (light < .01) continue;
                Vec3 head = point(centre, s.position(age));
                light *= smooth(head.length() / 2);
                Vec3 mid = point(centre, s.position(age - 4.4));
                Vec3 tail = point(centre, s.position(age - 9));
                double width = s.size() * .42;
                ribbon(tail, mid, width, s.colour(), 0, light * .45);
                ribbon(mid, head, width, s.colour(), light * .45, light);
                glow(head, s.size() * 1.2, s.colour(), light, STAR);
                if (age > s.delay() + 7) {
                    double glint = .5 + .5 * Math.cos(age * .92 + s.lifetime() * 12);
                    glow(mid, s.size() * .46, s.colour(), light * glint, STAR);
                }
            }
            // Keep the centre luminous even when all the trails still overlap at their source.
            glow(centre, .85 + 3 * smooth(age / 5), 0xffb631, near * smooth((6 - age) / 3), STAR);
            double white = smooth((age - 2) / 2) * smooth((15 - age) / 8);
            glow(centre, 1 + 6.8 * open, 0x54fffa, near * white, HALO);
            glow(centre, 2 + 6 * smooth(age / 14), 0xff6fcf, .75 * near * smooth((age - 8) / 5)
                    * smooth((23 - age) / 10), HALO);
        }

        private static Vec3 point(Vec3 centre, Vector offset) {
            return centre.add(offset.x(), offset.y(), offset.z());
        }

        private void glow(Vec3 p, double radius, int rgb, double opacity, int mode) {
            if (opacity < .005) return;
            Vec3 x = left.scale(radius), y = up.scale(radius);
            vertex(p.subtract(x).subtract(y), mode - 1, -1, rgb, opacity);
            vertex(p.add(x).subtract(y), mode + 1, -1, rgb, opacity);
            vertex(p.add(x).add(y), mode + 1, 1, rgb, opacity);
            vertex(p.subtract(x).add(y), mode - 1, 1, rgb, opacity);
        }

        private void ribbon(Vec3 a, Vec3 b, double width, int rgb, double start, double end) {
            Vec3 side = a.cross(b).normalize().scale(width);
            vertex(a.subtract(side), STREAK - 1, 0, rgb, start);
            vertex(a.add(side), STREAK + 1, 0, rgb, start);
            vertex(b.add(side), STREAK + 1, 1, rgb, end);
            vertex(b.subtract(side), STREAK - 1, 1, rgb, end);
        }

        private void vertex(Vec3 p, float u, float v, int rgb, double opacity) {
            out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(u, v)
                    .setColor(rgb >> 16, (rgb >> 8) & 255, rgb & 255, (int) (255 * opacity));
        }
    }
}
