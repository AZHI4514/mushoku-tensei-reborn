package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.WaterArrow;
import com.azhi.mushoku.magic.core.WaterBallFlight;
import com.azhi.mushoku.client.mixin.HandCameraAccess;
import com.azhi.mushoku.magic.runtime.WaterArrowEntity;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonCastEffects {
    private static final float HANDOFF_TICKS = 3;
    private static final Map<Projectile, Launch> launches = new HashMap<>();

    private static final class Launch {
        final Vec3 origin;
        boolean fromScreen;
        Vec3 initialOffset;
        Vec3 displayed;
        double firstFrame = Double.NaN;

        Launch(Projectile shot, boolean fromScreen) {
            this.origin = shot.position();
            this.displayed = origin;
            this.fromScreen = fromScreen;
        }
    }

    private FirstPersonCastEffects() {}

    public static boolean localView() {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson()
                && !mc.options.hideGui && !mc.player.isSpectator();
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Projectile shot
                && (shot instanceof WaterBallEntity || shot instanceof WaterArrowEntity)) {
            launches.put(shot, new Launch(shot, localView() && shot.getOwner() == Minecraft.getInstance().player));
        }
    }

    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Projectile shot) launches.remove(shot);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) clear();
    }

    private static void clear() {
        launches.clear();
    }

    @SubscribeEvent
    public static void beforeEntities(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        if (launches.isEmpty()) return;
        boolean local = localView();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var entry : launches.entrySet()) {
            var shot = entry.getKey();
            var launch = entry.getValue();
            double now = shot.tickCount + (double) partial;
            if (Double.isNaN(launch.firstFrame)) launch.firstFrame = now;
            double age = Math.max(0, now - launch.firstFrame);
            Vec3 velocity = shot.getDeltaMovement();
            double distance = shot instanceof WaterArrowEntity ? WaterArrow.distance(age)
                    : Math.min(age * velocity.length(), WaterBallFlight.RANGE);
            launch.displayed = launch.origin.add(velocity.normalize().scale(distance));
            if (!local || age >= HANDOFF_TICKS) launch.fromScreen = false;
            if (launch.fromScreen) {
                if (launch.initialOffset == null)
                    launch.initialOffset = projectedWorldPalm(event, partial).subtract(launch.origin);
                double t = age / HANDOFF_TICKS;
                launch.displayed = launch.displayed.add(launch.initialOffset.scale(1 - t * t * (3 - 2 * t)));
            }
        }
    }

    public static Vec3 projectedWorldPalm(RenderLevelStageEvent event, float partial) {
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        var handCamera = (HandCameraAccess) mc.gameRenderer;
        PoseStack bob = new PoseStack();
        handCamera.mushokuBobHurt(bob, partial);
        if (mc.options.bobView().get()) handCamera.mushokuBobView(bob, partial);
        var handProjection = mc.gameRenderer.getProjectionMatrix(handCamera.mushokuHandFov(camera, partial, false));
        var clip = handProjection.mul(bob.last().pose()).transformProject(
                FirstPersonCastingArms.cameraPalm(mc.player, partial));
        var inverseWorld = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        inverseWorld.transformProject(clip);
        return camera.getPosition().add(clip.x, clip.y, clip.z);
    }

    static boolean presenting(WaterBallEntity ball) {
        var launch = launches.get(ball);
        return launch != null && launch.fromScreen;
    }

    public static Vec3 displayed(Projectile shot, float partial) {
        var launch = launches.get(shot);
        return launch == null ? shot.getPosition(partial) : launch.displayed;
    }

    static Vec3 renderOffset(WaterBallEntity ball, float partial) {
        if (!launches.containsKey(ball)) return Vec3.ZERO;
        Vec3 vanilla = ball.tickCount == 0 ? ball.position() : new Vec3(
                Mth.lerp(partial, ball.xOld, ball.getX()), Mth.lerp(partial, ball.yOld, ball.getY()),
                Mth.lerp(partial, ball.zOld, ball.getZ()));
        return displayed(ball, partial).subtract(vanilla);
    }
}
