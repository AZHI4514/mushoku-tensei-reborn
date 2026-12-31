package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.PillarIceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Mushoku.MOD_ID);
    // Never push trapped entities out, suffocate them, melt in sunlight or drop a permanent ice item.
    public static final DeferredBlock<TransparentBlock> FIELD_ICE = BLOCKS.registerBlock("field_ice",
            TransparentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(.5F)
                    .friction(.98F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .pushReaction(PushReaction.BLOCK).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false));

    // Separate ownership lets a pillar expire without ever removing a later field or replacement block.
    public static final DeferredBlock<PillarIceBlock> PILLAR_ICE = BLOCKS.registerBlock("ice_pillar",
            PillarIceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(.5F)
                    .friction(.98F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .pushReaction(PushReaction.BLOCK).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false));

    private ModBlocks() {}
}
