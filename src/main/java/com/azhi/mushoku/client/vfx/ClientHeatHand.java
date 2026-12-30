package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.fire.HeatHand;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.HeatHandView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientHeatHand {
    private ClientHeatHand() {}

    @SubscribeEvent public static void receive(HeatHandView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !level.dimension().location().equals(view.dimension())) return;
        view.melted().ifPresent(pos -> steam(level, pos));
    }

    private static void steam(ClientLevel level, BlockPos pos) {
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos.getCenter()) > 32 * 32)
            return;
        int count = ClientWater.budget(42);
        double offset = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double angle = offset + 2.4 * i;
            double radius = HeatHand.MELT_RADIUS * .9 * Math.sqrt((i + .5) / count);
            double x = Math.cos(angle), z = Math.sin(angle);
            var kind = switch (i % 3) {
                case 0 -> ParticleTypes.CLOUD;
                case 1 -> ParticleTypes.SNOWFLAKE;
                default -> ParticleTypes.SPLASH;
            };
            level.addParticle(kind, pos.getX() + .5 + x * radius, pos.getY() + .35 + .5 * level.random.nextDouble(),
                    pos.getZ() + .5 + z * radius, .024 * x, .04 + .054 * level.random.nextDouble(), .024 * z);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var player : mc.level.players()) {
            if (!ClientChant.heatHand(player)) continue;
            double progress = ClientChant.progress(player, partial);
            if (progress < 0) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (!player.isAlive() || player.isSpectator() || player.isInvisibleTo(mc.player)
                    || player.distanceToSqr(camera.getPosition()) > 48 * 48
                    || (first && !FirstPersonCastEffects.localView())) continue;
            double heat = CastingPose.smooth(progress * 2) * (.4 + .6 * progress);
            double age = progress * ClientChant.duration(player);
            if (heat < .01) continue;
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double radius = (first ? .137 : .275 * player.getScale()) * (.72 + .28 * heat);
            // The first-person arm renders after the world. Keep the luminous edge above
            // the knuckles even when the player looks down to clear a thin snow layer.
            var offset = first ? new Vec3(camera.getUpVector()).scale(radius * .62)
                    .add(new Vec3(camera.getLookVector()).scale(radius * .25)) : new Vec3(0, radius * .24, 0);
            var origin = hand.subtract(camera.getPosition()).add(offset);
            FireVolume.warmth(mc, origin, radius, age, heat, first, player.getUUID().hashCode() & 255);
        }
    }
}
