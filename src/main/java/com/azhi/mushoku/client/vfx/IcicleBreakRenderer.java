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
        if (wave == null) return false;
        for (var path : wave.paths())
            if (frustum.isVisible(new AABB(burst.position(), path.end()).inflate(4))) return true;
        return false;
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
            double size = local ? .16 : .42 * player.getScale();
            double growth = CrystalGrowth.growth(progress);
            double open = smooth((progress - .68) / .32);
            for (int i = 0; i < IcicleBreak.SHARDS; i++) {
                double angle = (i - 1) * Math.PI / 3 + 4 * progress;
                var radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                double r = i == 0 ? 0 : size * growth * (.48 + open * 1.2);
                var base = palm.add(radial.scale(r));
                var axis = i == 0 ? aim : aim.add(radial.scale(.7 - .9 * open)).normalize();
                double length = size * growth * (i == 0 ? 1.6 : 1);
                var tip = base.add(axis.scale(length));
                IceCrystal.draw(canvas, tip, axis, length, angle, .96);
                canvas.drop(tip, length * .073, 0xe7ffff, .85);
                if (i != 0) canvas.line(palm, base, size * .012, 0x98f6ff, .6 * growth);
            }
        }
        buffers.endBatch(type);
    }

    @Override public void render(IcicleBreakEntity burst, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var wave = burst.volley();
        if (wave == null) return;
        double age = Math.max(0, burst.level().getGameTime() - wave.fired() + partial);
        if (age >= IcicleBreak.INTERVAL) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var canvas = new WaterCanvas(camera, buffers.getBuffer(RenderType.debugQuads()));
        int index = 0;
        for (var path : wave.paths()) {
            streak(canvas, burst.position(), path, age, index++, wave.last());
        }
        var impact = wave.impact();
        if (impact != null) shatter(canvas, impact, age, wave.last());
    }

    /** The leading flash reaches the confirmed contact immediately. Each shaft follows its own clipped trail. */
    private static void streak(WaterCanvas c, Vec3 origin, IcicleBreakEntity.Path path, double age, int i, boolean last) {
        double fade = 1 - smooth((age - 3) / 5);
        if (fade <= 0) return;
        Vec3 mid = path.bend(), end = path.end();
        double first = origin.distanceTo(mid), total = first + mid.distanceTo(end);
        if (total < .05) return;
        double width = (last ? .043 : .029) * Math.min(1, total / 4);
        var start = origin.lerp(mid, Math.min(1, .75 / Math.max(.01, first)));
        c.line(start, mid, width, 0x69cef9, .32 * fade);
        c.line(mid, end, width * 1.75, 0x458dea, .25 * fade);
        c.line(mid, end, width * .38, 0xd6ffff, .86 * fade);
        double d = total * Math.clamp((age + .8 - (i * 3 % 7) * .19) / 4.3, 0, 1);
        if (d < .02) return;
        boolean outgoing = d <= first;
        Vec3 axis = outgoing ? mid.subtract(origin).normalize() : end.subtract(mid).normalize();
        Vec3 tip = outgoing ? origin.add(axis.scale(d)) : mid.add(axis.scale(d - first));
        double length = Math.min(d, Math.min(total * .27, (i == 0 ? 1.8 : 1.18) * (last ? 1.18 : 1)));
        // Do not draw a shaft through the first-person camera as it leaves the palm.
        length = Math.min(length, Math.max(0, tip.distanceTo(c.camera) - .48));
        IceCrystal.draw(c, tip, axis, length, i * 1.17 + age * .26, fade);
        c.drop(tip, length * .068, 0xe6ffff, fade);
        if (path.hit()) c.drop(end, .21 * fade, 0xbbf5ff, .63 * fade);
    }

    private static void shatter(WaterCanvas c, Vec3 point, double age, boolean last) {
        double fade = 1 - smooth(age / IcicleBreak.INTERVAL);
        double flash = 1 - smooth(age / 4);
        double size = last ? 1.2 : .43;
        c.drop(point, size * flash, 0x80ddff, .49 * flash);
        c.drop(point, size * .53 * flash, 0xf5ffff, .95 * flash);
        for (int i = 0; i < (last ? 48 : 16); i++) {
            var f = IcicleBreak.fragment(i, age, last);
            var tip = point.add(f.x(), f.y(), f.z());
            var axis = new Vec3(Math.cos(i * 2.4), Math.sin(age * .71 + i), Math.sin(i * 2.4)).normalize();
            double length = size * (.14 + .22 * (i % 5) / 4) * f.scale();
            IceCrystal.draw(c, tip, axis, length, i + age * .55, fade);
            c.line(point.lerp(tip, .38), tip, length * .07, 0xaffaff, fade * fade * .72);
        }
    }
}
