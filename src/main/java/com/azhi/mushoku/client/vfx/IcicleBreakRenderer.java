package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.IcicleBreak;
import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IcicleBreakEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IcicleBreakRenderer extends EntityRenderer<IcicleBreakEntity> {
    private static final ResourceLocation POWDER = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/blizzard/powder.png");

    private IcicleBreakRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ICICLE_BREAK.get(), IcicleBreakRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(IcicleBreakEntity burst) { return POWDER; }

    @Override public boolean shouldRender(IcicleBreakEntity burst, Frustum frustum, double x, double y, double z) {
        var wave = burst.volley();
        return wave != null && frustum.isVisible(new AABB(burst.position(), wave.focus()).inflate(5));
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        for (var player : mc.level.players()) {
            double progress = ClientChant.icicleProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player)) continue;
            var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
            boolean local = player == mc.player && FirstPersonCastEffects.localView();
            var palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            var aim = player.getViewVector(partial);
            var side = aim.cross(Math.abs(aim.y) > .98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            var up = side.cross(aim);
            double size = local ? .18 : .52 * player.getScale();
            double growth = CrystalGrowth.growth(progress);
            double open = smooth((progress - .68) / .32);
            for (int i = 0; i < IcicleBreak.SHARDS; i++) {
                double angle = (i - 1) * Math.PI / 3 + 4 * progress;
                var radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                double r = i == 0 ? 0 : size * growth * (.65 + open * .72);
                var base = palm.add(radial.scale(r));
                var axis = i == 0 ? aim : aim.add(radial.scale(.7 - .9 * open)).normalize();
                double length = size * growth * IcicleBreak.length(i) * .42;
                var tip = base.add(axis.scale(length));
                IceCrystal.draw(canvas, tip, axis, length, angle, .96);
            }
        }
        buffers.endBatch(type);
    }

    @Override public void render(IcicleBreakEntity burst, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var wave = burst.volley();
        if (wave == null) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var canvas = new WaterCanvas(camera, buffers.getBuffer(RenderType.debugQuads()));
        long now = burst.level().getGameTime();
        if (wave.finished() >= 0) {
            var impact = wave.impact();
            if (impact != null) shatter(canvas, impact, Math.max(0, now - wave.finished() + partial));
            return;
        }
        double age = Math.max(0, now - wave.fired() + partial);
        for (int i = 0; i < wave.paths().size(); i++) {
            var path = wave.paths().get(i);
            if (path.end() != null) continue;
            var tip = path.point(burst.position(), wave.focus(), age);
            var back = path.point(burst.position(), wave.focus(), Math.max(0, age - 1));
            var axis = tip.subtract(back).normalize();
            if (axis.lengthSqr() < .5) continue;
            // Keep the base clear of the eye without thinning distant shots.
            double length = Math.min(IcicleBreak.length(i), tip.distanceTo(burst.position()) * .84);
            length = Math.min(length, (tip.distanceTo(canvas.camera) - .55) * .8);
            IceCrystal.draw(canvas, tip, axis, length, i * 1.17 + age * .22, 1);
        }
    }

    private static void shatter(WaterCanvas c, Vec3 point, double age) {
        double fade = 1 - smooth(age / IcicleBreak.SHATTER_TICKS);
        if (fade <= 0) return;
        double flash = 1 - smooth(age / 4);
        IceMesh.chip(c, point, 1.46 * flash, age * .42, flash);
        for (int i = 0; i < 48; i++) {
            var f = IcicleBreak.fragment(i, age);
            var tip = point.add(f.x(), f.y(), f.z());
            double length = (.24 + .45 * (i % 5) / 4) * f.scale();
            double spin = i + age * .55;
            if (i % 3 == 0) {
                IceMesh.chip(c, tip, length * .52, spin, fade);
            } else {
                var axis = new Vec3(Math.cos(i * 2.4), Math.sin(age * .71 + i), Math.sin(i * 2.4)).normalize();
                IceCrystal.draw(c, tip, axis, length, spin, fade);
            }
        }
    }
}
