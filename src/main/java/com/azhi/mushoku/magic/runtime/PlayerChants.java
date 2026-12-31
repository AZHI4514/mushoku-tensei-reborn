package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Chant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.core.Mana;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
    private static final Map<UUID, Map<String, Long>> RECOVERY = new HashMap<>();
    // A shortened lance can still be rising when a new press casts a silent one 16 ticks later.
    private static final Map<UUID, List<EarthLance>> LANDING = new HashMap<>();
    private final ServerPlayer owner;
    private final Spell spell;
    private EarthLance lance;
    private final Chant chant;
    private final SpellMode mode;
    private CumulonimbusEntity formingCloud;
    private EarthRise earth;
    private EarthCollision barrier;
    private ConfinementCast confinement;
    private UUID attackTarget;
    private final Set<UUID> viewers = new HashSet<>();
    private boolean completedAwaitingRelease;

    private PlayerChants(ServerPlayer owner, Spell spell, ChantMastery mastery, SpellMode mode) {
        this.owner = owner;
        this.spell = spell;
        this.mode = mode;
        this.chant = new Chant(spell, mastery);
    }

    static void start(ServerPlayer player) {
        start(player, SpellMode.initial(PlayerSpells.current(player).selected()));
    }

    static void start(ServerPlayer player, Mode mode) { start(player, SpellMode.earth(mode)); }

    static void start(ServerPlayer player, SpellMode mode) {
        if (ACTIVE.containsKey(player.getUUID())) return;
        if (!player.isAlive() || player.isSpectator()) return;
        var progress = PlayerSpells.current(player);
        var spell = SpellData.catalog().find(progress.selected());
        if (!progress.knows(spell)) { PlayerSpells.promptForSelection(player); return; }
        // A V selection can reach the server before its reply reaches the HUD.
        // Never turn a stale fireworks request into a different spell or a damaging shot.
        if (!mode.matches(spell.id())) {
            PlayerSpells.sync(player);
            return;
        }
        if (!ConfinementCast.permitted(player, spell, null)) {
            PlayerSpells.message(player, "sealed");
            return;
        }
        var cooldowns = RECOVERY.get(player.getUUID());
        if (cooldowns != null && player.serverLevel().getGameTime() < cooldowns.getOrDefault(spell.id(), 0L)) {
            PlayerSpells.message(player, "recovering");
            return;
        }
        if (spell.rank() == Spell.Rank.GOD) return; // Requires a magic circle.
        var session = new PlayerChants(player, spell, progress.mastery(spell.school()), mode);
        int duration = session.chant.duration();
        var result = session.chant.start(player.getData(PlayerMana.MANA), player.isSpectator(), player.isAlive());
        if (result == Chant.Result.INSUFFICIENT_MANA) insufficientMana(player);
        if (result != Chant.Result.STARTED) return;
        if (Spell.CONFINEMENT.equals(spell.effect()) || Spell.PHYSICAL_SHIELD.equals(spell.effect())) {
            session.confinement = ConfinementCast.begin(player, duration, spell.effect());
            if (session.confinement == null) {
                PlayerSpells.message(player, "barrier_aim");
                return;
            }
        } else if (Spell.SQUALL.equals(spell.effect())) {
            session.formingCloud = CumulonimbusEntity.beginSquall(player, duration);
            if (session.formingCloud == null) return;
        } else if (Spell.STORM_EFFECT.equals(spell.effect())) {
            session.formingCloud = CumulonimbusEntity.begin(player, duration);
            if (session.formingCloud == null) return;
        } else if (Spell.LIGHTNING_EFFECT.equals(spell.effect())) {
            session.formingCloud = CumulonimbusEntity.beginLightning(player, duration);
            if (session.formingCloud == null) return;
        } else if (Spell.FORTRESS_EFFECT.equals(spell.effect())) {
            var form = mode == SpellMode.FORTRESS ? Mode.FORTRESS : Mode.WALL;
            session.earth = EarthFortress.begin(player, form, duration);
            if (session.earth == null) {
                PlayerSpells.message(player, "earth_blocked");
                return;
            }
            session.barrier = new EarthCollision(player.serverLevel(), session.earth);
        }
        session.attackTarget = ConfinementCast.attackTarget(player, spell);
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
            landing.removeIf(stroke -> {
                if (!player.isAlive() || player.isSpectator()) stroke.cancel();
                else stroke.tick();
                return !stroke.moving();
            });
            if (landing.isEmpty()) LANDING.remove(player.getUUID());
        }
        var session = ACTIVE.get(player.getUUID());
        if (session == null) return;
        if (session.owner != player) {
            session.finish(Phase.INTERRUPTED);
            return;
        }
        if (!session.eligible()) {
            abortAll(player);
            return;
        }
        if (session.completedAwaitingRelease) return;
        if (session.lance != null) {
            // Keep the press latched after landing. Recovery starts on release.
            session.lance.tick();
            return;
        }
        int mana = player.getData(PlayerMana.MANA);
        var result = session.chant.tick(mana);
        if (result != Chant.Result.NONE) {
            session.resolve(result, mana, false);
            return;
        }
        if (session.barrier != null) session.barrier.update(session.earth.duration() - session.chant.remainingTicks());
        session.broadcast(session.chant.remainingTicks() % 20 == 0);
    }

    private boolean eligible() {
        if (!ConfinementCast.permitted(owner, spell, confinement)) {
            PlayerSpells.message(owner, "sealed");
            return false;
        }
        if (confinement != null && !confinement.valid(owner)) {
            PlayerSpells.message(owner, "barrier_lost");
            return false;
        }
        // A completed Lightning cast can be held even after its storm has dissipated.
        return owner.isAlive() && !owner.isSpectator()
                && (completedAwaitingRelease || formingCloud == null || !formingCloud.isRemoved());
    }

    /** Default completion and early key-up share the same effect, payment and training path. */
    private void resolve(Chant.Result result, int mana, boolean released) {
        if (result == Chant.Result.INSUFFICIENT_MANA) insufficientMana(owner);
        if (result != Chant.Result.COMPLETED || !SpellEffects.cast(spell, owner)) {
            finish(Phase.INTERRUPTED);
            return;
        }
        if (Confinement.breakingAttack(spell) || Confinement.breaksShield(spell))
            ConfinementCast.breakSeal(owner, attackTarget, spell);
        if (lance != null) {
            // EarthLance takes the payment and awards practice only on landing.
            notifyViewers(Phase.COMPLETED);
            if (released) releaseLance();
            return;
        }
        PlayerMana.set(owner, Mana.spend(mana, spell.mana(), PlayerMana.cap(owner)));
        owner.setData(PlayerSpells.KNOWN, owner.getData(PlayerSpells.KNOWN).recordCast(spell, chant.mode()));
        PlayerSpells.sync(owner);
        if (Spell.LIGHTNING_EFFECT.equals(spell.effect()) && !released) {
            completedAwaitingRelease = true;
            notifyViewers(Phase.COMPLETED);
        } else {
            recover();
            finish(Phase.COMPLETED);
        }
    }

    private ChantPackets.State state(Phase phase) {
        return new ChantPackets.State(owner.getId(), phase, ResourceLocation.parse(spell.id()),
                ResourceLocation.parse(spell.effect()), chant.duration(), chant.remainingTicks(), chant.plan());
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
                if (!viewers.contains(viewer.getUUID())) {
                    if (earth != null) PacketDistributor.sendToPlayer(viewer, earth);
                    if (confinement != null) PacketDistributor.sendToPlayer(viewer, confinement.preview());
                }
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
                if (confinement != null) PacketDistributor.sendToPlayer(viewer,
                        confinement.preview().stage(ConfinementView.Stage.CANCEL));
            }
        }
        viewers.clear();
    }

    private void recover() {
        int ticks = chant.mode().timing(spell).recoveryTicks();
        if (ticks <= 0) return;
        long now = owner.serverLevel().getGameTime();
        var cooldowns = RECOVERY.computeIfAbsent(owner.getUUID(), ignored -> new HashMap<>());
        cooldowns.values().removeIf(end -> end <= now);
        cooldowns.put(spell.id(), now + ticks);
        PacketDistributor.sendToPlayer(owner, new SpellUiPackets.Cooldown(ResourceLocation.parse(spell.id()), now + ticks, ticks));
    }

    private void finish(Phase phase) {
        if (completedAwaitingRelease) recover();
        if (lance != null && phase == Phase.INTERRUPTED) lance.cancel();
        if (formingCloud != null && phase == Phase.INTERRUPTED) formingCloud.cancelFormation();
        if (barrier != null) barrier.close();
        ACTIVE.remove(owner.getUUID(), this);
        notifyViewers(phase);
    }

    static boolean activateTornado(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player && TornadoWeather.cast(player, session.mode);
    }

    static boolean activateHealing(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player
                && HealingCast.cast(player, session.mode, Spell.EX_HEALING.equals(session.spell.effect()));
    }

    static boolean activateConfinement(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session == null || session.owner != player || session.confinement == null) return false;
        if (session.confinement.finish(player)) return true;
        PlayerSpells.message(player, "barrier_lost");
        return false;
    }

    static boolean activateLance(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session == null || session.owner != player || session.lance != null) return false;
        session.lance = EarthLance.begin(player, session.spell, session.chant.mode());
        return session.lance != null;
    }

    static boolean fireworks(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        return session != null && session.owner == player && session.mode == SpellMode.FIREWORKS;
    }

    static boolean activateFortress(ServerPlayer player) {
        var session = ACTIVE.get(player.getUUID());
        if (session == null || session.owner != player || session.earth == null) return false;
        // A silent release can finish while the default 80-tick rise is still moving.
        // Bring riders to the last frame before the final occupancy/placement check.
        session.barrier.update(session.earth.motionTicks());
        return EarthFortress.activate(player, session.earth);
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

    static boolean busy(ServerPlayer player) {
        return active(player) || LANDING.containsKey(player.getUUID());
    }

    static void interrupt(ServerPlayer player) { interrupt(player, true); }

    static void interrupt(ServerPlayer player, boolean released) {
        var session = ACTIVE.get(player.getUUID());
        if (session == null || session.owner != player) return;
        if (!session.eligible()) {
            abortAll(player);
        } else if (session.lance != null) {
            if (released) session.releaseLance();
            else {
                session.recover();
                session.finish(Phase.INTERRUPTED);
            }
        } else if (session.completedAwaitingRelease) {
            session.finish(Phase.COMPLETED);
        } else if (released && player.serverLevel().tickRateManager().runsNormally()) {
            int mana = player.getData(PlayerMana.MANA);
            session.resolve(session.chant.release(mana), mana, true);
        } else {
            abortChant(player);
        }
    }

    private void releaseLance() {
        recover();
        if (lance.moving()) LANDING.computeIfAbsent(owner.getUUID(), id -> new ArrayList<>()).add(lance);
        finish(Phase.COMPLETED);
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
        if (landing != null) landing.forEach(EarthLance::cancel);
    }

    // A later interrupted chant must not cancel an already paid launch.
    private static void leave(ServerPlayer player) {
        WindBlastCast.clear(player);
        abortAll(player);
    }

    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) leave(player);
    }

    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            leave(player);
            RECOVERY.remove(player.getUUID());
        }
    }

    public static void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) leave(player);
    }
}
