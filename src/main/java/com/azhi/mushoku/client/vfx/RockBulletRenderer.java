package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.earth.RockBullet;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.RockBulletEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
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
import static com.azhi.mushoku.magic.core.earth.RockBullet.RADIUS;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class RockBulletRenderer extends EntityRenderer<RockBulletEntity> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/entity/earth_rock_bullet.png");
    private static final RenderType STONE = RenderType.entityCutoutNoCull(SKIN);
    private static final double RELEASE = .86;

    private RockBulletRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ROCK_BULLET.get(), RockBulletRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(RockBulletEntity shot) { return SKIN; }

    @Override public boolean shouldRender(RockBulletEntity shot, Frustum frustum, double x, double y, double z) {
        // Vanilla scales the draw distance by entity width, which would hide a 1/8 block stone at 8 blocks.
        var p = shot.impact() == null ? shot.position() : shot.impact().point();
        return p.distanceToSqr(x, y, z) < 64 * 64 && frustum.isVisible(new AABB(p, p).inflate(RockBullet.SPEED));
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean drew = false;
        for (var caster : mc.level.players()) {
            double progress = ClientChant.rockBulletProgress(caster, partial);
            if (progress <= 0 || caster.isSpectator() || caster.isInvisibleTo(mc.player)
                    || caster.distanceToSqr(camera.getPosition()) > 48 * 48) continue;
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial));
            var forward = caster.getViewVector(partial);
            double send = smooth((progress - .89) / .11);
            var centre = palm.add(forward.scale(.11)).add(0, .118, 0)
                    .lerp(caster.getEyePosition(partial).add(forward.scale(RELEASE)), send)
                    .subtract(camera.getPosition());
            var mesh = new HedgehogMesh(new PoseStack().last(), buffers.getBuffer(STONE),
                    LevelRenderer.getLightColor(mc.level, caster.blockPosition().above()));
            double turn = progress * 8 + 5 * progress * progress;
            mesh.stone(centre, RADIUS * smooth(progress / .78), turn);
            // strike.wgsl debris_angle and bh_fall. Small pieces accelerate into the spinning centre.
            int count = ClientWater.budget(10);
            for (int i = 0; i < count; i++) {
                double u = Math.clamp((progress - .035 * (i % 4)) / .77, 0, 1);
                double angle = (i * .381966 + caster.getId() * .1137) * Math.TAU + turn;
                double r = (.135 + .025 * (i % 3)) * RockBullet.orbit(u);
                var offset = new Vec3(Math.cos(angle), .6 * Math.sin(angle * 2 + i), Math.sin(angle)).scale(r);
                mesh.stone(centre.add(offset), (.009 + .004 * (i % 3)) * smooth(u * 5) * (1 - u * u), -angle);
            }
            drew = true;
        }
        if (drew) buffers.endBatch(STONE);
    }

    @Override public Vec3 getRenderOffset(RockBulletEntity shot, float partial) {
        var pos = shot.tickCount == 0 ? shot.position()
                : new Vec3(shot.xOld, shot.yOld, shot.zOld).lerp(shot.position(), partial);
        if (shot.impact() != null) return shot.impact().point().subtract(pos);
        var mc = Minecraft.getInstance();
        if (shot.tickCount > 1 || shot.getOwner() != mc.player || !FirstPersonCastEffects.localView()) return Vec3.ZERO;
        var axis = shot.getDeltaMovement().normalize();
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        double depth = pos.add(0, RADIUS, 0).subtract(eye).dot(axis);
        return axis.scale(Math.max(0, RELEASE - depth));
    }

    @Override public void render(RockBulletEntity shot, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var hit = shot.impact();
        if (hit != null) {
            // An integer face can round into the opaque target. Sample the exposed side in either direction.
            var outside = BlockPos.containing(hit.point().add(hit.normal().scale(.02)));
            int surfaceLight = LevelRenderer.getLightColor(shot.level(), outside);
            var mesh = new HedgehogMesh(pose.last(), buffers.getBuffer(STONE), surfaceLight);
            double age = Math.max(0, shot.level().getGameTime() - hit.time() + partial);
            if (age < RockBullet.DEBRIS_TICKS) fragments(mesh, shot.getId(), hit.normal(), age);
            return;
        }
        var mesh = new HedgehogMesh(pose.last(), buffers.getBuffer(STONE), light);
        double age = shot.tickCount + partial;
        var centre = new Vec3(0, RADIUS, 0);
        mesh.stone(centre, RADIUS, 13 + age * 1.67);
        var axis = shot.getDeltaMovement().normalize();
        var side = IceMesh.tangent(axis);
        var up = axis.cross(side);
        int count = ClientWater.budget(7);
        for (int i = 0; i < count; i++) {
            double back = .08 + .105 * i;
            if (back > age * RockBullet.SPEED) break;
            double a = age + 2.4 * i;
            var spread = side.scale(Math.cos(a)).add(up.scale(Math.sin(a))).scale(.018 + .009 * i);
            mesh.stone(centre.subtract(axis.scale(back)).add(spread), .016 - .0017 * i, a);
        }
    }

    // Scale the seven ejecta rays from strike.wgsl meteor_storm to stone chips.
    // Outward velocity follows the actual contact normal, gravity stays vertical.
    private static void fragments(HedgehogMesh mesh, int seed, Vec3 normal, double age) {
        var side = IceMesh.tangent(normal);
        var up = normal.cross(side);
        var random = RandomSource.create(seed);
        double fade = smooth((RockBullet.DEBRIS_TICKS - age) / 4);
        int count = ClientWater.budget(17);
        for (int i = 0; i < count; i++) {
            double h1 = random.nextDouble(), h2 = random.nextDouble();
            double h3 = random.nextDouble(), h4 = random.nextDouble();
            double t = age - .65 * h3 * h3;
            if (t < 0) continue;
            double ray = Math.floor(h1 * 7) * Math.TAU / 7 + seed * .3;
            double a = h4 < .6 ? ray + (h2 - .5) * .18 : h1 * Math.TAU;
            double elev = .15 + 1.2 * Math.pow(h3, .7);
            double travel = (.055 + .095 * h4 * h4) * (.7 + .6 * h2) * t;
            var radial = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            var point = radial.scale(.025 + travel * Math.cos(elev))
                    .add(normal.scale(.026 + travel * Math.sin(elev))).add(0, -.014 * t * t, 0);
            if (point.dot(normal) > 0) mesh.stone(point, (.012 + .032 * h1 * h4) * fade, a + t * .51);
        }
    }

    @SubscribeEvent public static void dust(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof RockBulletEntity shot) || !shot.level().isClientSide()) return;
        var hit = shot.impact();
        if (hit == null || shot.level().getGameTime() - hit.time() != 1) return;
        var p = hit.point().add(hit.normal().scale(.07));
        int count = ClientWater.budget(8);
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
        for (int i = 0; i < count; i++) {
            var v = hit.normal().scale(.12).offsetRandom(shot.level().random, .22f);
            shot.level().addParticle(dust, p.x, p.y, p.z, v.x, v.y, v.z);
        }
    }
}
