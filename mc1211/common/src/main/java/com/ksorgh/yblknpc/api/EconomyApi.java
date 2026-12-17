package com.ksorgh.yblknpc.api;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.economy.Currency;

/**
 * The world's currency as YBLK NPC's settings define it (the coin or any item, the wallet, whether money is paid out
 * as items). Payments take carried currency first, then the wallet. Server side unless noted.
 */
public final class EconomyApi {
    public static final EconomyApi INSTANCE = new EconomyApi();

    private EconomyApi() {
    }

    /** Everything the player can pay with: carried currency and the wallet. */
    public long balance(ServerPlayer player) {
        return Currency.balance(player);
    }

    public boolean canPay(ServerPlayer player, long amount) {
        return Currency.canPay(player, amount);
    }

    /** Takes the amount (carried currency first, then the wallet); false and nothing taken if the player cannot pay. */
    public boolean pay(ServerPlayer player, long amount) {
        return Currency.pay(player, amount);
    }

    /** Gives money: to the wallet, or as currency items if the server says so (what does not fit is dropped). */
    public void give(ServerPlayer player, long amount) {
        Currency.give(player, amount);
    }

    /** Currency items the player carries; works on the client too. */
    public long carried(Player player) {
        return Currency.carried(player);
    }

    public long wallet(ServerPlayer player) {
        return Currency.wallet(player);
    }

    /** "5 × Emerald"; works on the client too, with the server's currency. */
    public Component format(long amount) {
        return Currency.format(amount);
    }

    /** Whether the stack is the currency; works on the client too. */
    public boolean isCurrency(ItemStack stack) {
        return Currency.matches(stack);
    }

    /** A stack of the currency item (with its NBT), e.g. for an icon; works on the client too. */
    public ItemStack currencyStack(int count) {
        return Currency.stack(count);
    }
}
