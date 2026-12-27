package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Chant;
import com.azhi.mushoku.magic.core.Mana;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.azhi.mushoku.magic.runtime.ChantPackets.Phase;

public final class PlayerChants {
    private static final Map<UUID, PlayerChants> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> RECOVERY = new HashMap<>();
    // A paid stroke may outlast both key release and the short recovery.
    private static final Map<UUID, EarthLance> LANDING = new HashMap<>();
    private final ServerPlayer owner;
    private final Spell spell;
    private EarthLance lance;
    private final Chant chant;
    private CumulonimbusEntity formingCloud;
    private EarthRise earth;
    private EarthCollision barrier;
    private final Set<UUID> viewers = new HashSet<>();
    private boolean completedAwaitingRelease;

    private PlayerChants(ServerPlayer owner, Spell spell) {
        this.owner = owner;
        this.spell = spell;
        this.chant = new Chant(spell.mana(), spell.chantTicks());
    }

    static void start(ServerPlayer player) { start(player, Mode.WALL); }

    static void start(ServerPlayer player, Mode mode) {
        if (ACTIVE.containsKey(player.getUUID())) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (player.serverLevel().getGameTime() < RECOVERY.getOrDefault(player.getUUID(), 0L)) {
            PlayerSpells.message(player, "recovering");
            return;
        }
        var progress = PlayerSpells.current(player);
        var spell = SpellData.catalog().find(progress.selected());
        if (!progress.knows(spell)) { PlayerSpells.promptForTextbook(player); return; }
        var session = new PlayerChants(player, spell);
        var result = session.chant.start(player.getData(PlayerMana.MANA), player.isSpectator(), player.isAlive());
        if (result == Chant.Result.INSUFFICIENT_MANA) insufficientMana(player);
        if (result != Chant.Result.STARTED) return;
        if (Spell.STORM_EFFECT.equals(spell.effect())) {
            session.formingCloud = CumulonimbusEntity.begin(player, spell.chantTicks());
            if (session.formingCloud == null) return;
        } else if (Spell.LIGHTNING_EFFECT.equals(spell.effect())) {
            session.formingCloud = CumulonimbusEntity.beginLightning(player, spell.chantTicks());
            if (session.formingCloud == null) return;
        } else if (Spell.FORTRESS_EFFECT.equals(spell.effect())) {
            session.earth = EarthFortress.begin(player, mode, spell.chantTicks());
            if (session.earth == null) {
                PlayerSpells.message(player, "earth_blocked");
                return;
            }
            session.barrier = new EarthCollision(player.serverLevel(), session.earth);
        }
        ACTIVE.put(player.getUUID(), session);
        session.broadcast(true);
    }

