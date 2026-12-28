package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.ExodusFlameEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** A shared, animated cuboid armature under the flame volume, with its own incandescent skin. */
final class ExodusFlameModel extends GeoModel<ExodusFlameEntity> {
    private static final ResourceLocation GEOMETRY = asset("geo/water_ball.geo.json");
    private static final ResourceLocation TEXTURE = asset("textures/entity/exodus_core.png");
    private static final ResourceLocation ANIMATION = asset("animations/water_ball.animation.json");

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, path);
    }

    @Override
    public ResourceLocation getModelResource(ExodusFlameEntity ball) {
        return GEOMETRY;
    }

    @Override
    public ResourceLocation getTextureResource(ExodusFlameEntity ball) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ExodusFlameEntity ball) {
        return ANIMATION;
    }

    @Override
    public RenderType getRenderType(ExodusFlameEntity ball, ResourceLocation texture) {
        return RenderType.entityTranslucentEmissive(texture);
    }
}
