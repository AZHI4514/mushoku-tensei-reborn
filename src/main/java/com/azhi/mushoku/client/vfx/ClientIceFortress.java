package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IceFortressBloom;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.vfx.ParticleBudget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Crystal accents rise along the actual top edge, so gaps and ends remain visible. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientIceFortress {
    private static final List<IceFortressBloom> BLOOMS = new ArrayList<>();
    private static final int LIFE = 24;

    private ClientIceFortress() {}

    @SubscribeEvent public static void receive(IceFortressBloom.Received event) {
        var level = Minecraft.getInstance().level;
        var bloom = event.bloom;
        if (level == null || !bloom.dimension().equals(level.dimension().location())
                || level.getGameTime() - bloom.born() >= LIFE) return;
        BLOOMS.add(bloom);
        int count = Math.min(18, ParticleBudget.available(bloom.tops().size() * 2, 0, 0, false));
        for (int i = 0; i < count && !bloom.tops().isEmpty(); i++) {
            var pos = bloom.tops().get(i % bloom.tops().size());
            level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + level.random.nextDouble(), pos.getY() + 1.02,
                    pos.getZ() + level.random.nextDouble(), bloom.side().getStepX() * .025, .12,
                    bloom.side().getStepZ() * .025);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BLOOMS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) BLOOMS.removeIf(bloom -> level.getGameTime() - bloom.born() >= LIFE);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        // Grow a small upright ridge across the palm, distinct from the field's rosette.
        for (var p : level.players()) {
            double progress = ClientChant.iceFortressProgress(p, partial);
            if (progress <= 0 || p.isInvisibleTo(mc.player)) continue;
            boolean first = p == mc.player && FirstPersonCastEffects.localView();
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(p, partial, ClientChant.pose(p, partial));
            var up = p.getUpVector(partial);
            var side = p.getViewVector(partial).cross(up);
            double scale = first ? .11 : .28 * p.getScale();
            for (int i = -2; i <= 2; i++) {
                double height = scale * (1.12 - .19 * Math.abs(i))
                        * CastingPose.smooth(progress * 2.5 - Math.abs(i) * .42);
                var root = hand.add(side.scale(i * scale * .34));
                var axis = up.add(side.scale(i * .09)).normalize();
                IceCrystal.draw(canvas, root.add(axis.scale(height)), axis, height, i + progress, .92);
            }
        }
        double now = level.getGameTime() + partial;
        for (var bloom : BLOOMS) {
            double age = now - bloom.born();
            double fade = 1 - CastingPose.smooth((age - 15) / 9);
            if (fade <= 0) continue;
            for (var top : bloom.tops()) {
                if (!level.hasChunkAt(top) || !level.getBlockState(top).is(Blocks.ICE)
                        || !level.getBlockState(top.above()).isAir()) continue;
                int sx = bloom.side().getStepX(), sz = bloom.side().getStepZ();
                int x = top.getX() - bloom.center().getX(), z = top.getZ() - bloom.center().getZ();
                double seed = Math.floorMod(top.asLong() ^ (x * 17L + z * 31L), 19) / 19.0;
                int offset = x * sx + z * sz;
                double growth = CastingPose.smooth((age - Math.abs(offset) * 1.35) / 6);
                var axis = new Vec3(sx * offset * .05, 1, sz * offset * .05).normalize();
                var root = Vec3.atBottomCenterOf(top).add(0, .94, 0);
                double length = (.60 + .44 * seed + .09 * Math.abs(offset)) * growth * fade;
                IceCrystal.draw(canvas, root.add(axis.scale(length)), axis, length, seed * 6.2, fade);
                for (int sign : new int[]{-1, 1}) {
                    var small = new Vec3(sign * sx * .35, 1, sign * sz * .35).normalize();
                    double h = length * (.47 + .15 * seed);
                    var base = root.add(sign * sx * .19, 0, sign * sz * .19);
                    IceCrystal.draw(canvas, base.add(small.scale(h)), small, h, seed * 4, fade);
                }
            }
        }
        buffers.endBatch(type);
    }
}
