package com.azhi.mushoku.magic.core;

/** IDs identify spells across catalog reloads, saved bar slots and cooldowns. */
public record Spell(String id, String name, School school, Rank rank, int mana, int chantTicks,
                    int recoveryTicks, String activation, String effect, boolean directStudy) {
    public Spell(String id, String name, School school, Rank rank, int mana, int chantTicks,
                 int recoveryTicks, String activation, String effect) {
        this(id, name, school, rank, mana, chantTicks, recoveryTicks, activation, effect, false);
    }

    public static final String TORNADO = "mushoku_tensei_reborn:wind_tornado";
    public static final String SONIC_BLAST = "mushoku_tensei_reborn:wind_sonic_blast";
    public static final String ROCK_BULLET = "mushoku_tensei_reborn:earth_rock_bullet";
    public static final String SANDSTORM = "mushoku_tensei_reborn:earth_sandstorm";
    public static final String HEDGEHOG = "mushoku_tensei_reborn:earth_hedgehog";
    public static final String WATER_SHIELD = "mushoku_tensei_reborn:water_water_shield";
    public static final String ICE_SMASH = "mushoku_tensei_reborn:water_ice_smash";
    public static final String ICE_BLADE = "mushoku_tensei_reborn:water_ice_blade";
    public static final String WATER_ARROW = "mushoku_tensei_reborn:water_water_arrow";
    public static final String WATER = "mushoku_tensei_reborn:water_waterball";
    public static final String WATER_CANNON = "mushoku_tensei_reborn:water_water_cannon";
    public static final String WATER_EFFECT = "mushoku_tensei_reborn:water_ball";
    public static final String ICICLE_FIELD = "mushoku_tensei_reborn:water_icicle_field";
    public static final String ABSOLUTE_ZERO = "mushoku_tensei_reborn:water_absolute_zero";
    public static final String ICE_FORTRESS = "mushoku_tensei_reborn:water_ice_fortress";
    public static final String ICE_LANCE = "mushoku_tensei_reborn:water_ice_lance";
    public static final String WATER_SPLASH = "mushoku_tensei_reborn:water_splash";
    public static final String ICICLE_BREAK = "mushoku_tensei_reborn:water_icicle_break";
    public static final String ICICLE_EDGE = "mushoku_tensei_reborn:water_icicle_edge";
    public static final String ICE_PILLAR = "mushoku_tensei_reborn:water_ice_pillar";
    public static final String BLIZZARD = "mushoku_tensei_reborn:water_blizzard_storm";
    public static final String BLIZZARD_EFFECT = BLIZZARD;
    public static final String SQUALL = "mushoku_tensei_reborn:water_squall";
    public static final String STORM = "mushoku_tensei_reborn:water_cumulonimbus";
    public static final String STORM_EFFECT = "mushoku_tensei_reborn:cumulonimbus";
    public static final String LIGHTNING = "mushoku_tensei_reborn:water_lightning";
    public static final String LIGHTNING_EFFECT = "mushoku_tensei_reborn:lightning";
    public static final String WATERFALL = "mushoku_tensei_reborn:water_waterfall";
    public static final String FLOOD = "mushoku_tensei_reborn:water_flood_flush";
    public static final String DEEP_MIST = "mushoku_tensei_reborn:water_deep_mist";
    public static final String DEEP_MIST_EFFECT = DEEP_MIST;
    public static final String FORTRESS = "mushoku_tensei_reborn:earth_fortress";
    public static final String FORTRESS_EFFECT = FORTRESS;

    public static final String LANCE = "mushoku_tensei_reborn:earth_lance";
    public static final String LANCE_EFFECT = LANCE;
    public static final String STONE_CANNON = "mushoku_tensei_reborn:earth_stone_cannon";
    public static final String PILLAR = "mushoku_tensei_reborn:earth_pillar";

    public static final String HEAT_HAND = "mushoku_tensei_reborn:fire_heat_hand";
    public static final String FLAME_SLICE = "mushoku_tensei_reborn:fire_flame_slice";
    public static final String FLAMETHROWER = "mushoku_tensei_reborn:fire_flamethrower";
    public static final String BURNING_PLACE = "mushoku_tensei_reborn:fire_burning_place";
    public static final String BURNING_PLACE_EFFECT = BURNING_PLACE;

    public static final String FIREBALL = "mushoku_tensei_reborn:fire_fireball";
    public static final String FIREBALL_EFFECT = FIREBALL;

    public static final String EX_FLAME = "mushoku_tensei_reborn:fire_ex_flame";
    public static final String EX_FLAME_EFFECT = EX_FLAME;

    public static final String EXODUS = "mushoku_tensei_reborn:fire_exodus_flame";

    public static final String SONIC_BOOM = "mushoku_tensei_reborn:wind_sonic_boom";
    public static final String WIND_BLAST = "mushoku_tensei_reborn:wind_wind_blast";

    public static final String EX_HEALING = "mushoku_tensei_reborn:healing_ex_healing";
    public static final String HEALING = "mushoku_tensei_reborn:healing_healing";
    public static final String PHYSICAL_SHIELD = "mushoku_tensei_reborn:barrier_physical_shield";
    public static final String CONFINEMENT = "mushoku_tensei_reborn:barrier_confinement_barrier";

    public enum School { WATER, FIRE, WIND, EARTH, HEALING, DETOXIFICATION, DIVINE, BARRIER, SUMMONING }
    public enum Rank { BEGINNER, INTERMEDIATE, ADVANCED, SAINT, KING, EMPEROR, GOD }
    public record Cell(School school, Rank rank) {}
}
