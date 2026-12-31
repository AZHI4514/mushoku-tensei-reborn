package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** A single unsaved multiplier shared by every storm, including the caster's own. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class StormRain {
    public static final double SPEED_MODIFIER = -0.5;
    private static final AttributeModifier HALF_SPEED = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_rain"), SPEED_MODIFIER,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    enum Exposure { DRY, THUNDERSTORM, SQUALL }

    private StormRain() {}

    @SubscribeEvent public static void tick(EntityTickEvent.Pre event) {
        var entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel)) return;
        update(entity);
        // ServerLevel ticks mounted passengers via rideTick, without a separate EntityTickEvent.
        if (entity.isVehicle()) for (var passenger : entity.getIndirectPassengers()) update(passenger);
    }

    private static void update(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return;
        var rain = living.isAlive() ? CumulonimbusEntity.exposure(living) : Exposure.DRY;
        if (rain == Exposure.SQUALL && living.getRemainingFireTicks() > 0) living.clearFire();
        setSlowed(living, rain != Exposure.DRY && !living.isSpectator()
                && !(living instanceof Player player && player.isCreative()));
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity living)
            setSlowed(living, false);
    }

    private static void setSlowed(LivingEntity living, boolean wet) {
        // Water travel applies swim speed after mixing in walking speed for Depth Strider.
        // Halve just the final factor for a wading player whose head is still in the rain.
        boolean wading = living instanceof Player && living.isInWater();
        apply(living, Attributes.MOVEMENT_SPEED, wet && !wading);
        if (living instanceof Player) apply(living, NeoForgeMod.SWIM_SPEED, wet && wading);
        if (living.getAttributes().hasAttribute(Attributes.FLYING_SPEED)) apply(living, Attributes.FLYING_SPEED, wet);
    }

    /** Ground movement already multiplies the forward input by the reduced speed.
     * Mob.setSpeed also copies that speed into the input, unlike player controls. */
    public static float walkingInput(Mob mob, float speed) {
        if (speed == 0 || !mob.onGround() || mob.isInWater() || mob.isInLava()) return speed;
        return mob.getAttributes().hasModifier(Attributes.MOVEMENT_SPEED, HALF_SPEED.id())
                ? (float) (speed / (1 + HALF_SPEED.amount())) : speed;
    }

    private static void apply(LivingEntity living, Holder<Attribute> attribute, boolean slow) {
        if (living.getAttributes().hasModifier(attribute, HALF_SPEED.id()) == slow) return;
        var speed = living.getAttribute(attribute);
        if (speed == null) return;
        if (slow) speed.addTransientModifier(HALF_SPEED);
        else speed.removeModifier(HALF_SPEED.id());
    }
}
