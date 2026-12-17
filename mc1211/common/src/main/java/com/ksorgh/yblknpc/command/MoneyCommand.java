package com.ksorgh.yblknpc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.util.Lang;

/**
 * {@code /wallet} for everyone (balance, {@code deposit} carried currency, {@code withdraw} it as items),
 * {@code /npcmoney} for admins. Amounts are in the world's currency (see {@link Currency}).
 */
public final class MoneyCommand {
    private MoneyCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("wallet")
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    long money = PlayerNpcData.get(player).money();
                    ctx.getSource().sendSuccess(() -> Lang.cmd("wallet.balance", Currency.format(money), Currency.format(Currency.carried(player))), false);
                    return (int) Math.min(Integer.MAX_VALUE, money);
                })
                .then(Commands.literal("withdraw").then(Commands.argument("amount", LongArgumentType.longArg(1, 64 * 36))
                        .executes(MoneyCommand::withdraw)))
                .then(Commands.literal("deposit")
                        .executes(ctx -> deposit(ctx, Long.MAX_VALUE))
                        .then(Commands.argument("amount", LongArgumentType.longArg(1))
                                .executes(ctx -> deposit(ctx, LongArgumentType.getLong(ctx, "amount"))))));

        dispatcher.register(Commands.literal("npcmoney")
                .requires(source -> source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get()))
                .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                    long money = PlayerNpcData.get(player).money();
                    ctx.getSource().sendSuccess(() -> Lang.cmd("money.get", player.getDisplayName(), Currency.format(money)), false);
                    return (int) Math.min(Integer.MAX_VALUE, money);
                })))
                .then(Commands.literal("set").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", LongArgumentType.longArg(0)).executes(ctx -> change(ctx, false)))))
                .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", LongArgumentType.longArg()).executes(ctx -> change(ctx, true))))));
    }

    private static int change(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        long amount = LongArgumentType.getLong(ctx, "amount");
        PlayerNpcData data = PlayerNpcData.get(player);
        data.setMoney(add ? data.money() + amount : amount);
        ctx.getSource().sendSuccess(() -> Lang.cmd("money.set", player.getDisplayName(), Currency.format(data.money())), true);
        return 1;
    }

    private static int withdraw(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        long amount = LongArgumentType.getLong(ctx, "amount");
        PlayerNpcData data = PlayerNpcData.get(player);
        if (data.money() < amount) {
            ctx.getSource().sendFailure(Lang.cmd("wallet.not_enough", Currency.format(data.money())));
            return 0;
        }
        data.setMoney(data.money() - amount);
        Currency.giveItems(player, amount);
        ctx.getSource().sendSuccess(() -> Lang.cmd("wallet.withdrawn", Currency.format(amount), Currency.format(data.money())), false);
        return 1;
    }

    /** Puts carried currency items into the wallet. */
    private static int deposit(CommandContext<CommandSourceStack> ctx, long amount) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        long deposited = Currency.deposit(player, amount);
        if (deposited <= 0) {
            ctx.getSource().sendFailure(Lang.cmd("wallet.nothing_to_deposit", Currency.stack(1).getHoverName()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Lang.cmd("wallet.deposited", Currency.format(deposited),
                Currency.format(PlayerNpcData.get(player).money())), false);
        return 1;
    }
}
