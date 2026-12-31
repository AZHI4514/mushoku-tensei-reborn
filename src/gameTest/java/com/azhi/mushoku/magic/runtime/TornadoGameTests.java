package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.Tornado;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class TornadoGameTests {
    private static final BlockPos CENTRE = new BlockPos(13, 10, 14);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WindCaster"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.TORNADO));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTRE)).add(0, 3, 0));
        h.setBlock(CENTRE.below(), Blocks.STONE);
        p.setXRot(90);
        return p;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "tornado_aim")
    public static void aimAndPaymentAreAuthoritative(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var old = TornadoWeather.Weather.capture(level);
        PlayerChants.start(p, SpellMode.TREE);
        h.assertTrue(!PlayerChants.active(p), "Foreign Alt mode accepted");
        PlayerMana.set(p, 49);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Started without 50 mana");
        PlayerMana.fill(p);
        PlayerChants.start(p);
        advance(p, 399);
        PlayerChants.interrupt(p);
        p.setXRot(-90);
        PlayerChants.start(p);
        advance(p, 400);
        p.setXRot(90);
        h.setBlock(CENTRE.above(7), Blocks.GLASS);
        PlayerChants.start(p, SpellMode.SNOW);
        advance(p, 400);
        h.setBlock(CENTRE.above(7), Blocks.AIR);
        Vec3 origin = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        Vec3 exact = origin.add(0, 48.0 - p.getEyeHeight(), 0);
        p.setPos(exact.add(0, .001, 0));
        PlayerChants.start(p);
        advance(p, 400);
        h.assertTrue(!TornadoView.of(level).active() && old.equals(TornadoWeather.Weather.capture(level))
                && p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.WIND) == 0,
                "Cancellation, miss, 48.001 blocks or glass roof changed weather, mana or mastery");

        p.setPos(exact);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.SONIC_BOOM));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.SONIC_BOOM), true);
        PlayerChants.start(p, SpellMode.RAIN);
        advance(p, 399);
        PlayerChants.start(p, SpellMode.THUNDER);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(PlayerChants.active(p) && !TornadoView.of(level).active(), "Started before 400 ticks");
        advance(p, 1);
        var sky = TornadoView.of(level);
        h.assertTrue(sky.mode() == SpellMode.RAIN && level.isRaining() && !level.isThundering()
                && sky.origin().distanceTo(origin) < .00001 && level.getBlockState(h.absolutePos(CENTRE.below())).is(Blocks.STONE)
                && p.getData(PlayerMana.MANA) == 50 && PlayerSpells.current(p).mastery(Spell.School.WIND).full() == 1,
                "Lost exact 48-block ground, locked mode or single payment");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        advance(p, 160);
        h.assertTrue(Spell.SONIC_BOOM.equals(PlayerSpells.current(p).selected()) && p.getData(PlayerMana.MANA) == 35
                && PlayerSpells.current(p).mastery(Spell.School.WIND).full() == 2 && TornadoView.of(level) == sky,
                "Switch during recovery lost weather or shared wind practice");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Changing spells cleared Tornado recovery");
        TornadoWeather.get(level).update(level, sky.born() + Tornado.LIFETIME);
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "tornado_weather")
    public static void crossBiomeWeatherAndRecastRestoreFirstSky(GameTestHelper h) {
        var p = caster(h);
        var other = caster(h);
        var level = h.getLevel();
        var before = TornadoWeather.Weather.capture(level);
        var saved = new TornadoWeather.Weather(0, 7123, 4111, true, false, .77f, .23f);
        var pos = h.absolutePos(CENTRE);
        var weather = TornadoWeather.get(level);
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var first = level.getBiome(pos);
        try {
            saved.apply(level, TornadoView.NONE);
            var from = pos.offset(-7, -7, -7);
            var to = pos.offset(7, 7, 7);
            FillBiomeCommand.fill(level, from, to, biomes.getHolderOrThrow(Biomes.DESERT));
            h.assertTrue(!level.getBiome(pos).value().hasPrecipitation(), "Expected a dry test column");
            h.assertTrue(TornadoWeather.cast(p, SpellMode.RAIN) && level.isRainingAt(pos), "No rain in desert");
            h.setBlock(CENTRE.above(6), Blocks.GLASS);
            h.assertTrue(!level.isRainingAt(pos), "Rain went through glass");
            h.setBlock(CENTRE.above(6), Blocks.AIR);
            h.assertTrue(TornadoWeather.cast(other, SpellMode.SNOW) && level.isRaining() && !level.isRainingAt(pos)
                    && !level.isThundering(), "Snow is wet rain");
            level.tickPrecipitation(pos);
            h.assertTrue(level.getBlockState(pos).is(Blocks.SNOW), "Forced snow failed to accumulate on warm stone");
            h.setBlock(CENTRE, Blocks.AIR);
            FillBiomeCommand.fill(level, from, to, biomes.getHolderOrThrow(Biomes.SNOWY_PLAINS));
            h.assertTrue(level.getBiome(pos).value().getPrecipitationAt(pos) == Precipitation.SNOW, "Cold column absent");
            h.assertTrue(TornadoWeather.cast(p, SpellMode.THUNDER) && level.isThundering() && level.isRainingAt(pos),
                    "Cold biome failed to receive thunder rain");
            level.tickPrecipitation(pos);
            h.assertTrue(level.getBlockState(pos).isAir(), "Thunder rain left snow in a cold biome");
            h.assertTrue(TornadoWeather.cast(other, SpellMode.CLEAR) && !level.isRaining() && !level.isThundering(),
                    "Clear failed to remove thunder");
            var sky = TornadoView.of(level);
            var copy = TornadoWeather.load(weather.save(new CompoundTag(), level.registryAccess()));
            ((TornadoView.Sky) level).mushokuSetTornado(TornadoView.NONE);
            level.setWeatherParameters(0, 1, true, true);
            copy.update(level, sky.born() + 959);
            h.assertTrue(sky.equals(TornadoView.of(level)) && !level.isRaining() && !level.isThundering(),
                    "Reload lost or shortened the paid override");
            copy.update(level, sky.born() + 960);
            h.assertTrue(!TornadoView.of(level).active() && saved.equals(TornadoWeather.Weather.capture(level)),
                    "Recast or reload replaced the original weather or its independent timers");
            h.assertTrue(copy.save(new CompoundTag(), level.registryAccess()).isEmpty(), "Expired weather persisted");
        } finally {
            weather.update(level, level.getGameTime() + 960);
            before.apply(level, TornadoView.NONE);
            FillBiomeCommand.fill(level, pos.offset(-7, -7, -7), pos.offset(7, 7, 7), first);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "tornado_sync", timeoutTicks = 180)
    public static void lateViewersAndShorterModesKeepOneClock(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WIND,
                new ChantMastery(THRESHOLD, THRESHOLD, 0)));
        PlayerChants.start(p, SpellMode.SNOW);
        advance(p, 159);
        h.assertTrue(!TornadoView.of(level).active(), "Shortened mode was early");
        advance(p, 1);
        var initial = TornadoView.of(level);
        h.assertTrue(initial.mode() == SpellMode.SNOW && PlayerSpells.current(p).mastery(Spell.School.WIND)
                .shortened() == THRESHOLD + 1, "Shortened mode did not finish");
        var received = new ArrayList<TornadoView>();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SkyObserver"));
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof TornadoView v)
                    received.add(v);
            }
        };
        h.runAfterDelay(39, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Short cooldown ended early");
            TornadoWeather.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            TornadoWeather.changed(new PlayerEvent.PlayerChangedDimensionEvent(viewer, Level.NETHER, level.dimension()));
            h.assertTrue(received.equals(List.of(initial, initial)), "Late viewer replaced, missed or restarted sky");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                TornadoView.CODEC.encode(buf, initial);
                h.assertTrue(initial.equals(TornadoView.CODEC.decode(buf)) && !buf.isReadable(), "Lost mode or origin");
            } finally {
                buf.release();
            }
        });
        h.runAfterDelay(40, () -> {
            PlayerChants.start(p, SpellMode.RAIN);
            advance(p, 10);
            PlayerChants.interrupt(p);
            var sky = TornadoView.of(level);
            h.assertTrue(sky.mode() == SpellMode.RAIN && sky.born() == initial.born() + 40
                    && p.getData(PlayerMana.MANA) == 0 && PlayerSpells.current(p).mastery(Spell.School.WIND).silent() == 1,
                    "Silent release failed to replace the old clock or settle once");
            PlayerMana.fill(p);
        });
        h.runAfterDelay(139, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown ended early");
        });
        h.runAfterDelay(140, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Silent cooldown exceeded 100 ticks");
            PlayerChants.interrupt(p);
            TornadoWeather.get(level).update(level, level.getGameTime() + 960);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "tornado_limits", timeoutTicks = 200)
    public static void skyScopeSupportLightAndEntitySafety(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h);
        var pos = h.absolutePos(CENTRE);
        var pig = h.spawn(EntityType.PIG, CENTRE.above(2));
        pig.setNoAi(true);
        pig.setNoGravity(true);
        var start = pig.position();
        var light = pos.east(7);
        level.setBlockAndUpdate(light.below(), Blocks.GLOWSTONE.defaultBlockState());
        var world = level.getServer();
        var rule = level.getGameRules().getRule(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT);
        int limit = rule.get();
        h.assertTrue(TornadoWeather.cast(p, SpellMode.SNOW), "Could not start snow");
        for (var dimension : List.of(Level.NETHER, Level.END)) {
            var away = world.getLevel(dimension);
            var player = new FakePlayer(away, new GameProfile(UUID.randomUUID(), "Away"));
            SpellTestContent.prepareCaster(player);
            SpellCommands.grant(player, SpellData.catalog().find(Spell.TORNADO));
            PlayerChants.start(player, SpellMode.CLEAR);
            advance(player, 400);
            h.assertTrue(!TornadoView.of(away).active() && player.getData(PlayerMana.MANA) == 100
                    && PlayerSpells.current(player).practice(Spell.School.WIND) == 0
                    && TornadoView.of(level).mode() == SpellMode.SNOW, "Other dimension changed world weather or paid");
        }
        level.resetWeatherCycle();
        h.succeedWhen(() -> {
            h.assertTrue(level.getGameTime() - TornadoView.of(level).born() >= 8, "Waiting for weather reset");
            h.assertTrue(level.getBrightness(LightLayer.BLOCK, light) >= 10, "No lit test surface");
            h.assertTrue(level.isRaining() && TornadoView.of(level).mode() == SpellMode.SNOW,
                    "Vanilla weather reset ended Tornado early");
            h.assertTrue(pig.position().distanceTo(start) < .001 && pig.getHealth() == pig.getMaxHealth(),
                    "Tornado moved or harmed an entity");
            h.assertTrue(!level.getBiome(light).value().shouldSnow(level, light), "Snow ignored strong light");
            h.assertTrue(!level.getBiome(pos).value().shouldSnow(level, pos.above(3)), "Snow suspended in air");
            try {
                rule.set(0, world);
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.tickPrecipitation(pos);
                h.assertTrue(level.getBlockState(pos).isAir(), "Snow ignored the accumulation rule");
            } finally {
                rule.set(limit, world);
            }
            TornadoWeather.get(level).update(level, level.getGameTime() + Tornado.LIFETIME);
        });
    }
}
