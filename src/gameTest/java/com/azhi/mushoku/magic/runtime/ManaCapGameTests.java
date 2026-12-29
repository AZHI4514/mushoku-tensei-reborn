package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ManaCapGameTests {
    static ServerPlayer player(GameTestHelper h, String name) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 5, 1))));
        return player;
    }

    /** Runs a command as the player with permission level 2 and collects the feedback lines. */
    static List<String> run(ServerPlayer player, String command) {
        var lines = new ArrayList<String>();
        CommandSource sink = new CommandSource() {
            @Override public void sendSystemMessage(Component component) { lines.add(component.getString()); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        var source = new CommandSourceStack(sink, player.position(), player.getRotationVector(), player.serverLevel(), 2,
                player.getScoreboardName(), player.getDisplayName(), player.getServer(), player);
        player.getServer().getCommands().performPrefixedCommand(source, command);
        return lines;
    }

    @GameTest(template = "gametest_empty")
    public static void maxTruncatesFillRefillsAndCapSurvivesDeath(GameTestHelper h) {
        var a = player(h, "CapA");
        PlayerMana.onLogin(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(a));
        var fresh = player(h, "CapFresh");
        h.assertTrue(run(fresh, "mushoku mana get @s").equals(List.of("CapFresh: 10 / 10")), "New players must start at 10 / 10");
        h.assertTrue(run(a, "mushoku mana max @s 100").equals(List.of("CapA: 10 / 100")),
                "Raising the cap should not refill the player");
        PlayerMana.set(a, 80);
        h.assertTrue(run(a, "mushoku mana max @s 50").equals(List.of("CapA: 50 / 50")), "max did not truncate");
        PlayerMana.set(a, 10);
        h.assertTrue(run(a, "mushoku mana fill @s").equals(List.of("CapA: 50 / 50")), "fill did not refill to the cap");
        h.assertTrue(run(a, "mushoku mana set @s 999").equals(List.of("CapA: 50 / 50")), "set exceeded the cap");
        run(a, "mushoku mana max @s 0");
        run(a, "mushoku mana max @s 10000");
        h.assertTrue(PlayerMana.cap(a) == 50 && a.getData(PlayerMana.MANA) == 50, "Out-of-range cap accepted");
        PlayerMana.set(a, 7);
        var clone = player(h, "CapA");
        clone.restoreFrom(a, false);
        PlayerMana.onRespawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(clone, false));
        h.assertTrue(PlayerMana.cap(clone) == 50 && clone.getData(PlayerMana.MANA) == 50, "Death lost the cap or did not refill to it");
        run(a, "mushoku mana max @s 500");
        run(a, "mushoku mana fill @s");
        h.assertTrue(a.getData(PlayerMana.MANA) == 500, "Cap above 100 not filled");
        PlayerMana.spend(a, 80);
        h.assertTrue(a.getData(PlayerMana.MANA) == 420, "Spending above 100 was clamped to the default cap");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void lowCapCannotStartCumulonimbus(GameTestHelper h) {
        var a = player(h, "CapLow");
        a.setData(PlayerSpells.KNOWN, new com.azhi.mushoku.magic.core.SpellProgress(java.util.Map.of(Spell.STORM,
                new com.azhi.mushoku.magic.core.SpellProgress.Practice(Spell.School.WATER, 0)), Spell.STORM));
        run(a, "mushoku mana max @s 50");
        run(a, "mushoku mana fill @s");
        PlayerChants.start(a);
        h.assertTrue(!PlayerChants.active(a) && a.getData(PlayerMana.MANA) == 50, "A 50-cap player began an 80-mana chant");
        h.succeed();
    }
}
