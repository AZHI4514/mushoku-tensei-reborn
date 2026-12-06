package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import net.minecraft.server.level.ServerPlayer;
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

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) PlayerSpells.read(serverPlayer, school, spellId);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}
