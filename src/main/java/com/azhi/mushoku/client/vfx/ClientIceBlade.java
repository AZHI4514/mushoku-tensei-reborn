package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.magic.core.IceBlade;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IceBladeView;
import net.minecraft.world.entity.HumanoidArm;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Client-only virtual blade. It never replaces or serializes the held ItemStack. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientIceBlade {
    private static final Map<UUID, IceBladeView> VIEWS = new HashMap<>();

    private ClientIceBlade() {}

    @SubscribeEvent public static void receive(IceBladeView.Received event) {
        var view = event.view;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(view.dimension())) return;
        VIEWS.put(view.caster(), view);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) VIEWS.clear();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + partial;
        var buffers = mc.renderBuffers().bufferSource();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(RenderType.debugQuads()));
        VIEWS.values().removeIf(v -> !mc.level.dimension().location().equals(v.dimension())
                || (v.stopped() >= 0 ? now - v.stopped() >= IceBlade.SHATTER_TICKS
                                     : now - v.started() >= IceBlade.DURATION_TICKS + 4));
        for (var entity : mc.level.players()) {
            if (!entity.isAlive() || entity.isInvisibleTo(mc.player)) continue;
            var view = VIEWS.get(entity.getUUID());
            double progress = ClientChant.iceBladeProgress(entity, partial);
            boolean solid = view != null && view.stopped() < 0;
            if (view == null && progress <= 0) continue;
            boolean local = entity == mc.player && FirstPersonCastEffects.localView();
            var pose = ClientChant.pose(entity, partial);
            Vec3 palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(entity, partial, pose);
            var aim = CastGeometry.look(entity.getViewYRot(partial), entity.getViewXRot(partial));
            Vec3 forward = vec(aim.forward());
            Vec3 right = vec(aim.right());
            Vec3 up = vec(aim.up());
            // Follow the phases of ItemInHandRenderer's vanilla main-hand swing. The
            // chant palm already includes arm lift, camera bob and the release pose.
            double swing = entity.getAttackAnim(partial);
            double phase = Math.sqrt(Math.max(0, swing)) * Math.PI;
            double arc = Math.sin(phase);
            int side = entity.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
            double rest = 1 - pose.lift();
            if (local) {
                if (side < 0) palm = palm.subtract(right.scale(.776 * rest));
                palm = palm.add(right.scale(side * (.06 * rest - .40 * arc)))
                        .add(up.scale(-.10 * rest + .20 * Math.sin(phase * 2)))
                        .add(forward.scale(.10 * rest + .20 * Math.sin(swing * Math.PI)));
            } else {
                palm = palm.add(forward.scale(.56 * arc)).add(up.scale(.48 * arc))
                        .add(right.scale(-side * .34 * arc));
            }
            Vec3 axis = forward.scale(.59 + .32 * arc).add(up.scale(.81 - .91 * arc))
                    .add(right.scale(side * (.04 - .72 * arc))).normalize();
            Vec3 across = right.subtract(axis.scale(axis.dot(right))).normalize();
            Vec3 normal = across.cross(axis);
            if (solid || progress > 0) {
                double grow = solid ? 1 : smooth(Math.min(1, progress));
                double scale = local ? .76 : 1;
                IceBladeMesh.draw(canvas, palm, axis, across, normal, IceBlade.BLADE_LENGTH * grow * scale,
                        IceBlade.BLADE_WIDTH * Math.sqrt(grow) * scale, .96);
            } else {
                double age = Math.max(0, now - view.stopped());
                double fade = 1 - smooth(age / IceBlade.SHATTER_TICKS);
                for (int i = 0; i < 24; i++) {
                    Vec3 centre = palm.add(axis.scale((i + .5) / 24 * IceBlade.BLADE_LENGTH * (local ? .76 : 1)));
                    IceBladeMesh.fragment(canvas, centre, across, normal, age, i, fade);
                }
            }
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    private static Vec3 vec(CastGeometry.Vector v) { return new Vec3(v.x(), v.y(), v.z()); }
}
