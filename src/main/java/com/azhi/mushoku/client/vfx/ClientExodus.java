package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.ExodusFlameEntity;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientExodus {
    private static final Map<ExodusFlameEntity, View> SHOTS = new IdentityHashMap<>();
    private static final int R = ExodusFlame.SEA_RADIUS;

    private ClientExodus() {}

    private static final class View {
        Vec3 offset = Vec3.ZERO;
        DynamicTexture flames;
        long sampled = Long.MIN_VALUE;
        boolean lit;

        void close() {
            if (flames != null) flames.close();
        }

        // Query only the synchronized blocks in a stopped shot's footprint. No
        // synthetic ground fire on protected terrain, under water or when fire is disabled.
        boolean sample(ExodusFlameEntity shot) {
            var level = shot.level();
            if (level.getGameTime() == sampled) return lit;
            sampled = level.getGameTime();
            if (flames == null) flames = new DynamicTexture(2 * R + 1, 2 * R + 1, true);
            var pixels = flames.getPixels();
            var origin = shot.blockPosition();
            var cell = new BlockPos.MutableBlockPos();
            lit = false;
            for (int z = -R; z <= R; z++) for (int x = -R; x <= R; x++) {
                int code = 0;
                if (x * x + z * z <= R * R) {
                    cell.setWithOffset(origin, x, 0, z);
                    if (level.hasChunkAt(cell)) for (int y = 0; y <= R; ++y) {
                        cell.setY(origin.getY() - y);
                        var state = level.getBlockState(cell);
                        if (state.isAir()) continue;
                        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) code = 1 + y;
                        break;
                    }
                }
                pixels.setPixelRGBA(x + R, z + R, 0xff000000 | code);
                lit |= code != 0;
            }
            if (lit) flames.upload();
            return lit;
        }
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof ExodusFlameEntity shot)
            SHOTS.put(shot, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof ExodusFlameEntity shot) {
            var view = SHOTS.remove(shot);
            if (view != null) view.close();
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SHOTS.values().forEach(View::close);
        SHOTS.clear();
        ExodusVolume.release();
    }

    public static Vec3 offset(ExodusFlameEntity shot, float partial) {
        var view = SHOTS.get(shot);
        return view == null ? Vec3.ZERO : view.offset;
    }

    private static double age(ExodusFlameEntity shot, float partial) {
        return Math.max(0, shot.level().getGameTime() - shot.launched() + (double) partial);
    }

    public static double radius(ExodusFlameEntity shot, float partial) {
        return .16 + (ExodusFlame.RADIUS - .16) * smooth(age(shot, partial) / 3);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var level = mc.level;
        for (var shot : SHOTS.keySet()) {
            if (shot.stopped() >= 0 || shot.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 64 * 64)
                continue;
            var motion = shot.getDeltaMovement();
            int count = ClientWater.budget(7);
            for (int i = 0; i < count; ++i) {
                var p = shot.position().offsetRandom(level.random, 3f);
                var v = motion.scale(-.14 - level.random.nextDouble() * .18);
                level.addParticle(i < 2 ? ParticleTypes.SMOKE : ParticleTypes.SMALL_FLAME,
                        p.x, p.y, p.z, v.x, v.y + .08, v.z);
            }
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            for (var entry : SHOTS.entrySet()) {
                var shot = entry.getKey();
                var view = entry.getValue();
                view.offset = Vec3.ZERO;
                double t = age(shot, partial);
                if (t >= 3 || shot.stopped() >= 0 || !(shot.getOwner() instanceof Player p)) continue;
                var palm = p == mc.player && FirstPersonCastEffects.localView()
                        ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                        : CastAnchor.hand(p, partial, ClientChant.pose(p, partial));
                view.offset = palm.subtract(p.getEyePosition(partial)).scale(1 - smooth(t / 3));
            }
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Vec3 eye = camera.getPosition();
        for (var player : mc.level.players()) {
            if (player != camera.getEntity() || camera.isDetached()) palm(event, player, partial, false);
        }
        for (var entry : SHOTS.entrySet()) {
            var shot = entry.getKey();
            if (shot.level() != mc.level || shot.distanceToSqr(eye) > 128 * 128) continue;
            var view = entry.getValue();
            int seed = shot.getUUID().hashCode() & 255;
            var centre = shot.getPosition(partial).add(view.offset).subtract(eye);
            if (shot.stopped() < 0) {
                double t = age(shot, partial);
                double tail = 3.8 * smooth((t - 3) / 8);
                ExodusVolume.draw(mc, centre, radius(shot, partial), t, shot.getDeltaMovement().normalize(),
                        tail, seed, 1, null);
            } else {
                double t = Math.max(0, mc.level.getGameTime() - shot.stopped() + (double) partial);
                if (t < 7) {
                    var down = Vec3.atBottomCenterOf(shot.base()).subtract(eye);
                    ExodusVolume.draw(mc, centre.lerp(down, smooth(t / 7)), ExodusFlame.RADIUS * (1 - smooth(t / 7)),
                            t, new Vec3(0, -1, 0), .62, seed, 1 - smooth(t / 7), null);
                }
                if (view.sample(shot)) {
                    var origin = Vec3.atBottomCenterOf(shot.blockPosition()).subtract(eye);
                    ExodusVolume.draw(mc, origin, R, t, Vec3.ZERO, -1, seed,
                            1 - smooth((t - 18) / (ExodusFlame.AFTERGLOW_TICKS - 18)), view.flames);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void local(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER && FirstPersonCastEffects.localView())
            palm(event, Minecraft.getInstance().player, event.getPartialTick().getGameTimeDeltaPartialTick(false), true);
    }

    private static void palm(RenderLevelStageEvent event, Player player, float partial, boolean first) {
        if (!ClientChant.exodus(player) || player.isSpectator() || !player.isAlive()) return;
        double p = ClientChant.progress(player, partial);
        if (p <= 0) return;
        var point = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
        double warmth = smooth(p * 5);
        double swell = .34 + .37 * smooth(p * 2) - .21 * smooth((p - .55) / .15) + .5 * smooth((p - .72) / .25);
        double radius = (first ? .135 : .49 * player.getScale()) * warmth * swell;
        ExodusVolume.draw(Minecraft.getInstance(), point.subtract(event.getCamera().getPosition()), radius,
                p * ClientChant.duration(player), new Vec3(0, -1, 0), .72, player.getId() & 255, warmth, null);
    }
}
