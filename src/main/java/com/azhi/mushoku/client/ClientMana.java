package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.Mana;
import com.azhi.mushoku.magic.runtime.PlayerMana;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class ClientMana {
    private ClientMana() {}

    public static Optional<Integer> current() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? Optional.empty() : player.getExistingData(PlayerMana.MANA);
    }

    /** The synced personal cap. Before the first sync the default cap is shown, matching pre-2c behavior. */
    public static int cap() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? Mana.MAX : player.getExistingData(PlayerMana.MANA_MAX).map(Mana::cap).orElse(Mana.MAX);
    }
}
