package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class SpellBook extends Item {
    private final Spell.School school;
    private final String spellId;

    public SpellBook(Properties properties, Spell.School school, String spellId) {
        super(properties);
        this.school = school;
        this.spellId = spellId;
    }

    public Spell.School school() { return school; }
    public String spellId() { return spellId; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader && !PlayerChants.active(reader)) {
            PacketDistributor.sendToPlayer(reader, new SpellUiPackets.Open(hand, BuiltInRegistries.ITEM.getKey(this)));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}
