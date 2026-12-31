package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Waterfall;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.WaterfallFlow;
import com.azhi.mushoku.magic.runtime.WaterfallView;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Local fountains stay at their mouths. The carrying water and contact heights come from the world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientWaterfall {
    private static final int DEEP = 0x1168aa, SURF = 0x299bd2, LIGHT = 0x87e4f3, FOAM = 0xeaffff;
    private static final double TAU = 2 * Math.PI;
    private record Stream(WaterfallView view, WaterfallFlow flow) {}
    private static final Map<BlockPos, Stream> VIEWS = new HashMap<>();

    private ClientWaterfall() {}

    @SubscribeEvent public static void receive(WaterfallView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !view.dimension().equals(level.dimension().location())) return;
        if (!view.expired(level.getGameTime())) {
            var flow = WaterfallFlow.trace(level, view.outlet(), view.sampled() - view.start());
            VIEWS.put(view.outlet(), new Stream(view, flow));
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) VIEWS.values().removeIf(stream -> stream.view.expired(level.getGameTime()));
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) VIEWS.clear();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var c = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var player : mc.level.players()) {
            double charge = ClientChant.waterfallProgress(player, partial);
            if (charge <= 0 || player.isInvisibleTo(mc.player)) continue;
            boolean local = player == mc.player && FirstPersonCastEffects.localView();
            var hand = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double size = (local ? .115 : .24 * player.getScale()) * smooth(charge * 4);
            // A miniature cascade: three jets join at the palm and spill over its rim.
            for (int k = 0; k < 3; k++) {
                double angle = k * TAU / 3 + 3 * charge;
                var prev = hand;
                for (int i = 1; i <= 12; i++) {
                    double t = i / 12.0;
                    var p = radial(hand, angle + t * .8, size * t * .84, size * t * (3 - 3.6 * t));
                    c.line(prev, p, size * (.135 - .09 * t), k == 1 ? LIGHT : SURF, .89);
                    prev = p;
                }
                c.drop(prev, size * .11, FOAM, .93);
                double f = (charge * 9 + k * .41) % 1;
                c.drop(prev.add(0, -size * f * f * .85, 0), size * .085, LIGHT, 1 - f);
            }
        }
        long now = mc.level.getGameTime();
        for (var stream : VIEWS.values()) {
            var view = stream.view;
            if (view.expired(now) || !mc.level.hasChunkAt(view.outlet())) continue;
            long age = now - view.start();
            double time = Math.max(0, age + (double) partial);
            var flow = stream.flow;
            for (var cell : flow.cells()) {
                var pos = cell.pos();
                if (!cell.wet(age)) continue;
                boolean visible = pos.distToCenterSqr(c.camera) <= 80 * 80;
                if (!visible && !cell.sheet()) continue;
                var center = Vec3.atBottomCenterOf(pos);
                // Render a contiguous downward run only once, including the moving tail after shutoff.
                if (cell.sheet() && !wet(flow, pos.above(), age)) {
                    var below = pos.below();
                    while (wet(flow, below, age) && flow.at(below).sheet()) below = below.below();
                    boolean mouth = pos.equals(view.outlet());
                    var top = center.add(0, mouth ? .92 : cell.from() == Direction.DOWN ? 1 : .61, 0);
                    double end = below.getY() + 1;
                    if (flow.at(below.above()).bed() != WaterfallFlow.Bed.OPEN)
                        end = below.getY() + mc.level.getFluidState(below).getHeight(mc.level, below);
                    if (c.camera.distanceToSqr(top.x, Math.clamp(c.camera.y, end, top.y), top.z) <= 80 * 80)
                        pour(c, top, top.y - end, time, mouth);
                }
                if (!visible || cell.falling()) continue;
                if (pos.equals(view.outlet()) && !cell.sheet()) lip(c, center.add(0, .92, 0), time);
                if (cell.bed() == WaterfallFlow.Bed.GROUND) surface(c, flow, cell, center, age, time);
                if (cell.impact() || pos.equals(view.outlet()) && cell.bed() != WaterfallFlow.Bed.LAVA)
                    splash(c, center.add(0, cell.bed() == WaterfallFlow.Bed.POOL ? -.07 : .74, 0), time,
                            cell.bed() == WaterfallFlow.Bed.POOL ? .6 : pos.equals(view.outlet()) ? .48 : 1);
            }
        }
        buffers.endBatch(type);
    }

    private static boolean wet(WaterfallFlow flow, BlockPos pos, long age) {
        var cell = flow.at(pos);
        return cell != null && cell.wet(age);
    }

    private static double corner(WaterfallFlow flow, BlockPos pos, long age, double time) {
        double sum = 0;
        int n = 0;
        for (int x = -1; x <= 0; x++) for (int z = -1; z <= 0; z++) {
            var cell = flow.at(pos.offset(x, 0, z));
            if (cell != null && cell.wet(age)) {
                sum += cell.falling() ? .53 : cell.height();
                n++;
            }
        }
        return sum / Math.max(n, 2) + .024 * Math.sin(pos.getX() * 2.4 + pos.getZ() * 1.7 - time * .35);
    }

    private static void surface(WaterCanvas c, WaterfallFlow flow, WaterfallFlow.Cell cell,
                                Vec3 center, long age, double time) {
        var pos = cell.pos();
        var a = center.add(-.5, corner(flow, pos, age, time), -.5);
        var b = center.add(.5, corner(flow, pos.east(), age, time), -.5);
        var d = center.add(-.5, corner(flow, pos.south(), age, time), .5);
        var e = center.add(.5, corner(flow, pos.south().east(), age, time), .5);
        c.quad(a, d, e, b, cell.run() % 3 == 0 ? 0x288bc9 : 0x208dcc, .73);
        if (!wet(flow, pos.north(), age)) skirt(c, a, b);
        if (!wet(flow, pos.east(), age)) skirt(c, b, e);
        if (!wet(flow, pos.south(), age)) skirt(c, e, d);
        if (!wet(flow, pos.west(), age)) skirt(c, d, a);
        // Subtle moving highlights follow the incoming current on the actual sloped quad.
        var dir = cell.from();
        if (dir == null || dir == Direction.DOWN) return;
        double f = time / 13 - cell.delay() * .07 + pos.getX() * .43 + pos.getZ() * .67;
        f -= Math.floor(f);
        double u = .5 + dir.getStepX() * (f - .5) * .74;
        double v = .5 + dir.getStepZ() * (f - .5) * .74;
        var x = a.lerp(b, u).lerp(d.lerp(e, u), v).add(0, .017, 0);
        var y = a.lerp(b, u + .12 * dir.getStepX()).lerp(d.lerp(e, u + .12 * dir.getStepX()),
                v + .12 * dir.getStepZ()).add(0, .017, 0);
        c.line(x, y, .023, LIGHT, .75 * Math.sin(f * Math.PI));
    }

    private static void skirt(WaterCanvas c, Vec3 a, Vec3 b) {
        double base = Math.floor(Math.min(a.y, b.y));
        c.quad(a, b, new Vec3(b.x, base, b.z), new Vec3(a.x, base, a.z), DEEP, .65);
    }

    private static Vec3 radial(Vec3 center, double angle, double radius, double height) {
        return center.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
    }

    // Rolling folds at the lip, gravity-accelerated streaks below. A short fall
    // still has a readable spring at the outlet when cast on a flat surface.
    private static void pour(WaterCanvas c, Vec3 top, double length, double time, boolean mouth) {
        if (mouth) lip(c, top, time);
        if (length <= .3) return;
        shaft(c, top, length, time);
    }

    private static void lip(WaterCanvas c, Vec3 top, double time) {
        for (int i = 0; i < 16; i++) {
            double angle = TAU * i / 16, next = angle + TAU / 16;
            double h = .17 + .095 * Math.sin(time * .39 + i * 2.1);
            var a = radial(top, angle, .13, .04);
            var b = radial(top, next, .13, .04);
            for (int j = 1; j <= 6; j++) {
                double f = j / 6.0;
                double r = .13 + .42 * f;
                double y = h * 4 * f * (1 - f) - .16 * f;
                var p = radial(top, angle, r, y);
                var q = radial(top, next, r, y);
                c.quad(a, b, q, p, j == 4 ? FOAM : (i % 3 == 0 ? LIGHT : SURF), .68);
                a = p;
                b = q;
            }
        }
    }

    private static void shaft(WaterCanvas c, Vec3 top, double length, double time) {
        int pieces = Math.clamp((int) Math.ceil(length * 1.7), 2, 48);
        for (int i = 0; i < 12; i++) {
            double angle = TAU * i / 12;
            double w = TAU / 12;
            Vec3 left = radial(top, angle, .53, -.14);
            Vec3 right = radial(top, angle + w, .53, -.14);
            for (int j = 1; j <= pieces; j++) {
                double f = (double) j / pieces;
                double y = .14 + f * (length - .14);
                double r = .51 + .045 * Math.sin(i * 1.6 + Math.sqrt(y) * 6 - time * .6);
                var a = radial(top, angle, r, -y);
                var b = radial(top, angle + w, r, -y);
                c.quad(left, right, b, a, i % 4 == 2 ? DEEP : i % 3 == 0 ? LIGHT : SURF, .43);
                left = a;
                right = b;
            }
        }
        int count = Math.clamp((int) (length * 7), 10, 72);
        for (int i = 0; i < count; i++) {
            double phase = time / (4.6 * Math.sqrt(length)) + i * .61803399;
            double f = phase - Math.floor(phase);
            double depth = length * f * (.38 + .62 * f);
            double tail = Math.min(length - depth, .16 + f * .73);
            var a = radial(top, i * 2.4, .56 + .05 * Math.cos(i * 8.1), -depth);
            c.line(a, a.add(0, -tail, 0), .018 + .023 * f, i % 3 == 0 ? FOAM : LIGHT, .71);
        }
    }

    private static void splash(WaterCanvas c, Vec3 foot, double time, double intensity) {
        // Crown of short overlapping fans, with independent bubbles breaking off the rim.
        for (int i = 0; i < 24; i++) {
            double a = TAU * i / 24;
            double foam = Waterfall.foam(Math.cos(a) * 2.4 + time * .063, Math.sin(a) * 2.4 - time * .073);
            double r = .48 + .34 * foam;
            double h = (.14 + .34 * foam) * intensity;
            var crest = radial(foot, a, r, h);
            c.quad(radial(foot, a - .2, .27, 0), radial(foot, a + .2, .27, 0),
                    radial(foot, a + .16, r, h), radial(foot, a - .16, r, h), LIGHT, .77);
            c.drop(crest, .07 + foam * .069, FOAM, .87);
            double t = (time / (9.5 + 3 * Math.sin(i)) + i * .382) % 1;
            var bead = radial(foot, a, .42 + t * (1 + .33 * Math.cos(i * 1.71)),
                    intensity * t * (1 - t) * (2.1 + foam * 1.9));
            c.drop(bead, .033 + .033 * (1 - t), i % 4 == 0 ? LIGHT : FOAM, .94 - .41 * t);
        }
    }
}
