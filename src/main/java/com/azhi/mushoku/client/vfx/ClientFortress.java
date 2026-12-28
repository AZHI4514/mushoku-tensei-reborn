package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.FortressFooting.Support;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.earth.EarthMotion;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.core.earth.LancePlan;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.client.vfx.FortressFooting.BLOCK_SYNC_TICKS;
import static com.azhi.mushoku.client.vfx.FortressFooting.RIDER_SYNC_TICKS;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFortress {
    private static final Map<UUID, View> VIEWS = new HashMap<>();
    private static final int RETRACT = 9;

    private ClientFortress() {}

    private static final class View {
        final EarthDust.Surface surface;
        final EarthCollision barrier;
        final FortressFooting footing;
        EarthRise rise;
        long received;
        boolean continued;

        View(EarthRise rise, ClientLevel level) {
            this.rise = rise;
            this.surface = new EarthDust.Surface(rise);
            this.received = level.getGameTime();
            this.barrier = new EarthCollision(level, rise);
            this.footing = rise.lance() ? null : new FortressFooting(rise.origin().getY(),
                    rise.columns().stream().filter(c -> !c.roof()).map(c -> {
                        var pos = rise.position(c, 0);
                        return new FortressFooting.Pillar(pos.getX(), pos.getZ(), c);
                    }).toList());
            barrier.update(received - rise.born());
        }

        void finish(EarthRise end, ClientLevel level) {
            rise = end;
            received = level.getGameTime();
            if (rise.phase() == Phase.INTERRUPTED) {
                barrier.close();
            } else {
                // Seat riders before the real blocks can push them sideways. The client's
                // level clock may still be several ticks behind the completion packet.
                barrier.update(rise.motionTicks());
                if (rise.lance()) {
                    level.playLocalSound(rise.origin(), SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, .8f, .7f, false);
                } else {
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

        boolean drawsBlocks(long now) {
            if (rise.lance()) return solid(now);
            return rise.phase() != Phase.COMPLETED || FortressFooting.afterCompletion(now - received) == Support.VIRTUAL;
        }

        boolean done(long now) {
            return switch (rise.phase()) {
                case CHANTING -> now - rise.born() > rise.duration() + 20L;
                case COMPLETED -> {
                    if (!rise.lance()) yield FortressFooting.afterCompletion(now - received) == Support.EXPIRED;
                    yield continued ? !solid(now) : now - received >= EarthMotion.DUST_TICKS;
                }
                case INTERRUPTED -> now - received >= RETRACT;
            };
        }
    }

    // The dispatcher already scopes the pose to one entity. Never push across a
    // cancellable event: Post can be skipped. Recompute the inverse without shared
    // stack state so nested renders don't affect each other or the debug hitbox.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void beforeRider(RenderLivingEvent.Pre<?, ?> event) { renderLift(event, 1); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void afterRider(RenderLivingEvent.Post<?, ?> event) { renderLift(event, -1); }

    private static void renderLift(RenderLivingEvent<?, ?> event, int sign) {
        if (VIEWS.isEmpty()) return;
        var entity = event.getEntity();
        var level = Minecraft.getInstance().level;
        if (level == null || entity.level() != level || entity.isControlledByLocalInstance()
                || entity.isPassenger() || entity.isVehicle() || entity.isSpectator()
                || entity.noPhysics || !entity.isAlive()) return;
        // LevelRenderer interpolates xOld/yOld/zOld, not the just-received packet position.
        double t = 1.0 - event.getPartialTick();
        var box = entity.getBoundingBox().move((entity.xOld - entity.getX()) * t,
                (entity.yOld - entity.getY()) * t, (entity.zOld - entity.getZ()) * t);
        long now = level.getGameTime();
        double dy = 0;
        for (var view : VIEWS.values()) {
            var rise = view.rise;
            if (view.footing == null || rise.phase() == Phase.INTERRUPTED
                    || (rise.phase() == Phase.CHANTING && now - rise.born() > rise.motionTicks() + RIDER_SYNC_TICKS)
                    || !rise.origin().closerToCenterThan(box.getCenter(), 12)) continue;
            var body = new FortressFooting.Body(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            double progress = rise.progress(view.age(now + (double) event.getPartialTick()));
            var cursor = new BlockPos.MutableBlockPos();
            dy = Math.max(dy, view.footing.lift(body, progress, rise.phase() == Phase.COMPLETED,
                    c -> view.drawsBlocks(now) || level.getBlockState(rise.position(c, c.top() - 1))
                            .is(EarthPlacement.material(rise, c, c.top() - 1).getBlock()),
                    (x, y, z) -> !level.getBlockState(cursor.set(x, y, z)).canBeReplaced()));
        }
        if (dy > 0) event.getPoseStack().translate(0, sign * dy, 0);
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
                            && old.rise.origin().above(LancePlan.HEIGHT).equals(rise.origin())) old.continued = true;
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

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void supportLocalRider(ClientTickEvent.Pre event) {
        if (VIEWS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        for (var view : VIEWS.values()) {
            if (view.rise.lance() && view.rise.phase() == Phase.CHANTING)
                view.barrier.supportLanceRider(mc.player);
        }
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
            if (rise.lance() && rise.phase() == Phase.COMPLETED && now - view.received < RIDER_SYNC_TICKS) {
                supportRiders(level, rise);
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

    // A late position update can put local or remote feet just inside the
    // settled block. Correct only that overlap, while the top still exists.
    private static void supportRiders(ClientLevel level, EarthRise rise) {
        for (var c : rise.columns()) {
            var top = rise.position(c, c.top());
            var edge = new AABB(top).move(0, -.5, 0);
            if (!level.getBlockCollisions(null, new AABB(top.below())).iterator().hasNext()) continue;
            for (var e : level.getEntities((Entity) null, edge,
                    e -> !e.isSpectator() && !e.isPassenger() && !e.noPhysics)) {
                var feet = e.getBoundingBox();
                double dy = top.getY() - feet.minY;
                if (dy <= 0 || dy > .5 || level.getBlockCollisions(e, feet.move(0, dy, 0)).iterator().hasNext()) continue;
                e.setPos(e.getX(), e.getY() + dy, e.getZ());
            }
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
            if (c.z() != 0) x = Math.copySign(x, c.z());
            if (c.x() != 0) z = Math.copySign(z, c.x());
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
        long gameTime = mc.level.getGameTime();
        double now = gameTime + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera().getPosition();
        for (var view : VIEWS.values()) {
            var rise = view.rise;
            boolean visible = view.drawsBlocks(gameTime);
            if (!rise.lance() && !visible) continue;
            var foot = rise.origin().below(rise.stem());
            if (!rise.origin().closerToCenterThan(camera, 72) && !foot.closerToCenterThan(camera, 72)) continue;
            double age = view.age(now);
            double fade = view.fade(now);
            if (solid) {
                // Match the same previous-to-current tick that vanilla interpolates for riders.
                double blockAge = rise.lance() && rise.phase() != Phase.COMPLETED ? age - 1 : age;
                if (visible) drawBlocks(mc, camera, rise, rise.progress(blockAge) * fade, !view.solid(gameTime));
            } else if (!view.continued && foot.closerToCenterThan(camera, 72)) {
                EarthDust.draw(mc, camera, rise, view.surface, age, fade);
            }
        }
    }

    private static void drawBlocks(Minecraft mc, Vec3 camera, EarthRise rise, double progress, boolean missingOnly) {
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
                var material = EarthPlacement.material(rise, c, y);
                // The final visual bridge only fills cells still waiting for the terrain update.
                if (missingOnly && mc.level.getBlockState(rise.position(c, y)).is(material.getBlock())) continue;
                pose.pushPose();
                pose.translate(plate.x() - camera.x - outset, worldY - camera.y, plate.z() - camera.z - outset);
                float width = scale + (float) (2 * outset);
                pose.scale(width, scale, width);
                mc.getBlockRenderer().renderSingleBlock(material, pose, buffers, light,
                        OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                pose.popPose();
            }
        }
        buffers.endBatch(type);
    }
}
