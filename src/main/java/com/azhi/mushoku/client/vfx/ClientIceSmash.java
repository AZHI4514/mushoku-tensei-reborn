package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.IceSmash;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IceSmashEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientIceSmash {
    private static final Map<IceSmashEntity, View> SHOTS = new LinkedHashMap<>();
    private static final double PALM_RADIUS = .138;
    private static final int SPIRES = 23;

    private ClientIceSmash() {}

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        // Palm, block, trail and impact share a depth-tested pass.
        event.registerEntityRenderer(ModEntities.ICE_SMASH.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof IceSmashEntity ice)
            SHOTS.put(ice, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof IceSmashEntity ice) SHOTS.remove(ice);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) SHOTS.clear();
    }

    private static final class View {
        Vec3 previous, latest, offset;
        int received;
        Spire[] spires;

        Vec3 centre(IceSmashEntity shot, float partial) {
            var next = shot.getBoundingBox().getCenter();
            if (!next.equals(latest)) {
                previous = latest == null || latest.distanceToSqr(next) > 4 ? next : latest;
                latest = next;
                received = shot.tickCount;
            }
            return received == shot.tickCount ? previous.lerp(latest, partial) : latest;
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var c = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var caster : mc.level.players()) {
            double progress = ClientChant.iceSmashProgress(caster, partial);
            if (progress <= 0 || caster.isInvisibleTo(mc.player) || caster.distanceToSqr(c.camera) > 48 * 48) continue;
            boolean first = caster == event.getCamera().getEntity() && !event.getCamera().isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            Vec3 palm = palm(event, caster, partial, first);
            if (!first) palm = palm.lerp(caster.getEyePosition(partial).add(caster.getViewVector(partial)),
                    smooth((progress - .85) / .15));
            gather(c, palm, progress, first ? PALM_RADIUS : IceSmash.RADIUS * caster.getScale());
        }
        SHOTS.forEach((ice, view) -> {
            if (ice.level() != mc.level || ice.distanceToSqr(c.camera) > 64 * 64) return;
            if (ice.impactTime() < 0) {
                flight(c, event, ice, view, partial);
            } else {
                double age = Math.max(0, mc.level.getGameTime() - ice.impactTime() + (double) partial);
                if (age < IceSmash.BLOOM_TICKS) impact(c, ice, view, age);
            }
        });
        buffers.endBatch(type);
    }

    private static Vec3 palm(RenderLevelStageEvent event, Player caster, float partial, boolean first) {
        if (!first) return CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial)).add(0, .21, 0);
        return FirstPersonCastEffects.projectedWorldPalm(event, partial)
                .add(new Vec3(event.getCamera().getLookVector()).scale(.23))
                .add(new Vec3(event.getCamera().getUpVector()).scale(.15));
    }

    /** Independent tumbling pieces spiral into the block. No connected ribbons or flat drops. */
    private static void gather(WaterCanvas c, Vec3 palm, double progress, double r) {
        double freeze = smooth((progress - .27) / .64);
        IceMesh.block(c, palm, r * freeze, .52 + (1 - freeze) * 2.8, freeze);
        double gather = smooth(progress * 8) * (1 - smooth((progress - .77) / .2));
        if (gather <= 0) return;
        for (int i = 0; i < 20; i++) {
            double phase = (i * .618034 + progress * 2.1) % 1;
            double turn = i * 2.4 + progress * (5 + i % 3);
            double height = (i % 7 - 3) * .235;
            double distance = r * (.38 + freeze * .68 + 1.64 * (1 - phase));
            var p = palm.add(distance * Math.cos(turn), distance * height, distance * Math.sin(turn));
            double size = (.13 + .042 * (i % 4)) * Math.sin(phase * Math.PI);
            IceMesh.chip(c, p, r * size * gather, i * 1.4 + progress * (12 + i % 7), gather);
        }
    }

    private static void flight(WaterCanvas c, RenderLevelStageEvent event, IceSmashEntity ice, View view, float partial) {
        double age = ice.tickCount + partial;
        var centre = view.centre(ice, partial);
        var mc = Minecraft.getInstance();
        boolean local = FirstPersonCastEffects.localView() && ice.getOwner() == mc.player;
        // Capture the first palm once. Turning afterwards cannot steer an outgoing block.
        if (view.offset == null && local && age < 2 && centre.distanceToSqr(c.camera) < 10)
            view.offset = palm(event, mc.player, partial, true).subtract(centre);
        double fromHand = local && view.offset != null ? 1 - smooth(age / 3) : 0;
        if (fromHand > 0) centre = centre.add(view.offset.scale(fromHand));
        double radius = IceSmash.RADIUS + fromHand * (PALM_RADIUS - IceSmash.RADIUS);
        IceMesh.block(c, centre, radius, .52 + age * .187, 1);
        Vec3 axis = ice.getDeltaMovement().normalize();
        var u = IceMesh.tangent(axis);
        var w = axis.cross(u);
        double length = Math.min(1.44, age * .5);
        for (int i = 0; i < 8; i++) {
            double a = age * .11 + i * Math.PI / 4;
            var edge = u.scale(Math.cos(a)).add(w.scale(Math.sin(a))).scale(radius * .75);
            var start = centre.add(edge);
            var end = start.subtract(axis.scale(length * (.75 + .25 * Math.sin(i * 3.8))));
            if (end.distanceToSqr(c.camera) < .45) continue;
            c.line(start, end, .018, 0x69d4ff, .55);
            c.drop(end, .023, 0xd4faff, .94);
        }
    }

    private record Spire(Vec3 axis, double length, double roll, double delay) {}

    /** A hollow fan of long perimeter points and a shorter crown around the contact normal. */
    private static Spire[] spires(IceSmashEntity shot, Vec3 base) {
        Vec3 n = shot.normal();
        Vec3 u = IceMesh.tangent(n), w = u.cross(n);
        var result = new Spire[SPIRES];
        double turn = (shot.getId() & 63) * .23;
        for (int i = 0; i < SPIRES; i++) {
            double a = i * 2.399963 + turn;
            double lift = .18 + .80 * (i / (double) SPIRES);
            Vec3 radial = u.scale(Math.cos(a)).add(w.scale(Math.sin(a)));
            Vec3 axis = radial.scale(Math.sqrt(1 - lift * lift)).add(n.scale(lift));
            double length = 1.42 + .48 * Math.sin(i * 4.2 + turn) + .32 * (1 - lift);
            var clip = shot.level().clip(new ClipContext(base, base.add(axis.scale(length)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot));
            if (clip.getType() != HitResult.Type.MISS) length = base.distanceTo(clip.getLocation());
            result[i] = new Spire(axis, length, a, (i % 5) * .36);
        }
        return result;
    }

    private static void impact(WaterCanvas c, IceSmashEntity shot, View view, double age) {
        Vec3 base = shot.getBoundingBox().getCenter().add(shot.normal().scale(.045));
        if (view.spires == null) view.spires = spires(shot, base);
        double alpha = smooth((IceSmash.BLOOM_TICKS - age) / 7) * (.18 + .82 * smooth(base.distanceTo(c.camera) / 2));
        double flash = 1 - smooth(age / 6);
        IceMesh.block(c, base, .41 * flash, .55 + age * .21, alpha * flash);
        for (var s : view.spires) {
            double growth = IceSmash.bloom(age, s.delay);
            if (growth <= 0) continue;
            var root = base.add(s.axis.scale(.04 * growth));
            IceMesh.spike(c, root, s.axis, s.length * growth, s.roll, alpha);
            if (age < 13) {
                var chip = base.add(s.axis.scale(s.length * smooth(age / 7) * 1.22)).add(0, -.003 * age * age, 0);
                c.drop(chip, .046 * (1 - age / 13), 0xe4feff, alpha);
            }
        }
    }
}
