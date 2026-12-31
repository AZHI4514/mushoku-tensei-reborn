package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets;
import com.azhi.mushoku.magic.runtime.SpellBook;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class MagicUi {
    static final KeyMapping PANEL = new KeyMapping("key.mushoku_tensei_reborn.magic_panel", GLFW.GLFW_KEY_K, "key.categories.gameplay");
    static SpellView view;
    static boolean practiceTab;

    private MagicUi() {}

    public static String selectedSpell() {
        return view == null ? null : view.selected().orElse(null);
    }

    static Component text(String key, Object... args) { return Component.translatable("ui." + Mushoku.MOD_ID + "." + key, args); }
    static Component label(Enum<?> value) {
        return Component.translatable("magic." + Mushoku.MOD_ID + "." + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT)
                + "." + value.name().toLowerCase(Locale.ROOT));
    }
    static Component title(Spell.School school) {
        return view.practice(school).title().map(rank -> (Component) Component.translatable("magic." + Mushoku.MOD_ID + ".title", label(school), label(rank)))
                .orElseGet(() -> text("untitled"));
    }
    static ChantPlan plan(SpellView.Entry entry) {
        return ChantPlan.forCaster(entry.rank(), view.practice(entry.school()).mastery());
    }

    static Component introduction(SpellView.Entry entry) {
        var chant = Component.keybind("key.mushoku_tensei_reborn.chant");
        var hint = switch (entry.id()) {
            case Spell.ICE_SMASH -> text("ice_smash_hint", chant);
            case Spell.ICE_BLADE -> text("ice_blade_hint", chant);
            case Spell.WATER_ARROW -> text("water_arrow_hint", chant);
            case Spell.WATER_SHIELD -> text("water_shield_hint", chant);
            case Spell.WATER -> text("water_hint", chant);
            case Spell.TORNADO -> text("tornado_hint", Component.keybind("key.mushoku_tensei_reborn.fortress_mode"), chant);
            case Spell.SONIC_BLAST -> text("sonic_hint", chant);
            case Spell.ROCK_BULLET -> text("rock_bullet_hint", chant);
            case Spell.SANDSTORM -> text("sandstorm_hint", chant);
            case Spell.HEDGEHOG -> text("hedgehog_hint", chant);
            case Spell.PHYSICAL_SHIELD -> text("physical_shield_hint", chant);
            case Spell.CONFINEMENT -> text("confinement_hint", chant);
            case Spell.EXODUS -> text("exodus_hint", chant);
            case Spell.ICICLE_FIELD -> text("field_hint", chant);
            case Spell.ABSOLUTE_ZERO -> text("absolute_zero_hint", chant);
            case Spell.ICE_FORTRESS -> text("ice_fortress_hint", chant);
            case Spell.WATER_CANNON -> text("water_cannon_hint", chant);
            case Spell.WATER_SPLASH -> text("splash_hint", chant);
            case Spell.ICICLE_BREAK -> text("icicle_hint", chant);
            case Spell.ICE_LANCE -> text("ice_lance_hint", chant);
            case Spell.ICICLE_EDGE -> text("edge_hint", chant);
            case Spell.ICE_PILLAR -> text("ice_pillar_hint", chant);
            case Spell.BLIZZARD -> text("blizzard_hint", chant);
            case Spell.SQUALL -> text("squall_hint", chant);
            case Spell.STORM -> text("storm_hint", chant);
            case Spell.LIGHTNING -> text("lightning_hint", chant);
            case Spell.WATERFALL -> text("waterfall_hint", chant);
            case Spell.FLOOD -> text("flood_hint", chant);
            case Spell.DEEP_MIST -> text("mist_hint", chant);
            case Spell.STONE_CANNON -> text("stone_cannon_hint", chant);
            case Spell.PILLAR -> text("pillar_hint", chant);
            case Spell.LANCE -> text("lance_hint", chant);
            case Spell.FORTRESS -> text("earth_hint", Component.keybind("key.mushoku_tensei_reborn.fortress_mode"), chant);
            case Spell.HEAT_HAND -> text("heat_hand_hint", chant);
            case Spell.SONIC_BOOM -> text("sonic_boom_hint", chant);
            case Spell.WIND_BLAST -> text("wind_blast_hint", chant);
            case Spell.FLAME_SLICE -> text("flame_slice_hint", chant);
            case Spell.FLAMETHROWER -> text("flamethrower_hint", chant);
            case Spell.BURNING_PLACE -> text("burning_hint", chant);
            case Spell.EX_HEALING -> text("ex_healing_hint", Component.keybind("key.mushoku_tensei_reborn.fortress_mode"), chant);
            case Spell.HEALING -> text("healing_hint", Component.keybind("key.mushoku_tensei_reborn.fortress_mode"), chant);
            case Spell.FIREBALL -> text("fireball_hint", Component.keybind("key.mushoku_tensei_reborn.fortress_mode"), chant);
            case Spell.EX_FLAME -> text("ex_flame_hint", chant);
            default -> text("hold_hint", chant);
        };
        return text("intro", hint);
    }

    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(PANEL); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (PANEL.consumeClick()) if (ClientChant.mayOpenMagicScreen(mc)) mc.setScreen(new MagicPanel());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        view = null;
        SpellBarHud.clear();
        practiceTab = false;
        while (PANEL.consumeClick()) { /* Discard inputs from this connection. */ }
    }

    @SubscribeEvent public static void receive(SpellUiPackets.Received event) {
        var mc = Minecraft.getInstance();
        switch (event.payload) {
            case SpellUiPackets.Cooldown cooldown -> SpellBarHud.receive(cooldown);
            case SpellUiPackets.View packet -> {
                view = packet.data();
                if (mc.screen instanceof PaperScreen screen) screen.refresh();
            }
            case SpellUiPackets.Open packet -> {
                if (ClientChant.mayOpenMagicScreen(mc) && BuiltInRegistries.ITEM.get(packet.book()) instanceof SpellBook book) {
                    mc.setScreen(new PrimerScreen(book));
                }
            }
            default -> { }
        }
    }
}
