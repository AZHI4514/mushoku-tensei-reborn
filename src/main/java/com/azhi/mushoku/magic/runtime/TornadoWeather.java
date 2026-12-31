package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.Tornado;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Suspend one natural weather cycle, even across recasts by different players and world reloads. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class TornadoWeather extends SavedData {
    private static final Factory<TornadoWeather> FACTORY = new Factory<>(TornadoWeather::new,
            (tag, lookup) -> load(tag));
    private TornadoView view = TornadoView.NONE;
    private Weather original;

    static TornadoWeather get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_tornado");
    }

    record Weather(int clear, int rain, int thunder, boolean raining, boolean thundering,
                   float rainLevel, float thunderLevel) {
        static Weather capture(ServerLevel level) {
            var data = (ServerLevelData) level.getLevelData();
            return new Weather(data.getClearWeatherTime(), data.getRainTime(), data.getThunderTime(),
                    data.isRaining(), data.isThundering(), level.getRainLevel(1),
                    level.thunderLevel);
        }

        void apply(ServerLevel level, TornadoView sky) {
            level.setWeatherParameters(clear, rain, raining, thundering);
            ((ServerLevelData) level.getLevelData()).setThunderTime(thunder);
            level.setRainLevel(rainLevel);
            level.setThunderLevel(thunderLevel);
            ((TornadoView.Sky) level).mushokuSetTornado(sky);
            for (var player : level.players()) send(player, level, sky);
        }
    }

    static boolean cast(ServerPlayer caster, SpellMode mode) {
        var level = caster.serverLevel();
        if (!mode.matches(Spell.TORNADO)) return false;
        if (level.dimension() != Level.OVERWORLD) {
            PlayerSpells.message(caster, "tornado_world");
            return false;
        }
        Vec3 eye = caster.getEyePosition();
        var end = eye.add(caster.getLookAngle().normalize().scale(Tornado.RANGE + 1e-7));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        var pos = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP || hit.isInside()
                || !level.getWorldBorder().isWithinBounds(pos)
                || level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1
                || !level.canSeeSky(pos.above())) {
            PlayerSpells.message(caster, "tornado_aim");
            return false;
        }
        var weather = get(level);
        if (!weather.view.active()) weather.original = Weather.capture(level);
        weather.view = new TornadoView(mode, hit.getLocation(), level.getGameTime());
        weather.force(level);
        weather.setDirty();
        return true;
    }

    private void force(ServerLevel level) {
        boolean rain = view.mode() != SpellMode.CLEAR;
        boolean thunder = view.mode() == SpellMode.THUNDER;
        // Keep vanilla timers beyond the last forced tick, including when weather cycling is disabled.
        int ticks = Tornado.LIFETIME + 1;
        new Weather(rain ? 0 : ticks, ticks, ticks, rain, thunder, rain ? 1 : 0, thunder ? 1 : 0).apply(level, view);
    }

    void update(ServerLevel level, long now) {
        if (!view.active()) return;
        if (view.expired(now)) {
            view = TornadoView.NONE;
            original.apply(level, view);
            original = null;
            setDirty();
        } else if (TornadoView.of(level) != view || level.getLevelData().isRaining() != (view.mode() != SpellMode.CLEAR)
                || level.getLevelData().isThundering() != (view.mode() == SpellMode.THUNDER)) {
            // First tick after loading, or a vanilla reset such as sleeping through the night.
            force(level);
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
            get(level).update(level, level.getGameTime());
    }

    private static void send(ServerPlayer player, ServerLevel level, TornadoView sky) {
        player.connection.send(new ClientboundGameEventPacket(level.getLevelData().isRaining()
                ? ClientboundGameEventPacket.START_RAINING : ClientboundGameEventPacket.STOP_RAINING, 0));
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE,
                level.getRainLevel(1)));
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE,
                level.thunderLevel));
        PacketDistributor.sendToPlayer(player, sky);
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.OVERWORLD) {
            var level = player.serverLevel();
            var sky = TornadoView.of(level);
            if (sky.active()) send(player, level, sky);
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { sync(e); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { sync(e); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { sync(e); }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        if (view.active()) {
            tag.putString("Mode", view.mode().name());
            tag.putLong("Born", view.born());
            tag.putDouble("X", view.origin().x);
            tag.putDouble("Y", view.origin().y);
            tag.putDouble("Z", view.origin().z);
            tag.putInt("ClearTime", original.clear);
            tag.putInt("RainTime", original.rain);
            tag.putInt("ThunderTime", original.thunder);
            tag.putBoolean("Raining", original.raining);
            tag.putBoolean("Thundering", original.thundering);
            tag.putFloat("Rain", original.rainLevel);
            tag.putFloat("Thunder", original.thunderLevel);
        }
        return tag;
    }

    static TornadoWeather load(CompoundTag tag) {
        var data = new TornadoWeather();
        if (!tag.contains("Mode")) return data;
        var mode = SpellMode.valueOf(tag.getString("Mode"));
        if (!mode.matches(Spell.TORNADO)) return data;
        data.view = new TornadoView(mode, new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                tag.getLong("Born"));
        data.original = new Weather(tag.getInt("ClearTime"), tag.getInt("RainTime"), tag.getInt("ThunderTime"),
                tag.getBoolean("Raining"), tag.getBoolean("Thundering"), tag.getFloat("Rain"), tag.getFloat("Thunder"));
        return data;
    }
}
