package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.WaterShield;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.WaterShieldEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The tracked entity is the clock and anchor. The open surface is drawn from either side. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientWaterShield extends RenderType {
    private static final Set<WaterShieldEntity> TRACKED = new LinkedHashSet<>();
    private static ShaderInstance shader;
    private static final RenderType SKIN = create("water_shield", DefaultVertexFormat.POSITION,
            VertexFormat.Mode.QUADS, 98304, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private ClientWaterShield() {
        super("shield_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.WATER_SHIELD.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water_shield"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterShieldEntity wall) TRACKED.add(wall);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterShieldEntity wall) TRACKED.remove(wall);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) TRACKED.clear();
    }

    @SubscribeEvent public static void spray(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var level = mc.level;
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        var random = level.random;
        for (var wall : TRACKED) {
            if (wall.level() != level || !wall.position().closerThan(eye, 36)) continue;
            long age = level.getGameTime() - wall.born();
            if (!WaterShield.active(age)) continue;
            long steam = level.getGameTime() - wall.lastHit();
            if (wall.lastHit() >= 0 && steam >= 0 && steam < 9) {
                Vec3 hit = wall.position().add(wall.splash());
                int count = ClientWater.budget(steam < 3 ? 7 : 2);
                for (int i = 0; i < count; i++) {
                    Vec3 p = hit.offsetRandom(random, .9f);
                    level.addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z,
                            random.nextGaussian() * .055, .065 + random.nextDouble() * .09, random.nextGaussian() * .055);
                }
            }
            // Spray is only decoration. The surface never depends on the remaining particle budget.
            int count = ClientWater.budget(age < 8 ? 12 : 2);
            for (int i = 0; i < count; i++) {
                double angle = Math.toRadians(wall.heading()) + Math.PI * (random.nextDouble() - .5);
                var radial = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
                Vec3 p = wall.position().add(radial.scale(WaterShield.RIM)).add(0, .05 - WaterShield.LIFT, 0);
                double speed = random.nextGaussian() * .055;
                level.addParticle(ParticleTypes.SPLASH, p.x, p.y, p.z,
                        radial.x * speed, .12 + random.nextDouble() * .21, radial.z * speed);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || shader == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + (double) partial;
        var walls = new ArrayList<>(TRACKED);
        walls.sort(Comparator.comparingDouble((WaterShieldEntity w) -> w.distanceToSqr(eye)).reversed());
        for (var wall : walls) {
            if (wall.level() != mc.level || !wall.position().closerThan(eye, 96)) continue;
            Vec3 center = wall.position();
            double age = now - wall.born();
            if (age < 0 || age >= WaterShield.DURATION
                    || !event.getFrustum().isVisible(new AABB(center, center).inflate(4.3))) continue;
            double remain = WaterShield.DURATION - age;
            double rise = smooth((age + 1) / 8) * smooth(remain / 10);
            double hit = wall.lastHit() < 0 ? 2 : Math.clamp((now - wall.lastHit()) / 20, 0, 2);
            surface(mc, eye, center, wall.heading(), 1, age, rise, smooth(remain / 7), wall.splash(), hit);
        }

        for (var player : mc.level.players()) {
            double progress = ClientChant.waterShieldProgress(player, partial);
            if (progress <= 0 || player.isSpectator() || player.isInvisibleTo(mc.player)) continue;
            boolean first = camera.getEntity() == player && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            var pose = ClientChant.pose(player, partial);
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, pose);
            double radius = (first ? .107 : .24 * player.getScale()) * (.42 + .58 * progress);
            var up = first ? new Vec3(camera.getUpVector()) : new Vec3(0, 1, 0);
            Vec3 center = palm.add(up.scale(radius * .98)).add(player.getViewVector(partial).scale(radius * .44));
            surface(mc, eye, center, player.getViewYRot(partial), radius / WaterShield.RADIUS,
                    progress * ClientChant.duration(player), .25 + .75 * smooth(progress), smooth(progress * 7), Vec3.ZERO, 2);
        }
    }

    private static void surface(Minecraft mc, Vec3 eye, Vec3 center, float yaw, double scale, double ticks,
                                double rise, double fade, Vec3 hit, double impactAge) {
        var pos = center.subtract(eye);
        float light = .61f + .39f * mc.level.getMaxLocalRawBrightness(BlockPos.containing(center)) / 15f;
        shader.safeGetUniform("Center").set((float) pos.x, (float) pos.y, (float) pos.z, (float) scale);
        shader.safeGetUniform("Motion").set((float) (ticks / 20), (float) rise, (float) fade, light);
        shader.safeGetUniform("Shape").set((float) Math.toRadians(yaw), (float) WaterShield.RADIUS, (float) WaterShield.LIFT);
        shader.safeGetUniform("Impact").set((float) hit.x, (float) hit.y, (float) hit.z, (float) impactAge);
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(SKIN);
        // A curved grid plus a narrow apron of turbulent water on either side of the spring.
        int n = scale < 1 || pos.lengthSqr() > 32 * 32 ? 24 : 64;
        int m = n / 2;
        for (int x = 0; x < n; x++) {
            float a = 2f * x / n - 1, b = 2f * (x + 1) / n - 1;
            for (int y = 0; y < m; y++) {
                float low = (float) y / m, high = (float) (y + 1) / m;
                out.addVertex(a, low, 0);
                out.addVertex(b, low, 0);
                out.addVertex(b, high, 0);
                out.addVertex(a, high, 0);
            }
            for (int side = -1; side <= 1; side += 2) {
                out.addVertex(a, 0, 0);
                out.addVertex(b, 0, 0);
                out.addVertex(b, 0, side);
                out.addVertex(a, 0, side);
            }
        }
        buffers.endBatch(SKIN);
    }
}
