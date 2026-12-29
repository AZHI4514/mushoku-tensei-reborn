package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Administrator spell grants, permission level 2:
 * {@code /mushoku spell learn <players> <spell>} and {@code /mushoku spell learn <players> all}.
 * The only way to learn a spell. Grants preserve existing practice and bar assignments.
 */
public final class SpellCommands {
    private static final String KEY = "commands." + Mushoku.MOD_ID + ".spell.";
    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
            id -> Component.translatableWithFallback(KEY + "unknown", "Unknown spell: " + id, id));

    private SpellCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mushoku")
                .then(MasteryCommands.tree())
                .then(Commands.literal("spell").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("learn")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.literal("all")
                                                .executes(SpellCommands::learnAll))
                                        .then(Commands.argument("spell", ResourceLocationArgument.id())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                        SpellData.catalog().all().stream().map(Spell::id), builder))
                                                .executes(SpellCommands::learnOne))))));
    }

    /** Accepts the full ID or, for this mod's spells, just the path (e.g. water_cumulonimbus). */
    static Spell resolve(ResourceLocation id) {
        var catalog = SpellData.catalog();
        var spell = catalog.find(id.toString());
        if (spell == null && id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE))
            spell = catalog.find(Mushoku.MOD_ID + ":" + id.getPath());
        return spell;
    }

    private static int learnOne(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var id = ResourceLocationArgument.getId(context, "spell");
        var spell = resolve(id);
        if (spell == null) throw UNKNOWN.create(id.toString());
        int learned = 0;
        for (var player : EntityArgument.getPlayers(context, "players")) {
            boolean added = grant(player, spell);
            learned += added ? 1 : 0;
            var name = Component.translatable(spell.name());
            context.getSource().sendSuccess(() -> Component.translatableWithFallback(KEY + (added ? "learned" : "already"),
                    player.getScoreboardName() + (added ? " learned " : " already knows ") + spell.id(), player.getDisplayName(), name), true);
        }
        return learned;
    }

    private static int learnAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        int total = 0;
        for (var player : players) {
            int added = 0;
            for (var spell : SpellData.catalog().all()) if (grant(player, spell)) added++;
            total += added;
            int count = added;
            context.getSource().sendSuccess(() -> Component.translatableWithFallback(KEY + "all",
                    player.getScoreboardName() + " learned " + count + " spells", player.getDisplayName(), count), true);
        }
        return total;
    }

    /** Learns one spell for one player and refreshes their book and panel. True when it was new to them. */
    static boolean grant(ServerPlayer player, Spell spell) {
        var before = PlayerSpells.current(player);
        var after = before.grant(spell, SpellData.catalog());
        if (after == before) return false;
        player.setData(PlayerSpells.KNOWN, after);
        PlayerSpells.sync(player);
        return true;
    }
}
