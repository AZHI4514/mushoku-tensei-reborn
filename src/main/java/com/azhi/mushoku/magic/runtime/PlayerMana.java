package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Mana;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class PlayerMana {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Mushoku.MOD_ID);
    /** Administrator-set cap. Survives death, relogs and dimension changes; only the owner receives it. */
    public static final Supplier<AttachmentType<Integer>> MANA_MAX = ATTACHMENTS.register("mana_max",
            () -> AttachmentType.builder(() -> Mana.MAX)
                    .serialize(Codec.INT.xmap(Mana::cap, value -> value))
                    .copyOnDeath()
                    .sync((holder, recipient) -> holder == recipient, ByteBufCodecs.VAR_INT)
                    .build());
    // New players and respawned players start full at their own cap (100 unless an administrator changed it).
    public static final Supplier<AttachmentType<Integer>> MANA = ATTACHMENTS.register("mana",
            () -> AttachmentType.<Integer>builder(holder -> holder instanceof Player player ? cap(player) : Mana.MAX)
                    .serialize(Codec.INT.xmap(value -> Mana.clamp(value, Mana.MAX_CAP), value -> value))
                    .sync((holder, recipient) -> holder == recipient, ByteBufCodecs.VAR_INT)
                    .build());

    private PlayerMana() {}

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getData(MANA_MAX);
            player.getData(MANA);
        }
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getData(MANA_MAX);
            player.getData(MANA);
        }
    }

    public static int cap(Player player) {
        return Mana.cap(player.getData(MANA_MAX));
    }

    static int set(ServerPlayer player, int value) {
        int current = Mana.clamp(value, cap(player));
        player.setData(MANA, current);
        return current;
    }

    /** Sets the cap and truncates the current value if it is now above the cap. */
    static int setCap(ServerPlayer player, int requested) {
        int cap = Mana.cap(requested);
        player.setData(MANA_MAX, cap);
        set(player, player.getData(MANA));
        return cap;
    }

    static int fill(ServerPlayer player) {
        return set(player, Mana.full(cap(player)));
    }

    static int spend(ServerPlayer player, int amount) {
        return set(player, Mana.spend(player.getData(MANA), amount, cap(player)));
    }
}
