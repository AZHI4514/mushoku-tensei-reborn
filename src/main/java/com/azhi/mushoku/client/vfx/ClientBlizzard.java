package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Blizzard;
import com.azhi.mushoku.magic.runtime.BlizzardBurst;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The spell's mesh is deterministic. Only the extra flecks at actual hits use vanilla particles. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientBlizzard {
    private static final Map<UUID, Spray> SPRAYS = new HashMap<>();
    private static final ResourceLocation POWDER = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/blizzard/powder.png");
    private static final int DRIFT = 23;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.47, .82, .32).normalize();

    private ClientBlizzard() {}

    @SubscribeEvent public static void receive(BlizzardBurst.Received event) {
        var level = Minecraft.getInstance().level;
        var packet = event.burst;
        if (level == null || !packet.dimension().equals(level.dimension().location())
                || level.getGameTime() - packet.born() >= Blizzard.END + DRIFT) return;
        SPRAYS.computeIfAbsent(packet.id(), id -> new Spray(packet));
        for (var point : packet.impacts()) {
            int n = ClientWater.budget(10);
            for (int i = 0; i < n; i++) {
                var v = new Vec3(Math.cos(i * 2.4), .3 + i * .13, Math.sin(i * 2.4)).scale(.15);
                level.addParticle(ParticleTypes.SNOWFLAKE, point.x, point.y, point.z, v.x, v.y, v.z);
            }
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) SPRAYS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) SPRAYS.values().removeIf(s -> level.getGameTime() - s.born >= Blizzard.END + DRIFT);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + (double) partial;
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var p : mc.level.players()) {
            double progress = ClientChant.blizzardProgress(p, partial);
            if (progress <= 0 || p.isInvisibleTo(mc.player)) continue;
            boolean local = p == mc.player && FirstPersonCastEffects.localView();
            Vec3 palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(p, partial, ClientChant.pose(p, partial));
            gather(canvas, p, partial, palm, progress, local);
        }
        for (var spray : SPRAYS.values()) spray.fly(canvas, mc.level, now);
        buffers.endBatch(type);
        if (SPRAYS.isEmpty()) return;
        var powder = StormRenderTypes.SHEET.apply(POWDER);
        var out = buffers.getBuffer(powder);
        for (var spray : SPRAYS.values()) spray.drift(canvas, out, now);
        buffers.endBatch(powder);
    }

    private static void gather(WaterCanvas c, Player player, float partial, Vec3 palm, double progress, boolean local) {
        double turn = progress * 11;
        double gather = Blizzard.growth(progress);
        double scale = local ? .17 : player.getScale() * .35;
        for (int i = 0; i < 6; i++) {
            double a = turn + i * Math.PI / 3;
            Vec3 dir = new Vec3(Math.cos(a), i == 0 ? 3 : 1.1, Math.sin(a)).normalize();
            double length = scale * (i == 0 ? 1 : .67) * gather;
            crystal(c, palm.add(dir.scale(length)), dir, length, a, .96);
        }
        var center = player.getPosition(partial).add(0, player.getBbHeight() * .49, 0);
        double unfurl = smooth((progress - .93) / .07);
        for (int i = 0; i < 22; i++) {
            double f = smooth((progress - .14 - (i * 7 % 22) * .027) * 4);
            if (f == 0) continue;
            double a = i * 2.399963 + turn * .44;
            double height = Math.sin(i * 1.87 + turn * .7);
            var outward = new Vec3(Math.cos(a), height * .37, Math.sin(a));
            Vec3 tip = center.add(outward.scale(.68 + .21 * f + .21 * unfurl)).add(0, .28 * height, 0);
            Vec3 axis = outward.add(0, .82 * (1 - unfurl), 0).normalize();
            double length = f * gather * (.36 + .13 * Math.cos(i * 1.7));
            crystal(c, tip, axis, length, a + turn, f * (local ? .58 : .94));
        }
    }

    private static final class Spray {
        final long born;
        final Vec3 origin;
        final Ray[] rays = new Ray[Blizzard.SHARDS];
        long traced = Long.MIN_VALUE;

        Spray(BlizzardBurst packet) {
            born = packet.born();
            origin = packet.origin();
            double turn = packet.id().hashCode() * .001;
            for (int i = 0; i < rays.length; i++) rays[i] = new Ray(Blizzard.shard(i, turn));
        }

        void fly(WaterCanvas c, ClientLevel level, double now) {
            double age = now - born;
            boolean trace = traced != level.getGameTime();
            traced = level.getGameTime();
            for (Ray ray : rays) {
                var shape = ray.shape;
                // A delayed shard can launch between frames. Clip the whole tick before
                // testing its current age, so even its first visible frame respects cover.
                double endOfStep = traced - born + 1 - shape.delay();
                if (trace && !ray.blocked && endOfStep > 0) {
                    ray.trace(level, origin, Blizzard.radius(endOfStep));
                }
                double t = age - shape.delay();
                if (t < 0) continue;
                double after = t - ray.flight();
                if (after >= 5) continue;
                double distance = Math.min(Blizzard.radius(t), ray.stop);
                Vec3 tip = origin.add(ray.axis.scale(distance));
                if (after < 0) {
                    double length = Math.min(distance * .65, shape.length() * (.76 + .46 * smooth(t / 7)));
                    // Fade only individual shards that pass through the eye. The rest of the
                    // spray, including the caster's forward view, stays visible.
                    double along = Math.clamp(tip.subtract(c.camera).dot(ray.axis), 0, length);
                    double clearance = tip.subtract(ray.axis.scale(along)).distanceTo(c.camera) - .22 * length;
                    double visible = smooth((clearance - .05) / .2);
                    if (visible < .01) continue;
                    crystal(c, tip, ray.axis, length, shape.roll() + t * .115, .98 * visible);
                    Vec3 rear = tip.subtract(ray.axis.scale(length));
                    c.line(rear, rear.subtract(ray.axis.scale(Math.min(.62, distance * .24))), .015, 0xb6e9f9, .33 * visible);
                } else {
                    // Chips kick back towards the incident side, then drop into the snow.
                    double spread = .1 + after * .072;
                    var base = tip.subtract(ray.axis.scale(spread)).add(0, -.02 * after * after, 0);
                    for (int j = 0; j < 3; j++) {
                        double angle = shape.roll() + j * 2.094;
                        Vec3 offset = c.up.scale(Math.sin(angle)).add(c.right.scale(Math.cos(angle)));
                        c.drop(base.add(offset.scale(spread)), .063 * (1 - after / 5), 0xd1f3ff, .94);
                    }
                }
            }
        }

        void drift(WaterCanvas c, VertexConsumer out, double now) {
            double age = now - born;
            for (int i = 0; i < rays.length; i++) {
                var ray = rays[i];
                if (Math.abs(ray.axis.y) > .18) continue;
                double t = age - ray.shape.delay() - 2;
                if (t <= 0) continue;
                double life = ray.flight() + DRIFT - 2;
                double alpha = .47 * smooth(t / 7) * smooth((life - t) / 16);
                if (alpha < .01) continue;
                double r = Math.min(ray.stop * .93, Blizzard.radius(t * .76));
                double swell = smooth(t / 17);
                Vec3 pos = origin.add(ray.axis.scale(r)).add(0,
                        -.21 + swell * (.47 + .28 * Math.sin(i + .22 * t)), 0).subtract(c.camera);
                alpha *= smooth((pos.length() - .65) / 2);
                if (alpha < .01) continue;
                double size = (.51 + 1.75 * swell) * (.94 + .27 * Math.cos(i * 2.31));
                double angle = .22 * Math.sin(i * 1.77 + t * .13);
                Vec3 x = c.right.add(c.up.scale(angle)).scale(size);
                Vec3 y = c.up.subtract(c.right.scale(angle)).scale(size * .62);
                int tint = i % 3 == 0 ? 0x9fcded : 0xe2faff;
                puff(out, pos.subtract(x).add(y), 0, 0, tint, alpha);
                puff(out, pos.subtract(x).subtract(y), 0, 1, tint, alpha);
                puff(out, pos.add(x).subtract(y), 1, 1, tint, alpha);
                puff(out, pos.add(x).add(y), 1, 0, tint, alpha);
            }
        }
    }

    private static final class Ray {
        final Blizzard.Shard shape;
        final Vec3 axis;
        boolean blocked;
        double stop = Blizzard.RANGE;

        Ray(Blizzard.Shard shard) {
            shape = shard;
            axis = new Vec3(shard.x(), shard.y(), shard.z());
        }

        double flight() { return stop * Blizzard.FLIGHT / Blizzard.RANGE; }

        void trace(ClientLevel level, Vec3 origin, double distance) {
            var result = level.clip(new ClipContext(origin, origin.add(axis.scale(distance)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (result.getType() != HitResult.Type.MISS) {
                stop = origin.distanceTo(result.getLocation());
                blocked = true;
            } else if (distance >= Blizzard.RANGE) blocked = true;
        }
    }

    private static void puff(VertexConsumer out, Vec3 v, float u, float t, int rgb, double alpha) {
        out.addVertex((float) v.x, (float) v.y, (float) v.z).setUv(u, t)
                .setColor(rgb >> 16, rgb >> 8 & 255, rgb & 255, (int) (255 * alpha));
    }

    /** An off-centre point, broad shoulder and short fractured base. Adapted from Crystal Bloom's cb_frame. */
    private static void crystal(WaterCanvas c, Vec3 tip, Vec3 axis, double length, double roll, double opacity) {
        if (length < .004) return;
        double width = length * (.18 + .04 * Math.sin(roll * .23));
        var side = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : UP).normalize();
        var across = side.cross(axis);
        var shoulder = tip.subtract(axis.scale(.69 * length));
        var butt = tip.subtract(axis.scale(length)).add(across.scale(width * .29));
        Vec3 previous = null;
        for (int i = 0; i <= 6; i++) {
            double angle = roll + i * Math.PI / 3;
            var ridge = shoulder.add(side.scale(Math.cos(angle) * width)).add(across.scale(Math.sin(angle) * width * .83));
            if (previous != null) {
                facet(c, tip, previous, ridge, opacity, false);
                facet(c, butt, ridge, previous, opacity, true);
            }
            previous = ridge;
        }
    }

    private static void facet(WaterCanvas c, Vec3 peak, Vec3 a, Vec3 b, double alpha, boolean root) {
        Vec3 n = b.subtract(peak).cross(a.subtract(peak)).normalize();
        if (n.dot(c.camera.subtract(peak)) <= 0) return;
        double light = n.dot(LIGHT);
        int rgb = light > .67 ? 0xf2ffff : light > .28 ? 0xbcebf9 : light > -.15 ? 0x79bdd8
                : light > -.58 ? 0x548daf : 0x355879;
        c.quad(peak, b, a, peak, rgb, alpha);
        if (!root && light > -.18) {
            c.quad(peak, b, b.lerp(a, .105), peak, 0xf6ffff, alpha);
        }
    }
}
