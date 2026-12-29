package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class SpellTestContent {
    static final String WIND = "mushoku_tensei_reborn:test_wind_pulse";
    static final ResourceLocation BOOK = ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "test_wind_book");

    /** Existing combat scenarios exercise a caster with a 100-point pool, not a new player. */
    static void prepareCaster(ServerPlayer player) {
        PlayerMana.setCap(player, 100);
        PlayerMana.fill(player);
    }

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.ITEM, helper -> {
            helper.register(BOOK, new SpellBook(new Item.Properties(), Spell.School.WIND, WIND));
            SpellEffects.register(WIND, caster -> {
                var target = caster.getEyePosition().add(caster.getLookAngle().scale(2));
                caster.serverLevel().sendParticles(ParticleTypes.GUST_EMITTER_SMALL, target.x, target.y, target.z, 1, 0, 0, 0, 0);
                return true;
            });
        });
    }
}
