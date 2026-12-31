package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.magic.core.IcicleEdge;
import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IcicleEdgeEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IcicleEdgeRenderer extends EntityRenderer<IcicleEdgeEntity> {
    private static final ResourceLocation POWDER = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/blizzard/powder.png");

    private IcicleEdgeRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ICICLE_EDGE.get(), IcicleEdgeRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(IcicleEdgeEntity edge) { return POWDER; }

    @Override public boolean shouldRender(IcicleEdgeEntity edge, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(edge.getBoundingBox().inflate(IcicleEdge.WIDTH * .5 + 1));
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        for (var player : mc.level.players()) {
            double progress = ClientChant.edgeProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player)) continue;
            boolean local = player == mc.player && FirstPersonCastEffects.localView();
            var palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            var aim = player.getViewVector(partial);
            var right = vec(CastGeometry.look(player.getViewYRot(partial), player.getViewXRot(partial)).right());
            var up = right.cross(aim);
            var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
            double radius = (local ? .17 : .57 * player.getScale()) * CrystalGrowth.growth(progress);
            var centre = palm.add(aim.scale(radius * .35));
            // Narrow streams converge on the palm. The crescent turns from edge-on to face-on.
            for (int i = 0; i < 12; i++) {
                double u = (i / 12.0 + progress * 3) % 1;
                var axis = right.scale(Math.cos(7 * u + i)).add(up.scale(Math.sin(7 * u + i)));
                var tip = centre.add(axis.scale(radius * (2 - u))).add(aim.scale(-radius * (1 - u)));
                IceCrystal.draw(canvas, tip, axis.reverse(), radius * (.07 + .22 * u), i + u * 4,
                        Math.sin(Math.PI * u) * (1 - smooth((progress - .78) / .22)));
            }
            double tilt = .25 + .85 * smooth(progress);
            crescent(canvas, centre, right, up.scale(Math.sin(tilt)).add(aim.scale(Math.cos(tilt))),
                    radius, progress * Math.PI * 2.5, 1);
        }
        buffers.endBatch(type);
    }

    private static Vec3 vec(CastGeometry.Vector v) { return new Vec3(v.x(), v.y(), v.z()); }

    public static double rotation(IcicleEdgeEntity edge, float partial) {
        // The server can send two positions together or none for a client tick.
        // Use the local animation clock so a repeated distance never reverses the blade.
        return IcicleEdge.spin(edge.tickCount + partial);
    }

    @Override public void render(IcicleEdgeEntity edge, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var canvas = new WaterCanvas(camera, buffers.getBuffer(RenderType.debugQuads()));
        var aim = edge.aim();
        var forward = vec(aim.forward());
        var right = vec(aim.right());
        var up = vec(aim.up());
        double radius = IcicleEdge.WIDTH * .5;
        if (edge.stopped() >= 0) {
            double age = Math.max(0, edge.level().getGameTime() - edge.stopped() + partial);
            shatter(canvas, edge.position(), right, forward, age);
            return;
        }
        double travel = Math.max(0, edge.distance() - (1 - partial) * IcicleEdge.SPEED);
        double turn = rotation(edge, partial);
        var centre = edge.getPosition(partial);
        double size = radius * (.36 + .64 * smooth(travel / radius));
        // Short translucent facets trace the two tips, leaving the concave centre open.
        for (int i = 3; i > 0; i--)
            crescent(canvas, centre.subtract(forward.scale(i * .13)), right, forward,
                    size, turn - i * .13, .20 / i);
        crescent(canvas, centre, right, forward, size, turn, 1);
        for (int i = 0; i < 12; i++) {
            double lag = (travel * .45 + i * .618) % 1;
            var chip = centre.add(right.scale(Math.cos(turn - lag + i) * size * .92))
                    .add(forward.scale(-lag * size)).add(up.scale(.18 * Math.sin(i + lag * 6)));
            IceMesh.chip(canvas, chip, .11 * (1 - lag), turn + i, 1 - lag);
        }
    }

    private record Section(Vec3 rim, Vec3 bevel, Vec3 top, Vec3 bottom, Vec3 inner) {}

    private static Section section(Vec3 centre, Vec3 across, Vec3 out, Vec3 normal, double t) {
        double a = t * Math.PI * .5;
        double h = Math.cos(a);
        var rim = centre.add(across.scale(Math.sin(a))).add(out.scale(1.36 * h - .45));
        var inset = out.scale(-.66 * h * h);
        var spine = rim.add(inset.scale(.59));
        var lift = normal.scale(.095 * h);
        return new Section(rim, rim.add(inset.scale(.105)), spine.add(lift), spine.subtract(lift), rim.add(inset));
    }

    private static void crescent(WaterCanvas c, Vec3 centre, Vec3 right, Vec3 forward,
                                 double radius, double angle, double alpha) {
        if (radius < .004) return;
        double x = Math.cos(angle) * radius, y = Math.sin(angle) * radius;
        var across = right.scale(x).add(forward.scale(y));
        var out = forward.scale(x).subtract(right.scale(y));
        var normal = right.cross(forward).scale(radius);
        var a = section(centre, across, out, normal, -1);
        for (int i = 1; i <= 32; i++) {
            var b = section(centre, across, out, normal, i / 16.0 - 1);
            double flash = Math.cos(angle * 2 + i * .28);
            int blue = flash > .68 ? 0xe4faff : flash > -.28 ? 0xa2c7df : 0x7197ba;
            int shadow = i % 7 < 3 ? 0x50759a : 0x6c92ac;
            c.quad(a.rim, b.rim, b.bevel, a.bevel, 0xf2ffff, alpha);
            c.quad(a.bevel, b.bevel, b.top, a.top, blue, alpha);
            c.quad(a.top, b.top, b.inner, a.inner, shadow, alpha);
            c.quad(a.inner, b.inner, b.bottom, a.bottom, 0x36577f, alpha);
            c.quad(a.bottom, b.bottom, b.bevel, a.bevel, 0x87acc8, alpha);
            if (i % 5 == 1 || flash > .96)
                c.quad(a.bevel, b.bevel, b.top, a.bevel, 0xe6ffff, alpha * .64);
            a = b;
        }
    }

    private static void shatter(WaterCanvas c, Vec3 centre, Vec3 right, Vec3 forward, double age) {
        double fade = 1 - smooth(age / IcicleEdge.SHATTER_TICKS);
        if (fade <= 0) return;
        var up = right.cross(forward);
        for (int i = 0; i < 38; i++) {
            var f = IcicleEdge.fragment(i, age);
            var tip = centre.add(right.scale((i / 37.0 - .5) * IcicleEdge.WIDTH))
                    .subtract(forward.scale(.1 + .65 * age / IcicleEdge.SHATTER_TICKS)).add(f.x(), f.y(), f.z());
            var axis = right.scale(Math.cos(f.turn())).add(up.scale(Math.sin(f.turn())));
            IceCrystal.draw(c, tip, axis, (.18 + i % 6 * .09) * f.scale(), f.turn(), fade);
        }
    }
}
