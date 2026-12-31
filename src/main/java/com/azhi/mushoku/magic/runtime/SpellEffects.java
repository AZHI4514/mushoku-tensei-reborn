package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

public final class SpellEffects {
    private static final Map<String, Predicate<ServerPlayer>> EFFECTS = new ConcurrentHashMap<>();
    static {
        register(Spell.HEALING, PlayerChants::activateHealing);
        register(Spell.EX_HEALING, PlayerChants::activateHealing);
        register(Spell.PHYSICAL_SHIELD, PlayerChants::activateConfinement);
        register(Spell.CONFINEMENT, PlayerChants::activateConfinement);
        register(Spell.WATER_SHIELD, WaterShieldEntity::raise);
        register(Spell.ICE_SMASH, IceSmashEntity::launch);
        register(Spell.ICE_BLADE, IceBladeCast::activate);
        register(Spell.WATER_ARROW, WaterArrowEntity::launch);
        register(Spell.WATER_EFFECT, WaterBallEntity::launch);
        register(Spell.TORNADO, PlayerChants::activateTornado);
        register(Spell.WATER_CANNON, WaterCannonEntity::launch);
        register(Spell.SONIC_BLAST, SonicBlastEntity::launch);
        register(Spell.ROCK_BULLET, RockBulletEntity::launch);
        register(Spell.SANDSTORM, SandstormField::activate);
        register(Spell.HEDGEHOG, EarthHedgehogEntity::launch);
        register(Spell.EXODUS, ExodusFlameEntity::launch);
        register(Spell.ICE_LANCE, IceLanceEntity::launch);
        register(Spell.ICICLE_BREAK, IcicleBreakEntity::launch);
        register(Spell.ICICLE_EDGE, IcicleEdgeEntity::launch);
        register(Spell.ICE_PILLAR, IcePillarData::activate);
        register(Spell.BLIZZARD_EFFECT, BlizzardStorm::launch);
        register(Spell.SQUALL, PlayerChants::activateStorm);
        register(Spell.STORM_EFFECT, PlayerChants::activateStorm);
        register(Spell.LIGHTNING_EFFECT, PlayerChants::activateLightning);
        register(Spell.ICICLE_FIELD, IcicleFieldCast::activate);
        register(Spell.ABSOLUTE_ZERO, AbsoluteZeroCast::activate);
        register(Spell.ICE_FORTRESS, IceFortressCast::activate);
        register(Spell.WATER_SPLASH, WaterSplashCast::activate);
        register(Spell.WATERFALL, Waterfalls::activate);
        register(Spell.FLOOD, FloodFlush::launch);
        register(Spell.DEEP_MIST_EFFECT, DeepMistField::activate);
        register(Spell.FORTRESS_EFFECT, PlayerChants::activateFortress);
        register(Spell.LANCE_EFFECT, PlayerChants::activateLance);
        register(Spell.HEAT_HAND, HeatHandCast::activate);
        register(Spell.SONIC_BOOM, SonicBoomEntity::launch);
        register(Spell.WIND_BLAST, WindBlastCast::activate);
        register(Spell.FLAME_SLICE, FlameSliceEntity::launch);
        register(Spell.FLAMETHROWER, FlamethrowerEntity::launch);
        register(Spell.STONE_CANNON, StoneCannonEntity::launch);
        register(Spell.PILLAR, EarthPillarEntity::launch);
        register(Spell.BURNING_PLACE_EFFECT, BurningPlace::ignite);
        register(Spell.FIREBALL_EFFECT, FireballEntity::launch);
        register(Spell.EX_FLAME_EFFECT, ExFlameEntity::launch);
    }
    private SpellEffects() {}

    public static void register(String id, Predicate<ServerPlayer> effect) {
        if (EFFECTS.putIfAbsent(id, effect) != null) throw new IllegalStateException("Duplicate spell effect " + id);
    }

    static boolean contains(String id) { return EFFECTS.containsKey(id); }
    static boolean cast(Spell spell, ServerPlayer caster) { return EFFECTS.get(spell.effect()).test(caster); }
}
