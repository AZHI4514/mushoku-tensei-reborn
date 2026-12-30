package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.earth.StoneCannon;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.StoneCannonEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import static com.azhi.mushoku.client.vfx.StoneCannonMesh.*;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;
import static com.azhi.mushoku.magic.core.earth.StoneCannon.RADIUS;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StoneCannonRenderer extends EntityRenderer<StoneCannonEntity> {
    private static final double HANDOFF = 1.45;

    private StoneCannonRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.STONE_CANNON.get(), StoneCannonRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(StoneCannonEntity shot) { return SKIN; }

    @Override public boolean shouldRender(StoneCannonEntity shot, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(shot.getBoundingBox().inflate(shot.impactTime() < 0 ? 6 : 3));
    }

    private static Vec3 interpolated(StoneCannonEntity shot, float partial) {
        return shot.tickCount == 0 ? shot.position()
                : new Vec3(shot.xOld, shot.yOld, shot.zOld).lerp(shot.position(), partial);
    }

    @Override public Vec3 getRenderOffset(StoneCannonEntity shot, float partial) {
        var pos = interpolated(shot, partial);
        // The final movement packet can lag behind the collision metadata.
        if (shot.impactTime() >= 0) return shot.contact().subtract(pos);
        double path = pos.add(0, RADIUS, 0).subtract(shot.origin()).dot(shot.direction());
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        boolean local = !camera.isDetached() && shot.getOwner() == camera.getEntity();
        var centre = shot.origin().add(shot.direction().scale(Math.max(local ? HANDOFF : .35, path)));
        return centre.subtract(pos);
    }

    @Override public void render(StoneCannonEntity shot, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (shot.direction().lengthSqr() < .5) return;
        if (shot.impactTime() >= 0) {
            double age = Math.max(0, shot.level().getGameTime() - shot.impactTime() + partial);
            burst(shot.normal(), age, pose, buffers, light);
            return;
        }
        double age = shot.level().getGameTime() - shot.released() + partial;
        var axis = shot.direction();
        var mesh = along(pose.last(), buffers.getBuffer(STONE), light, axis);
        mesh.stone(Vec3.ZERO, RADIUS, age * 1.27, 1);
        var centre = interpolated(shot, partial).add(getRenderOffset(shot, partial));
        double depth = centre.subtract(shot.origin()).dot(axis);
        var air = along(pose.last(), buffers.getBuffer(AIR), light, axis);
        air.wake(Vec3.ZERO, Math.min(5, depth - HANDOFF), age * .78);
        air.ring(axis.scale(-.36), .36, .11, age * .43, .68);
        if (depth > 2) air.ring(axis.scale(-1.6), .6, .075, -age * .34, .46);
        if (depth > HANDOFF && depth < 12)
            air.ring(axis.scale(HANDOFF - depth), .3 + .052 * depth, .18, .26 * age, 1 - depth / 12);
    }

    private static void burst(Vec3 normal, double age, PoseStack pose, MultiBufferSource buffers, int light) {
        if (age >= StoneCannon.DUST_TICKS) return;
        var chips = along(pose.last(), buffers.getBuffer(STONE), light, normal);
        double drift = StoneCannon.travel(age);
        double fall = StoneCannon.fall(age);
        for (int i = 0; i < 24; i++) {
            double a = i * 2.39996;
            var outward = chips.radial(a).scale((.10 + .035 * (i % 5)) * drift);
            var pos = normal.scale(.08 + (.06 + .04 * (i % 4)) * drift)
                    .add(outward).add(0, .112 * drift - fall, 0);
            if (pos.dot(normal) < .03) continue;
            chips.stone(pos, (.04 + .024 * (i % 4)) * StoneCannon.fade(age), a + age * .52, .26);
        }
        var air = along(pose.last(), buffers.getBuffer(AIR), light, normal);
        air.ring(normal.scale(.14), .13 + .3 * drift, .21, age * .07, smooth(1 - age / 6));
    }

    @SubscribeEvent public static void dust(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof StoneCannonEntity shot) || !shot.level().isClientSide()
                || shot.impactTime() < 0 || shot.distanceToSqr(
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 56 * 56) return;
        long age = shot.level().getGameTime() - shot.impactTime();
        if (age < 0 || age > 4) return;
        var p = shot.contact().add(shot.normal().scale(.11));
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState());
        var random = shot.level().getRandom();
        int count = ClientWater.budget(age < 2 ? 8 : 3);
        for (int i = 0; i < count; ++i) {
            var v = shot.normal().scale(.13).offsetRandom(random, .4f);
            shot.level().addParticle(dust, p.x, p.y, p.z, v.x, v.y, v.z);
        }
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;
        for (var player : mc.level.players()) {
            if (!ClientChant.stoneCannon(player) || player.isInvisibleTo(mc.player) || player.isSpectator()) continue;
            double t = ClientChant.progress(player, partial);
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (t <= 0 || first && !FirstPersonCastEffects.localView()) continue;
            var forward = player.getViewVector(partial);
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double radius = first ? .096 : RADIUS;
            double send = smooth((t - .93) / .07);
            var centre = palm.add(forward.scale(2.6 * radius)).add(0, 1.32 * radius, 0)
                    .lerp(player.getEyePosition(partial).add(forward.scale(HANDOFF)), send)
                    .subtract(camera.getPosition());
            var mesh = along(new PoseStack().last(), buffers.getBuffer(STONE),
                    LevelRenderer.getLightColor(mc.level, player.blockPosition().above()), forward);
            double turn = t * (12 + 19 * t);
            double scale = radius + (RADIUS - radius) * send;
            mesh.stone(centre, scale * smooth(t / .73), turn, smooth((t - .38) / .5));
            for (int i = 0; i < 13; ++i) {
                double angle = turn * .65 + 2.39996 * i;
                double loose = 1 - smooth((t - .27 - .025 * i) / .34);
                var chip = mesh.radial(angle).scale(radius * (.62 + 2.35 * loose))
                        .add(forward.scale(radius * loose * Math.sin(angle * 1.5)));
                mesh.stone(centre.add(chip), radius * .28 * loose * smooth(t * 7), -angle, 0);
            }
            drew = true;
        }
        if (drew) buffers.endBatch(STONE);
    }
}
