package com.azhi.mushoku;

import com.azhi.mushoku.magic.runtime.ChantPackets;
import com.azhi.mushoku.magic.runtime.PlayerChants;
import com.azhi.mushoku.magic.runtime.ManaCommands;
import com.azhi.mushoku.magic.runtime.PlayerMana;
import com.azhi.mushoku.magic.runtime.PlayerSpells;
import com.azhi.mushoku.magic.runtime.SpellData;
import com.azhi.mushoku.magic.runtime.SpellUiPackets;
import com.azhi.mushoku.registry.ModEntities;
import com.azhi.mushoku.registry.ModItems;
import com.azhi.mushoku.registry.ModCreativeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(Mushoku.MOD_ID)
public final class Mushoku {
    public static final String MOD_ID = "mushoku_tensei_reborn";

    public Mushoku(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.azhi.mushoku.config.VfxPreferences.SPEC);
        com.azhi.mushoku.registry.ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModEntities.TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(SpellData::register);
        modBus.addListener(ChantPackets::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.EarthRise::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.BlizzardBurst::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.FieldBloom::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.AbsoluteZeroBurst::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.IceFortressBloom::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.FloodFront::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.StormStrikes::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.StormView::register);
        modBus.addListener(SpellUiPackets::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.vfx.WaterImpact::register);
        modBus.addListener(com.azhi.mushoku.magic.runtime.vfx.VfxCapture::register);
        NeoForge.EVENT_BUS.addListener(PlayerChants::tick);
        NeoForge.EVENT_BUS.addListener(PlayerChants::death);
        NeoForge.EVENT_BUS.addListener(PlayerChants::logout);
        NeoForge.EVENT_BUS.addListener(PlayerChants::dimensionChanged);
        PlayerSpells.register(NeoForge.EVENT_BUS);
        com.azhi.mushoku.magic.runtime.GrownTrees.register(NeoForge.EVENT_BUS);
        com.azhi.mushoku.magic.runtime.WaterFilm.register(NeoForge.EVENT_BUS);
        PlayerMana.ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(PlayerMana::onLogin);
        NeoForge.EVENT_BUS.addListener(PlayerMana::onRespawn);
        NeoForge.EVENT_BUS.addListener(ManaCommands::register);
        NeoForge.EVENT_BUS.addListener(com.azhi.mushoku.magic.runtime.SpellCommands::register);
    }
}
