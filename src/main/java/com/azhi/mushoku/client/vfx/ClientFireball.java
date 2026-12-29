package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.fire.Fireball;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.FireballEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Track the visible projectiles independently, including a late observer's first frame. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFireball {
    private static final double PALM_RADIUS = .115;
    private static final Map<FireballEntity, Launch> SHOTS = new LinkedHashMap<>();

    private static final class Launch {
        Vec3 offset;
        boolean flashed;
        Vec3 previous, latest;
        int received;

        // ClientLevel resets the old position after each movement packet. Keep the
        // last two samples so both the model and flame move between server ticks.
        Vec3 centre(FireballEntity shot, float partial) {
            var next = shot.getBoundingBox().getCenter();
            if (!next.equals(latest)) {
                previous = latest == null || latest.distanceToSqr(next) > 4 ? next : latest;
                latest = next;
                received = shot.tickCount;
            }
            return received == shot.tickCount ? previous.lerp(latest, partial) : latest;
        }
    }

    private ClientFireball() {}

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof FireballEntity shot)
            SHOTS.put(shot, new Launch());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof FireballEntity shot) SHOTS.remove(shot);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) SHOTS.clear();
    }

    public record View(Vec3 centre, double radius) {}

    public static View view(FireballEntity shot, float partial) {
        var launch = SHOTS.get(shot);
        var centre = launch == null || shot.impactTime() >= 0
                ? shot.getBoundingBox().getCenter() : launch.centre(shot, partial);
        if (launch == null || launch.offset == null || shot.tickCount >= 3 || !FirstPersonCastEffects.localView())
            return new View(centre, Fireball.RADIUS);
        double t = 1 - smooth((shot.tickCount + partial) / 3);
        return new View(centre.add(launch.offset.scale(t)), Fireball.RADIUS + (PALM_RADIUS - Fireball.RADIUS) * t);
    }

    private static Vec3 palm(RenderLevelStageEvent event, Player caster, float partial, boolean first) {
        if (!first) return CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial)).add(0, .17, 0);
        var camera = event.getCamera();
        return FirstPersonCastEffects.projectedWorldPalm(event, partial)
                .add(new Vec3(camera.getLookVector()).scale(.19))
                .add(new Vec3(camera.getUpVector()).scale(.14));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            // The arms have a different projection. Sample once so turning cannot steer the projectile.
            if (FirstPersonCastEffects.localView()) SHOTS.forEach((shot, launch) -> {
                if (launch.offset == null && shot.tickCount < 2 && shot.impactTime() < 0 && shot.getOwner() == mc.player
                        && shot.distanceToSqr(mc.player) < 12)
                    launch.offset = palm(event, mc.player, partial, true)
                            .subtract(shot.getPosition(partial).add(0, Fireball.RADIUS, 0));
            });
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        for (var caster : mc.level.players()) {
            if (!ClientChant.fireball(caster) || caster.isInvisibleTo(mc.player) || caster.distanceToSqr(eye) > 48 * 48)
                continue;
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            double progress = ClientChant.progress(caster, partial);
            double radius = (first ? PALM_RADIUS : Fireball.RADIUS) * Fireball.charge(progress);
            if (radius < .009) continue;
            var centre = palm(event, caster, partial, first);
            if (!first) centre = centre.lerp(caster.getEyePosition(partial).add(caster.getViewVector(partial)),
                    smooth((progress - .86) / .14));
            FireVolume.fireball(mc, centre.subtract(eye), radius, progress * ClientChant.duration(caster),
                    caster.getId() & 255, Vec3.ZERO, 1);
        }
        for (var shot : SHOTS.keySet()) {
            if (shot.distanceToSqr(eye) > 48 * 48) continue;
            int seed = shot.getId() & 255;
            if (shot.impactTime() < 0) {
                var view = view(shot, partial);
                FireVolume.fireball(mc, view.centre().subtract(eye), view.radius(), shot.tickCount + partial, seed,
                        shot.getDeltaMovement().normalize().scale(-1), 1);
            } else {
                double age = Math.max(0, mc.level.getGameTime() - shot.impactTime() + (double) partial);
                if (age >= Fireball.FLASH_TICKS) continue;
                var centre = shot.getBoundingBox().getCenter().add(0, .028 * age, 0);
                double fade = smooth((age - 2) / (Fireball.FLASH_TICKS - 2));
                double size = Fireball.RADIUS + .46 * smooth(age / 2) - .28 * fade;
                // A point-blank hit must not fill the camera with an opaque fire layer.
                double opacity = (1 - fade) * (.18 + .82 * smooth(centre.distanceTo(eye) / 1.4));
                FireVolume.fireball(mc, centre.subtract(eye), size, age, seed, Vec3.ZERO, opacity);
            }
        }
    }

    @SubscribeEvent public static void embers(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var random = mc.level.random;
        SHOTS.forEach((shot, launch) -> {
            boolean impact = shot.impactTime() >= 0;
            if (launch.flashed || shot.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 32 * 32) return;
            if (impact) {
                launch.flashed = true;
                if (mc.level.getGameTime() - shot.impactTime() > 2) return;
            } else if (shot.tickCount < 3) return;
            int count = ClientWater.budget(impact ? 9 : 1);
            var centre = shot.getBoundingBox().getCenter();
            for (int i = 0; i < count; i++) {
                var drift = Vec3.ZERO.offsetRandom(random, impact ? .38f : .08f);
                mc.level.addParticle(ParticleTypes.SMALL_FLAME, centre.x, centre.y, centre.z,
                        drift.x, drift.y + .045, drift.z);
            }
        });
    }
}
