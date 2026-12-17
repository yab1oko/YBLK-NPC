package com.ksorgh.yblknpc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.util.Lang;

/** {@code /npcquest state|start|turnin|reset <player> <quest>}: admins look at and change a player's quests. */
public final class QuestCommand {
    private static final SuggestionProvider<CommandSourceStack> QUESTS = (ctx, builder) -> SharedSuggestionProvider.suggest(
            QuestManager.get(ctx.getSource().getServer()).all().stream().map(quest -> quest.id), builder);

    private QuestCommand() {
    }

    private enum Op { STATE, START, TURN_IN, RESET }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("npcquest")
                .requires(source -> source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get()))
                .then(op("state", Op.STATE))
                .then(op("start", Op.START))
                .then(op("turnin", Op.TURN_IN))
                .then(op("reset", Op.RESET)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name, Op op) {
        return Commands.literal(name).then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(QUESTS).executes(ctx -> run(ctx, op))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, Op op) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        String id = StringArgumentType.getString(ctx, "quest");
        Quest quest = QuestManager.get(player.server).quest(id);
        if (quest == null) {
            ctx.getSource().sendFailure(Lang.cmd("quest.unknown", id));
            return 0;
        }
        switch (op) {
            case START -> {
                if (!QuestService.start(player, quest, null)) {
                    QuestService.explainCannotStart(player, quest, null);
                }
            }
            case TURN_IN -> {
                if (!QuestService.turnInFromCommand(ctx.getSource(), player, quest)) {
                    ctx.getSource().sendFailure(Lang.msg("quest.not_ready", quest.displayTitle()));
                    return 0;
                }
            }
            case RESET -> QuestService.reset(player, id);
            default -> {
            }
        }
        ctx.getSource().sendSuccess(() -> Lang.cmd("quest.state", player.getDisplayName(), quest.displayTitle(),
                Lang.gui("quest.state." + QuestService.state(player, id).id()), QuestService.completions(player, id)), false);
        return 1;
    }
}
