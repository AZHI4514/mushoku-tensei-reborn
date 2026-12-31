package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.azhi.mushoku.magic.runtime.EarthPillarEntity;
import com.azhi.mushoku.magic.core.earth.RockBullet;
import com.azhi.mushoku.magic.runtime.RockBulletEntity;
import com.azhi.mushoku.magic.runtime.EarthHedgehogEntity;
import com.azhi.mushoku.magic.runtime.StoneCannonEntity;
import com.azhi.mushoku.magic.runtime.ExFlameEntity;
import com.azhi.mushoku.magic.runtime.ExodusFlameEntity;
import com.azhi.mushoku.magic.runtime.FlameSliceEntity;
import com.azhi.mushoku.magic.runtime.FlamethrowerEntity;
import com.azhi.mushoku.magic.runtime.SonicBlastEntity;
import com.azhi.mushoku.magic.runtime.FireballEntity;
import com.azhi.mushoku.magic.runtime.WaterShieldEntity;
import com.azhi.mushoku.magic.runtime.IceSmashEntity;
import com.azhi.mushoku.magic.runtime.IcicleBreakEntity;
import com.azhi.mushoku.magic.runtime.SonicBoomEntity;
import com.azhi.mushoku.magic.runtime.IceLanceEntity;
import com.azhi.mushoku.magic.runtime.IcicleEdgeEntity;
import com.azhi.mushoku.magic.runtime.WaterArrowEntity;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import com.azhi.mushoku.magic.runtime.WaterCannonEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final String WATER_BALL_ID = "water_ball";
    public static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Mushoku.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<WaterBallEntity>> WATER_BALL =
            TYPES.register(WATER_BALL_ID, () -> EntityType.Builder
                    .<WaterBallEntity>of(WaterBallEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4) // chunks
                    .updateInterval(1)
                    .sized(EntityType.SNOWBALL.getWidth(), EntityType.SNOWBALL.getHeight())
                    .build(Mushoku.MOD_ID + ":" + WATER_BALL_ID));

    public static final DeferredHolder<EntityType<?>, EntityType<WaterArrowEntity>> WATER_ARROW =
            TYPES.register("water_water_arrow", () -> EntityType.Builder
                    .<WaterArrowEntity>of(WaterArrowEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.06f, .06f).build(Mushoku.MOD_ID + ":water_water_arrow"));

    public static final DeferredHolder<EntityType<?>, EntityType<ExFlameEntity>> EX_FLAME =
            TYPES.register("fire_ex_flame", () -> EntityType.Builder
                    .<ExFlameEntity>of(ExFlameEntity::new, MobCategory.MISC)
                    .clientTrackingRange(5).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(2, 2).build(Mushoku.MOD_ID + ":fire_ex_flame"));

    public static final DeferredHolder<EntityType<?>, EntityType<SonicBoomEntity>> SONIC_BOOM =
            TYPES.register("wind_sonic_boom", () -> EntityType.Builder
                    .<SonicBoomEntity>of(SonicBoomEntity::new, MobCategory.MISC)
                    .clientTrackingRange(5).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2f, .2f).build(Mushoku.MOD_ID + ":wind_sonic_boom"));

    public static final DeferredHolder<EntityType<?>, EntityType<FlameSliceEntity>> FLAME_SLICE =
            TYPES.register("fire_flame_slice", () -> EntityType.Builder
                    .<FlameSliceEntity>of(FlameSliceEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2f, .2f).build(Mushoku.MOD_ID + ":fire_flame_slice"));

    public static final DeferredHolder<EntityType<?>, EntityType<FlamethrowerEntity>> FLAMETHROWER =
            TYPES.register("fire_flamethrower", () -> EntityType.Builder
                    .<FlamethrowerEntity>of(FlamethrowerEntity::new, MobCategory.MISC)
                    .clientTrackingRange(5).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2f, .2f).build(Mushoku.MOD_ID + ":fire_flamethrower"));

    public static final DeferredHolder<EntityType<?>, EntityType<SonicBlastEntity>> SONIC_BLAST =
            TYPES.register("wind_sonic_blast", () -> EntityType.Builder
                    .<SonicBlastEntity>of(SonicBlastEntity::new, MobCategory.MISC)
                    .clientTrackingRange(5).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2f, .2f).build(Mushoku.MOD_ID + ":wind_sonic_blast"));

    public static final DeferredHolder<EntityType<?>, EntityType<FireballEntity>> FIREBALL =
            TYPES.register("fire_fireball", () -> EntityType.Builder
                    .<FireballEntity>of(FireballEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.5F, .5F).build(Mushoku.MOD_ID + ":fire_fireball"));

    private static final String CUMULONIMBUS_ID = "cumulonimbus";
    public static final DeferredHolder<EntityType<?>, EntityType<CumulonimbusEntity>> CUMULONIMBUS =
            TYPES.register(CUMULONIMBUS_ID, () -> EntityType.Builder
                    .<CumulonimbusEntity>of(CumulonimbusEntity::new, MobCategory.MISC)
                    .clientTrackingRange(16) // chunks: 256-block cloud radius
                    .updateInterval(20)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .sized(0.5F, 0.5F)
                    .build(Mushoku.MOD_ID + ":" + CUMULONIMBUS_ID));

    private static final String EXODUS_ID = "fire_exodus_flame";
    public static final DeferredHolder<EntityType<?>, EntityType<ExodusFlameEntity>> EXODUS =
            TYPES.register(EXODUS_ID, () -> EntityType.Builder
                    .<ExodusFlameEntity>of(ExodusFlameEntity::new, MobCategory.MISC)
                    .clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.5F, .5F) // The moving centre. The swept flame has its own spherical hit volume.
                    .build(Mushoku.MOD_ID + ":" + EXODUS_ID));

    public static final DeferredHolder<EntityType<?>, EntityType<EarthPillarEntity>> EARTH_PILLAR =
            TYPES.register("earth_pillar", () -> EntityType.Builder
                    .<EarthPillarEntity>of(EarthPillarEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(4, 4).build(Mushoku.MOD_ID + ":earth_pillar"));

    public static final DeferredHolder<EntityType<?>, EntityType<RockBulletEntity>> ROCK_BULLET =
            TYPES.register("earth_rock_bullet", () -> EntityType.Builder
                    .<RockBulletEntity>of(RockBulletEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(RockBullet.DIAMETER, RockBullet.DIAMETER).build(Mushoku.MOD_ID + ":earth_rock_bullet"));

    public static final DeferredHolder<EntityType<?>, EntityType<StoneCannonEntity>> STONE_CANNON =
            TYPES.register("earth_stone_cannon", () -> EntityType.Builder
                    .<StoneCannonEntity>of(StoneCannonEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.5F, .5F).build(Mushoku.MOD_ID + ":earth_stone_cannon"));

    public static final DeferredHolder<EntityType<?>, EntityType<EarthHedgehogEntity>> HEDGEHOG =
            TYPES.register("earth_hedgehog", () -> EntityType.Builder
                    .<EarthHedgehogEntity>of(EarthHedgehogEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.5F, .5F).build(Mushoku.MOD_ID + ":earth_hedgehog"));

    public static final DeferredHolder<EntityType<?>, EntityType<WaterShieldEntity>> WATER_SHIELD =
            TYPES.register("water_water_shield", () -> EntityType.Builder
                    .<WaterShieldEntity>of(WaterShieldEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(20).noSave().noSummon().fireImmune()
                    .sized(.1F, .1F).build(Mushoku.MOD_ID + ":water_water_shield"));

    public static final DeferredHolder<EntityType<?>, EntityType<IceSmashEntity>> ICE_SMASH =
            TYPES.register("water_ice_smash", () -> EntityType.Builder
                    .<IceSmashEntity>of(IceSmashEntity::new, MobCategory.MISC)
                    .clientTrackingRange(4).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(1, 1).build(Mushoku.MOD_ID + ":water_ice_smash"));

    public static final DeferredHolder<EntityType<?>, EntityType<IcicleBreakEntity>> ICICLE_BREAK =
            TYPES.register("water_icicle_break", () -> EntityType.Builder
                    .<IcicleBreakEntity>of(IcicleBreakEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2F, .2F).build(Mushoku.MOD_ID + ":water_icicle_break"));

    public static final DeferredHolder<EntityType<?>, EntityType<IceLanceEntity>> ICE_LANCE =
            TYPES.register("water_ice_lance", () -> EntityType.Builder
                    .<IceLanceEntity>of(IceLanceEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2F, .2F).build(Mushoku.MOD_ID + ":water_ice_lance"));

    public static final DeferredHolder<EntityType<?>, EntityType<IcicleEdgeEntity>> ICICLE_EDGE =
            TYPES.register("water_icicle_edge", () -> EntityType.Builder
                    .<IcicleEdgeEntity>of(IcicleEdgeEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(.2F, .2F).build(Mushoku.MOD_ID + ":water_icicle_edge"));

    public static final DeferredHolder<EntityType<?>, EntityType<WaterCannonEntity>> WATER_CANNON =
            TYPES.register("water_water_cannon", () -> EntityType.Builder
                    .<WaterCannonEntity>of(WaterCannonEntity::new, MobCategory.MISC)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune()
                    .sized(1, 1).build(Mushoku.MOD_ID + ":water_water_cannon"));

    private ModEntities() {}
}