    private static void insufficientMana(ServerPlayer player) {
        PlayerSpells.message(player, "mana");
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.serverLevel().tickRateManager().runsNormally()) return;
        var landing = LANDING.get(player.getUUID());
        if (landing != null) {
            if (!player.isAlive() || player.isSpectator()) landing.cancel();
            else landing.tick(false);
            if (!landing.moving()) LANDING.remove(player.getUUID());
        }
        var session = ACTIVE.get(player.getUUID());
        if (session == null) return;
        if (session.owner != player) {
            session.finish(Phase.INTERRUPTED);
            return;
        }
        if (session.completedAwaitingRelease) return;
        if (!player.isAlive() || player.isSpectator() || (session.formingCloud != null && session.formingCloud.isRemoved())) {
            abortAll(player);
            return;
        }
        if (session.lance != null) {
            // Exhaustion latches until release, even if mana is refilled.
            session.lance.tick(true);
            return;
        }
        int mana = player.getData(PlayerMana.MANA);
        switch (session.chant.tick(mana)) {
            case COMPLETED -> {
                if (!SpellEffects.cast(session.spell, player)) { session.finish(Phase.INTERRUPTED); return; }
                if (session.lance != null) {
                    session.notifyViewers(Phase.COMPLETED);
                    return;
                }
                PlayerMana.set(player, Mana.spend(mana, session.spell.mana(), PlayerMana.cap(player)));
                player.setData(PlayerSpells.KNOWN, player.getData(PlayerSpells.KNOWN).recordCast(session.spell));
                PlayerSpells.sync(player);
                if (Spell.LIGHTNING_EFFECT.equals(session.spell.effect())) {
                    // Keep the completed cast armed while R is held. Cooldown starts
                    // only when the client releases the chant key.
                    session.completedAwaitingRelease = true;
                    session.notifyViewers(Phase.COMPLETED);
                } else {
                    session.recover();
                    session.finish(Phase.COMPLETED);
                }
            }
            case INSUFFICIENT_MANA -> {
                insufficientMana(player);
                session.finish(Phase.INTERRUPTED);
            }
            default -> {
                if (session.barrier != null) session.barrier.update(session.earth.duration() - session.chant.remainingTicks());
                session.broadcast(session.chant.remainingTicks() % 20 == 0);
            }
        }
    }

    private ChantPackets.State state(Phase phase) {
        return new ChantPackets.State(owner.getId(), phase, ResourceLocation.parse(spell.id()),
                ResourceLocation.parse(spell.effect()), spell.chantTicks(), chant.remainingTicks());
    }

    private void broadcast(boolean refresh) {
        var nearby = new HashSet<UUID>();
        var snapshot = state(Phase.CHANTING);
        for (var viewer : owner.serverLevel().players()) {
            if (viewer.distanceToSqr(owner) > 48 * 48 && (earth == null
                    || !earth.origin().closerToCenterThan(viewer.position(), 48))) continue;
            nearby.add(viewer.getUUID());
            if (refresh || !viewers.contains(viewer.getUUID())) {
                PacketDistributor.sendToPlayer(viewer, snapshot);
                if (earth != null && !viewers.contains(viewer.getUUID())) PacketDistributor.sendToPlayer(viewer, earth);
            }
        }
        viewers.removeAll(nearby);
        notifyViewers(Phase.INTERRUPTED);
        viewers.addAll(nearby);
    }

    private void notifyViewers(Phase phase) {
        var snapshot = state(phase);
        for (UUID id : viewers) {
            var viewer = owner.serverLevel().getServer().getPlayerList().getPlayer(id);
            if (viewer != null) {
                PacketDistributor.sendToPlayer(viewer, snapshot);
                if (earth != null) PacketDistributor.sendToPlayer(viewer, earth.stage(phase));
            }
        }
        viewers.clear();
    }

    private void recover() {
        if (spell.recoveryTicks() > 0)
            RECOVERY.put(owner.getUUID(), owner.serverLevel().getGameTime() + spell.recoveryTicks());
    }

    private void finish(Phase phase) {
        if (completedAwaitingRelease) recover();
        if (lance != null && phase == Phase.INTERRUPTED) lance.cancel();
        if (formingCloud != null && phase == Phase.INTERRUPTED) formingCloud.cancelFormation();
        if (barrier != null) barrier.close();
        ACTIVE.remove(owner.getUUID(), this);
        notifyViewers(phase);
    }

    static boolean activateLance(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session == null || session.owner != player || session.lance != null) return false;
        session.lance = EarthLance.begin(player, session.spell);
        return session.lance != null;
    }

    static boolean activateFortress(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player && session.earth != null
                && EarthFortress.activate(player, session.earth);
    }

    static boolean activateStorm(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player && session.formingCloud != null
                && session.formingCloud.activate(player);
    }

    static boolean activateLightning(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player && session.formingCloud != null
                && session.formingCloud.activate(player);
    }

    static boolean active(ServerPlayer player) { return ACTIVE.containsKey(player.getUUID()); }

    static void revalidate(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session != null && !session.spell.equals(SpellData.catalog().find(session.spell.id()))) abortAll(player);
    }

    static void interrupt(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session != null && session.lance != null) {
            session.recover();
            if (session.lance.moving()) LANDING.put(player.getUUID(), session.lance);
            session.finish(Phase.COMPLETED);
        } else abortChant(player);
    }

    private static void abortChant(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session != null) {
            session.chant.interrupt();
            session.finish(Phase.INTERRUPTED);
        }
    }

    private static void abortAll(ServerPlayer player) {
        abortChant(player);
        var landing = LANDING.remove(player.getUUID());
        if (landing != null) landing.cancel();
    }

    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) abortAll(player);
    }

    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            abortAll(player);
            RECOVERY.remove(player.getUUID());
        }
    }

    public static void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) abortAll(player);
    }
}
