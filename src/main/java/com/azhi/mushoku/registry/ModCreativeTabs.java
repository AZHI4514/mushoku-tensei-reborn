package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Mushoku.MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + Mushoku.MOD_ID + ".main"))
                    .icon(() -> ModItems.TEXTBOOKS.stream().filter(item -> item.get().spellId().equals(Spell.WATER))
                            .findFirst().orElseThrow().toStack())
                    .displayItems((parameters, output) -> ModItems.TEXTBOOKS.forEach(item -> output.accept(item.get())))
                    .build());

    private ModCreativeTabs() {}
}
