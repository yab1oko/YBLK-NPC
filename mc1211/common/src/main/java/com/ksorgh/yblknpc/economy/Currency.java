package com.ksorgh.yblknpc.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.registry.ModItems;

/**
 * The world's currency: the built-in coin, or any item set in the server config (with NBT that must match, if set).
 * Prices are paid with currency items the player carries first, then from the wallet; money a player receives goes
 * to the wallet, or into the inventory as currency items if the config says so. The wallet is where deposited
 * currency is kept ({@code /wallet}).
 */
public final class Currency {
    private static String cachedSource = "";
    @Nullable
    private static CompoundTag cachedNbt;
    // The client's view, sent by the server (see CurrencySync); only used on the client thread.
    @Nullable
    private static String clientItem;
    @Nullable
    private static String clientNbt;
    private static boolean clientAsItems;
    private static volatile Thread clientThread;

    private Currency() {
    }

    /** Set on the client from the server's settings. */
    public static void setClientView(CompoundTag tag) {
        clientItem = tag.getString("Item");
        clientNbt = tag.getString("Nbt");
        clientAsItems = tag.getBoolean("AsItems");
        clientThread = Thread.currentThread();
    }

    public static void clearClientView() {
        clientThread = null;
        clientItem = null;
        clientNbt = null;
        clientAsItems = false;
    }

    private static boolean useClientView() {
        return Thread.currentThread() == clientThread && clientItem != null;
    }

    /** Whether money rewards are handed out as currency items. */
    public static boolean rewardsAsItems() {
        if (useClientView()) {
            return clientAsItems;
        }
        try {
            return ServerConfig.CURRENCY_AS_ITEMS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private static String itemSetting() {
        if (useClientView()) {
            return clientItem;
        }
        try {
            return ServerConfig.CURRENCY_ITEM.get();
        } catch (IllegalStateException e) {
            return "";
        }
    }

    private static String nbtSetting() {
        if (useClientView() && clientNbt != null) {
            return clientNbt;
        }
        try {
            return ServerConfig.CURRENCY_NBT.get();
        } catch (IllegalStateException e) {
            return "";
        }
    }

    /** The currency item; the coin if the setting is empty or names no item. */
    public static Item item() {
        ResourceLocation id = ResourceLocation.tryParse(itemSetting());
        Item item = id != null ? BuiltInRegistries.ITEM.getOptional(id).orElse(null) : null;
        return item == null || item == Items.AIR ? ModItems.COIN.get() : item;
    }

    /** NBT a currency item must contain, or null for any. */
    @Nullable
    public static CompoundTag nbt() {
        String source = nbtSetting().trim();
        if (!source.equals(cachedSource)) {
            cachedSource = source;
            try {
                cachedNbt = source.isEmpty() ? null : TagParser.parseTag(source);
            } catch (Exception e) {
                cachedNbt = null;
            }
        }
        return cachedNbt;
    }

    public static boolean isCoin() {
        return item() == ModItems.COIN.get() && nbt() == null;
    }

    public static boolean matches(ItemStack stack) {
        CompoundTag nbt = nbt();
        return !stack.isEmpty() && stack.is(item()) && (nbt == null || NbtUtils.compareNbt(nbt, com.ksorgh.yblknpc.platform.StackData.data(stack), true));
    }

    /** {@code count} currency items (one stack's worth at most is up to the caller). */
    public static ItemStack stack(int count) {
        ItemStack stack = new ItemStack(item(), count);
        CompoundTag nbt = nbt();
        if (nbt != null) {
            com.ksorgh.yblknpc.platform.StackData.update(stack,tag->tag.merge(nbt.copy()));
        }
        return stack;
    }

    /** "5 × Emerald": how an amount of money reads. */
    public static Component format(long amount) {
        return Component.literal(amount + " × ").append(stack(1).getHoverName());
    }

    /** Currency items in the player's inventory. */
    public static long carried(Player player) {
        long count = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public static long wallet(ServerPlayer player) {
        return PlayerNpcData.get(player).money();
    }

    /** Everything the player can pay with: carried currency and the wallet. */
    public static long balance(ServerPlayer player) {
        return carried(player) + wallet(player);
    }

    public static boolean canPay(ServerPlayer player, long amount) {
        return amount <= 0 || balance(player) >= amount;
    }

    /** Takes the price: carried currency first, the rest from the wallet. False (and nothing taken) if it is not there. */
    public static boolean pay(ServerPlayer player, long amount) {
        if (amount <= 0) {
            return true;
        }
        if (!canPay(player, amount)) {
            return false;
        }
        long left = amount;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack)) {
                int taken = (int) Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
        if (left > 0) {
            PlayerNpcData data = PlayerNpcData.get(player);
            data.setMoney(data.money() - left);
        }
        inventory.setChanged();
        return true;
    }

    /** Takes up to {@code amount} (for actions that remove money); returns how much was taken. */
    public static long take(ServerPlayer player, long amount) {
        long taken = Math.min(amount, balance(player));
        pay(player, taken);
        return taken;
    }

    /** Moves up to {@code max} carried currency items into the wallet; returns how many. */
    public static long deposit(ServerPlayer player, long max) {
        long moved = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && moved < max; i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack)) {
                int taken = (int) Math.min(max - moved, stack.getCount());
                stack.shrink(taken);
                moved += taken;
            }
        }
        if (moved > 0) {
            PlayerNpcData data = PlayerNpcData.get(player);
            data.setMoney(data.money() + moved);
            inventory.setChanged();
        }
        return moved;
    }

    /** Puts {@code count} items of a currency stack the player holds into the wallet. */
    public static long depositStack(ServerPlayer player, ItemStack stack, int count) {
        if (!matches(stack)) {
            return 0;
        }
        int taken = Math.min(count, stack.getCount());
        stack.shrink(taken);
        PlayerNpcData data = PlayerNpcData.get(player);
        data.setMoney(data.money() + taken);
        return taken;
    }

    /** Gives money: to the wallet, or as currency items when the config says so. */
    public static void give(ServerPlayer player, long amount) {
        if (amount <= 0) {
            return;
        }
        if (rewardsAsItems()) {
            giveItems(player, amount);
        } else {
            PlayerNpcData data = PlayerNpcData.get(player);
            data.setMoney(data.money() + amount);
        }
    }

    /** Hands out currency items, dropping what does not fit. */
    public static void giveItems(ServerPlayer player, long amount) {
        int max = Math.max(1, stack(1).getMaxStackSize());
        long left = amount;
        while (left > 0) {
            int count = (int) Math.min(left, max);
            ItemStack stack = stack(count);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            left -= count;
        }
    }
}
