package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IceBlade;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned virtual Ice Blade. The selected inventory stack is never replaced. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class IceBladeCast {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final Map<UUID, State> ACTIVE = new HashMap<>();

    private static final class State {
        final ServerPlayer owner;
        final int slot;
        final ItemStack heldStack;
        final int heldCount;
        final long started;
        final Set<UUID> struck = new HashSet<>();

        State(ServerPlayer owner) {
            this.owner = owner;
            slot = owner.getInventory().selected;
            heldStack = owner.getInventory().getItem(slot);
            heldCount = heldStack.getCount();
            started = owner.serverLevel().getGameTime();
        }

        boolean valid(long now) {
            return owner.isAlive() && !owner.isSpectator() && owner.level() instanceof net.minecraft.server.level.ServerLevel
                    && IceBlade.sameSlot(owner.getInventory().selected, slot)
                    && owner.getInventory().getItem(slot) == heldStack
                    && heldStack.getCount() == heldCount
                    && IceBlade.alive(now, started);
        }
    }

    private IceBladeCast() {}

    static boolean activate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return false;
        var state = new State(player);
        ACTIVE.put(player.getUUID(), state);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.GLASS_PLACE,
                SoundSource.PLAYERS, .65f, 1.35f);
        send(state, -1);
        return true;
    }

    static boolean active(ServerPlayer player) {
        var state = ACTIVE.get(player.getUUID());
        return state != null && state.owner == player && state.valid(player.serverLevel().getGameTime());
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = ACTIVE.get(player.getUUID());
        if (state == null || state.owner != player) return;
        long now = player.serverLevel().getGameTime();
        if (!state.valid(now)) stop(state, now);
    }

    /** Vanilla has already selected this target and checked melee reach before this event. */
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = ACTIVE.get(player.getUUID());
        if (state == null || state.owner != player) return;
        long now = player.serverLevel().getGameTime();
        if (!state.valid(now)) {
            stop(state, now);
            return;
        }
        // The virtual blade replaces the selected item's attack, while preserving the vanilla swing.
        event.setCanceled(true);
        player.swing(InteractionHand.MAIN_HAND, true);
        player.resetAttackStrengthTicker();
        Entity target = event.getTarget();
        if (!validTarget(player, target) || !IceBlade.firstHit(state.struck, target.getUUID())) return;
        var source = new DamageSource(player.serverLevel().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER), player, player);
        target.hurt(source, IceBlade.DAMAGE);
    }

    private static boolean validTarget(ServerPlayer player, Entity target) {
        if (target == null || target == player || !target.isAlive() || !target.isPickable() || target.isSpectator()) return false;
        // Reject before recording a hit, regardless of melee listener order.
        if (ConfinementData.shieldBetween(target, player.getBoundingBox().getCenter())) return false;
        if (target instanceof Player other && (other.isCreative() || !player.canHarmPlayer(other))) return false;
        return !(target instanceof LivingEntity living) || !player.isAlliedTo(living);
    }

    private static void stop(State state, long stopped) {
        if (!ACTIVE.remove(state.owner.getUUID(), state)) return;
        send(state, stopped);
        state.owner.serverLevel().playSound(null, state.owner.blockPosition(), SoundEvents.GLASS_BREAK,
                SoundSource.PLAYERS, .6f, 1.4f);
    }

    private static void send(State state, long stopped) {
        var packet = new IceBladeView(state.owner.serverLevel().dimension().location(), state.owner.getUUID(),
                state.started, stopped, state.slot);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(state.owner, packet);
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) endWithoutShatter(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) endWithoutShatter(player);
    }

    @SubscribeEvent public static void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) endWithoutShatter(player);
    }

    @SubscribeEvent public static void serverStopped(ServerStoppedEvent event) { ACTIVE.clear(); }

    private static void endWithoutShatter(ServerPlayer player) {
        var state = ACTIVE.remove(player.getUUID());
        if (state != null) send(state, player.serverLevel().getGameTime());
    }
}
