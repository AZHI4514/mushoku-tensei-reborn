package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.EarthHedgehogEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HedgehogRenderer extends EntityRenderer<EarthHedgehogEntity> {
    private static final double RELEASE_DISTANCE = .97;

    private HedgehogRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HEDGEHOG.get(), HedgehogRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(EarthHedgehogEntity entity) { return HedgehogMesh.SKIN; }

    @Override public boolean shouldRender(EarthHedgehogEntity stone, Frustum frustum, double x, double y, double z) {
        if (stone.field() == null) return super.shouldRender(stone, frustum, x, y, z);
        var p = stone.field().origin();
        return frustum.isVisible(new AABB(p, p).inflate(HedgehogPlan.AREA + 1));
    }

    @Override public Vec3 getRenderOffset(EarthHedgehogEntity stone, float partial) {
        // Metadata and the last movement packet may arrive on different frames.
        Vec3 interpolated = stone.tickCount == 0 ? stone.position()
                : new Vec3(stone.xOld, stone.yOld, stone.zOld).lerp(stone.position(), partial);
        if (stone.field() != null) return stone.field().origin().subtract(interpolated);
        // The spawn packet is sent at the eye, before the first server sweep. Keep the local
        // mesh at the end of the hand stroke until the interpolated stone moves past it.
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        if (stone.tickCount > 3 || camera.isDetached() || camera.getEntity() != mc.player
                || stone.getOwner() != mc.player) return Vec3.ZERO;
        var centre = interpolated.add(0, HedgehogPlan.STONE_RADIUS, 0);
        var flight = stone.getDeltaMovement().normalize();
        double depth = centre.subtract(camera.getPosition()).dot(flight);
        return flight.scale(Math.max(0, RELEASE_DISTANCE - depth));
    }

    @Override public void render(EarthHedgehogEntity stone, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var mesh = new HedgehogMesh(pose.last(), buffers.getBuffer(HedgehogMesh.TYPE), light);
        var field = stone.field();
        if (field == null) {
            var centre = new Vec3(0, HedgehogPlan.STONE_RADIUS, 0);
            mesh.stone(centre, HedgehogPlan.STONE_RADIUS, (stone.tickCount + partial) * .55);
            return;
        }
        double age = stone.level().getGameTime() - field.born() + partial;
        int i = 0;
        for (var spike : field.spikes()) {
            double t = HedgehogPlan.extension(age, spike.delay());
            double roll = i++ * 2.39996;
            var root = spike.foot().subtract(field.origin());
            mesh.spike(root, spike.axis(), spike.radius(), t, roll);
            // Small clods trace a ballistic arc as the shoulder breaks the ground.
            double s = age - spike.delay();
            if (s > 0 && s < 12 && i % 2 == 0) {
                double height = .032 * s * (12 - s);
                var offset = new Vec3(.083 * s * Math.cos(roll), height, .083 * s * Math.sin(roll));
                mesh.stone(root.add(offset), .095 * smooth((12 - s) / 4), roll + s * .55);
            }
        }
    }

    @SubscribeEvent public static void dust(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof EarthHedgehogEntity stone) || !stone.level().isClientSide()) return;
        if (stone.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 48 * 48) return;
        var level = stone.level();
        var field = stone.field();
        if (field == null) {
            // Debris at the eye would hide the projectile for the first few frames.
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            if (stone.distanceToSqr(camera.getPosition()) < 9) return;
            int n = ClientWater.budget(2);
            for (int i = 0; i < n; i++) {
                var p = stone.getBoundingBox().getCenter().subtract(stone.getDeltaMovement().scale(i / 3.0));
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState()),
                        p.x, p.y, p.z, (i == 0 ? -.11 : .11), .025, 0);
            }
            return;
        }
        long age = level.getGameTime() - field.born();
        if (age < 1 || age > 6) return;
        for (var spike : field.spikes()) {
            if (age != spike.delay() + 1 || ClientWater.budget(1) == 0) continue;
            var p = spike.foot();
            var material = level.getBlockState(BlockPos.containing(p.add(0, -.05, 0)));
            if (material.isAir()) material = Blocks.DIRT.defaultBlockState();
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, material),
                    p.x, p.y + .08, p.z, spike.axis().x * .16, .14, spike.axis().z * .16);
        }
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;
        for (var player : mc.level.players()) {
            if (!ClientChant.hedgehog(player) || player.isInvisibleTo(mc.player) || player.isSpectator()) continue;
            double progress = ClientChant.progress(player, partial);
            if (progress <= 0) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            var forward = player.getViewVector(partial);
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double scale = first ? .105 : HedgehogPlan.STONE_RADIUS;
            double send = smooth((progress - .90) / .1);
            Vec3 centre = palm.add(forward.scale(scale * 1.35)).add(0, scale * 1.38, 0)
                    .lerp(player.getEyePosition(partial).add(forward.scale(RELEASE_DISTANCE)), send)
                    .subtract(camera.getPosition());
            var mesh = new HedgehogMesh(new PoseStack().last(), buffers.getBuffer(HedgehogMesh.TYPE),
                    LevelRenderer.getLightColor(mc.level, player.blockPosition().above()));
            double turn = progress * 15;
            double size = .18 + .82 * smooth(progress / .82);
            mesh.stone(centre, (scale + (HedgehogPlan.STONE_RADIUS - scale) * send) * size, turn);
            for (int i = 0; i < 7; i++) {
                double angle = turn + i * Math.TAU / 7;
                double orbit = scale * (2.9 - 2.2 * smooth(progress));
                Vec3 chip = new Vec3(Math.cos(angle), Math.sin(2 * angle) * .75, Math.sin(angle)).scale(orbit);
                mesh.stone(centre.add(chip), scale * .22 * smooth(progress * 6) * (1 - send), -angle);
            }
            drew = true;
        }
        if (drew) buffers.endBatch(HedgehogMesh.TYPE);
    }
}
