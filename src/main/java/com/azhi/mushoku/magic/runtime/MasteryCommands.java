package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;

/** /mushoku mastery get|set|reset <player> <school> [full|shortened|silent|all <count>]. */
final class MasteryCommands {
    private static final String KEY = "commands." + Mushoku.MOD_ID + ".mastery.";
    private static final SimpleCommandExceptionType BUSY = new SimpleCommandExceptionType(
            Component.translatableWithFallback(KEY + "busy", "Wait for the current cast to finish."));

    private MasteryCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> tree() {
        var get = Commands.argument("player", EntityArgument.player());
        var set = Commands.argument("player", EntityArgument.player());
        var reset = Commands.argument("player", EntityArgument.player());
        for (var school : Spell.School.values()) {
            var name = id(school);
            get.then(Commands.literal(name).executes(ctx -> report(ctx, school)));
            reset.then(Commands.literal(name).executes(ctx -> edit(ctx, school, old -> ChantMastery.EMPTY)));
            var target = Commands.literal(name);
            for (var mode : ChantMode.values()) {
                target.then(Commands.literal(id(mode)).then(Commands.argument("count", LongArgumentType.longArg(0))
                        .executes(ctx -> edit(ctx, school,
                                old -> old.withCount(mode, LongArgumentType.getLong(ctx, "count"))))));
            }
            target.then(Commands.literal("all").then(Commands.argument("count", LongArgumentType.longArg(0))
                    .executes(ctx -> {
                        long count = LongArgumentType.getLong(ctx, "count");
                        return edit(ctx, school, old -> new ChantMastery(count, count, count));
                    })));
            set.then(target);
        }
        return Commands.literal("mastery").requires(source -> source.hasPermission(2))
                .then(Commands.literal("get").then(get))
                .then(Commands.literal("set").then(set))
                .then(Commands.literal("reset").then(reset));
    }

    private static String id(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }

    private static int edit(CommandContext<CommandSourceStack> context, Spell.School school,
                            UnaryOperator<ChantMastery> change) throws CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "player");
        if (PlayerChants.busy(player)) throw BUSY.create();
        var progress = PlayerSpells.current(player);
        player.setData(PlayerSpells.KNOWN, progress.withMastery(school, change.apply(progress.mastery(school))));
        PlayerSpells.sync(player);
        report(context, school);
        return 1;
    }

    private static int report(CommandContext<CommandSourceStack> context, Spell.School school) throws CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "player");
        var mastery = PlayerSpells.current(player).mastery(school);
        String fallback = "%1$s · %2$s | total %3$s | full %4$s | shortened %5$s | silent %6$s"
                + " | goal %7$s | default %8$s | training %9$s";
        context.getSource().sendSuccess(() -> Component.translatableWithFallback(KEY + "report", fallback,
                player.getScoreboardName(), label("school", school), mastery.total(), mastery.full(), mastery.shortened(),
                mastery.silent(), ChantMastery.THRESHOLD, label("chantmode", mastery.automatic()),
                label("chantmode", mastery.training())), false);
        return (int) Math.min(Integer.MAX_VALUE, mastery.total());
    }

    private static Component label(String group, Enum<?> value) {
        return Component.translatableWithFallback("magic." + Mushoku.MOD_ID + "." + group + "." + id(value), id(value));
    }
}
