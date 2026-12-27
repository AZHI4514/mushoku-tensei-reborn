package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.earth.EarthMotion;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.runtime.ChantPackets.Phase;
import com.azhi.mushoku.magic.runtime.EarthCollision;
import com.azhi.mushoku.magic.runtime.EarthRise;
import com.azhi.mushoku.magic.runtime.EarthPlacement;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFortress {
    private static final Map<UUID, View> VIEWS = new HashMap<>();
    private static final int RETRACT = 9;
    private static final int BLOCK_SYNC_TICKS = 2;

    private ClientFortress() {}

    private static final class View {
        final EarthDust.Surface surface;
        final EarthCollision barrier;
        EarthRise rise;
        long received;
        boolean continued;

        View(EarthRise rise, ClientLevel level) {
            this.rise = rise;
            this.surface = new EarthDust.Surface(rise);
            this.received = level.getGameTime();
            this.barrier = new EarthCollision(level, rise);
            barrier.update(received - rise.born());
        }

        void finish(EarthRise end, ClientLevel level) {
            rise = end;
            received = level.getGameTime();
            if (rise.phase() == Phase.INTERRUPTED) {
                barrier.close();
            } else {
                // The completion packet can precede vanilla's chunk changes. Bridge the
                // same two ticks for physics and drawing so the player keeps footing.
                if (rise.lance()) {
                    received = Math.max(received, rise.born() + rise.duration());
                    barrier.update(level.getGameTime() - rise.born());
                    level.playLocalSound(rise.origin(), SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, .8f, .7f, false);
                } else {
                    barrier.update(rise.motionTicks());
                    level.playLocalSound(rise.origin(), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.3f, .57f, false);
                }
            }
        }

        double age(double now) {
            return switch (rise.phase()) {
                case CHANTING -> Math.max(0, now - rise.born());
                case COMPLETED -> rise.duration() + now - received;
                case INTERRUPTED -> Math.clamp(received - rise.born(), 0, rise.duration());
            };
        }

        double fade(double now) {
            return rise.phase() == Phase.INTERRUPTED ? 1 - CastingPose.smooth((now - received) / RETRACT) : 1;
        }

        boolean solid(long now) {
            return rise.phase() != Phase.COMPLETED || now - received < BLOCK_SYNC_TICKS;
        }

        boolean done(long now) {
            return switch (rise.phase()) {
                case CHANTING -> now - rise.born() > rise.duration() + 20L;
                case COMPLETED -> rise.lance() && !continued
                        ? now - received >= EarthMotion.DUST_TICKS : !solid(now);
                case INTERRUPTED -> now - received >= RETRACT;
            };
        }
    }

    @SubscribeEvent public static void receive(EarthRise.Received event) {
        var level = Minecraft.getInstance().level;
        var rise = event.rise;
        if (level == null || !rise.dimension().equals(level.dimension().location())) return;
        var view = VIEWS.get(rise.id());
        if (rise.phase() == Phase.CHANTING) {
            // Keep one plume at the original ground, including after the last stroke.
            if (rise.lance() && rise.stem() > 0) {
                for (var old : VIEWS.values()) {
                    if (old.rise.lance() && old.rise.phase() == Phase.COMPLETED
                            && old.rise.origin().above(2).equals(rise.origin())) old.continued = true;
                }
            }
            if (view == null || view.rise.phase() == Phase.INTERRUPTED)
                VIEWS.put(rise.id(), new View(rise, level));
        } else if (view != null && view.rise.phase() == Phase.CHANTING) {
            view.finish(rise, level);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        VIEWS.clear();
        EarthDust.release();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || VIEWS.isEmpty() || mc.isPaused() || !level.tickRateManager().runsNormally()) return;
        long now = level.getGameTime();
        VIEWS.values().removeIf(v -> {
            boolean done = v.done(now);
            if (done || !v.solid(now)) v.barrier.close();
            return done;
        });
        if (VIEWS.isEmpty()) EarthDust.release();
        for (var view : VIEWS.values()) {
            var rise = view.rise;
            if (rise.lance() && rise.phase() == Phase.COMPLETED && now - view.received < 6) {
                if (view.solid(now)) view.barrier.update(now - rise.born());
                if (now >= view.received) supportRemoteRiders(level, rise);
            }
            if (rise.phase() != Phase.CHANTING) continue;
            view.barrier.update(now - rise.born());
            int age = (int) view.age(now);
            if (rise.lance() ? age == 2 : age == rise.motionTicks() / 10 || age == rise.motionTicks() / 2
                    || age == rise.motionTicks() * 3 / 4) {
                level.playLocalSound(rise.origin(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1.2f, .58f, false);
            }
            var camera = mc.gameRenderer.getMainCamera().getPosition();
            if (age > rise.motionTicks() + 10 || (!rise.origin().closerToCenterThan(camera, 32)
                    && !rise.origin().below(rise.stem()).closerToCenterThan(camera, 32))) continue;
            double activity = EarthMotion.dust(age, rise.motionTicks()).force();
            int count = ClientWater.budget((int) ((rise.lance() ? 1.6 : 4) * activity));
            for (int i = 0; i < count; i++) grit(level, rise, age);
        }
    }

    // The last vanilla entity position interpolation can still be targeting a
    // point below the settled top. Only correct visible feet over actual support.
    private static void supportRemoteRiders(ClientLevel level, EarthRise rise) {
        var top = rise.origin().above(2);
        var edge = new AABB(top).expandTowards(1, 0, 1).move(0, -.5, 0);
        for (var e : level.getEntities((Entity) null, edge, e -> !e.isSpectator()
                && !e.isPassenger() && !e.isControlledByLocalInstance())) {
            var feet = e.getBoundingBox();
            if (feet.minY >= top.getY() || feet.minY < edge.minY) continue;
            var below = feet.move(0, -.001, 0);
            if (level.getBlockCollisions(e, below).iterator().hasNext())
                e.setPos(e.getX(), e.getY() + top.getY() - feet.minY, e.getZ());
        }
    }

    private static void grit(ClientLevel level, EarthRise rise, int age) {
        var random = level.random;
        Column c = rise.columns().get(random.nextInt(rise.columns().size()));
        if (c.roof()) return;
        double height = rise.lift(c, rise.progress(age));
        if (height < .05) return;
        var p = Vec3.atBottomCenterOf(rise.position(c, c.bottom()));
        double angle = random.nextDouble() * 2 * Math.PI;
        double x = Math.cos(angle), z = Math.sin(angle);
        boolean lip = random.nextInt(rise.lance() ? 2 : 4) == 0;
        if (rise.lance()) {
            // East-facing local grid: z spans world X, x spans world Z.
            x = Math.copySign(Math.abs(x), c.z() - .5);
            z = Math.copySign(Math.abs(z), c.x() - .5);
        }
        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, EarthPlacement.material(rise, c, c.top() - 1)),
                p.x + x * .62, p.y + (lip ? height : .16 - rise.stem()), p.z + z * .62,
                .18 * x, lip ? .04 : .15 + .26 * random.nextDouble(), .18 * z);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (VIEWS.isEmpty() || (!solid && event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER)) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera().getPosition();
        for (var view : VIEWS.values()) {
            var rise = view.rise;
            var foot = rise.origin().below(rise.stem());
            if (!rise.origin().closerToCenterThan(camera, 72) && !foot.closerToCenterThan(camera, 72)) continue;
            double age = view.age(now);
            double fade = view.fade(now);
            if (solid) {
                // Match the same previous-to-current tick that vanilla interpolates for riders.
                double blockAge = rise.lance() ? age - 1 : age;
                if (view.solid(mc.level.getGameTime())) drawBlocks(mc, camera, rise, rise.progress(blockAge) * fade);
            } else if (!view.continued && foot.closerToCenterThan(camera, 72)) {
                EarthDust.draw(mc, camera, rise, view.surface, age, fade);
            }
        }
    }

    private static void drawBlocks(Minecraft mc, Vec3 camera, EarthRise rise, double progress) {
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS);
        var pose = new PoseStack();
        for (var c : rise.columns()) {
            var plate = rise.plate(c, progress);
            if (plate == null) continue;
            float scale = (float) plate.size();
            int light = LevelRenderer.getLightColor(mc.level, rise.position(c, c.top()));
            // Slide the dirt skin up the whole shaft from the first footprint.
            // Settled dirt underneath remains ordinary, independently mineable terrain.
            int bottom = c.bottom() - rise.stem();
            double outset = rise.stem() == 0 ? 0 : .002;
            for (int y = bottom; y < c.top(); y++) {
                double worldY = plate.y() + y;
                if (!c.roof() && worldY + 1 <= rise.origin().getY() + bottom + .001) continue;
                if (rise.lance() && Math.abs(worldY - camera.y) > 72) continue;
                if (y < 0 && !mc.level.getBlockState(rise.position(c, y)).is(Blocks.DIRT)) continue;
                pose.pushPose();
                pose.translate(plate.x() - camera.x - outset, worldY - camera.y, plate.z() - camera.z - outset);
                float width = scale + (float) (2 * outset);
                pose.scale(width, scale, width);
                mc.getBlockRenderer().renderSingleBlock(EarthPlacement.material(rise, c, y), pose, buffers, light,
                        OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                pose.popPose();
            }
        }
        buffers.endBatch(type);
    }
}
