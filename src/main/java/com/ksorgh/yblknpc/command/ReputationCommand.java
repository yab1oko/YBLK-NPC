package com.ksorgh.yblknpc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Collection;

/** {@code /npcrep get|set|add}. */
public final class ReputationCommand {
    private ReputationCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("npcrep")
                .requires(source -> source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get()))
                .then(Commands.literal("get")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("faction", StringArgumentType.word()).suggests(FactionCommand.FACTIONS)
                                        .executes(ReputationCommand::get))))
                .then(Commands.literal("set")
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("faction", StringArgumentType.word()).suggests(FactionCommand.FACTIONS)
                                        .then(Commands.argument("value", IntegerArgumentType.integer(Reputation.MIN, Reputation.MAX))
                                                .executes(ctx -> change(ctx, false))))))
                .then(Commands.literal("add")
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("faction", StringArgumentType.word()).suggests(FactionCommand.FACTIONS)
                                        .then(Commands.argument("value", IntegerArgumentType.integer(-20000, 20000))
                                                .executes(ctx -> change(ctx, true)))))));
    }

    private static int get(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        Faction faction = FactionCommand.faction(ctx, "faction");
        int value = Reputation.get(player, faction.id());
        ReputationTier tier = Reputation.tier(player, faction.id());
        ctx.getSource().sendSuccess(() -> Lang.cmd("reputation.get", player.getDisplayName(), FactionCommand.colored(faction), value,
                tier.displayName().copy().withStyle(style -> style.withColor(tier.color()))), false);
        return value;
    }

    private static int change(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        Faction faction = FactionCommand.faction(ctx, "faction");
        int value = IntegerArgumentType.getInteger(ctx, "value");
        for (ServerPlayer player : players) {
            if (add) {
                Reputation.add(player, faction.id(), value);
            } else {
                Reputation.set(player, faction.id(), value);
            }
        }
        if (players.size() == 1) {
            ServerPlayer player = players.iterator().next();
            int now = Reputation.get(player, faction.id());
            ctx.getSource().sendSuccess(() -> Lang.cmd("reputation.set_one", player.getDisplayName(),
                    FactionCommand.colored(faction), now), true);
        } else {
            ctx.getSource().sendSuccess(() -> Lang.cmd("reputation.set_many", players.size(), FactionCommand.colored(faction)), true);
        }
        return players.size();
    }
}
