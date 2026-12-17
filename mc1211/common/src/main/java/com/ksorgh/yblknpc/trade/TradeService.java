package com.ksorgh.yblknpc.trade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.platform.MenuPlatform;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.faction.ReputationBonuses;
import com.ksorgh.yblknpc.network.NbtTransfer;

import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** Server side of trading: who may trade, restocking, and the purchase itself. */
public final class TradeService {
    public static final String CHANNEL_OFFERS = "trade_offers";
    public static final double MAX_DISTANCE = 8.0;

    @FunctionalInterface
    public interface PurchaseListener {
        void bought(NpcEntity npc, ServerPlayer player, int offer);
    }

    private static PurchaseListener listener = (npc, player, offer) -> {};

    public static void onPurchase(PurchaseListener callback) {
        listener = callback;
    }

    private TradeService() {
    }

    public static void open(ServerPlayer player, NpcEntity npc) {
        Component refusal = refusal(player, npc);
        if (refusal != null) {
            player.displayClientMessage(refusal.copy().withStyle(ChatFormatting.RED), true);
            return;
        }
        restock(npc);
        CompoundTag offers = offersTag(player, npc);
        MenuPlatform.open(player, new SimpleMenuProvider((id, inventory, opener) -> new NpcTradeMenu(id, inventory, npc),
                Lang.gui("trade.title", npc.getDisplayName())), buf -> {
            buf.writeVarInt(npc.getId());
            buf.writeNbt(offers);
        });
    }

    /**
     * The NPC's offers changed while players may be trading with it: their trade screens open again with the new
     * offers. A new screen gets a new container id, so a purchase clicked on the old list can never buy another offer.
     */
    public static void refreshViewers(NpcEntity npc) {
        if (npc.getServer() == null) {
            return;
        }
        for (ServerPlayer player : List.copyOf(npc.getServer().getPlayerList().getPlayers())) {
            if (player.containerMenu instanceof NpcTradeMenu menu && menu.entityId() == npc.getId() && player.level() == npc.level()) {
                if (refusal(player, npc) == null) {
                    open(player, npc);
                } else {
                    player.closeContainer();
                }
            }
        }
    }

    public static void refreshReputation(ServerPlayer player) {
        if (player.containerMenu instanceof NpcTradeMenu menu && player.level().getEntity(menu.entityId()) instanceof NpcEntity npc) {
            if (refusal(player, npc) != null) player.closeContainer();
            else open(player, npc);
        }
    }

    @Nullable
    public static Component refusal(ServerPlayer player, NpcEntity npc) {
        TradeData trades = npc.trades();
        if (trades.offers.isEmpty()) {
            return Lang.msg("trade.nothing", npc.getDisplayName());
        }
        if (NpcTargeting.isEnemy(npc, player)) {
            return Lang.msg("trade.refused", npc.getDisplayName());
        }
        if (ReputationBonuses.current(player, npc.factionId()).denyTrade) return Lang.msg("trade.tier_denied", npc.getDisplayName());
        if (trades.minTier != null && Reputation.tier(player, npc.factionId()).ordinal() < trades.minTier.ordinal()) {
            return Lang.msg("trade.untrusted", npc.getDisplayName(), trades.minTier.displayName());
        }
        return null;
    }

    /** Sold-out offers come back after their restock time. */
    public static void restock(NpcEntity npc) {
        long now = npc.level().getGameTime();
        for (TradeData.Offer offer : npc.trades().offers) {
            if (offer.lastRestock <= 0 || offer.lastRestock > now) {
                offer.lastRestock = now;
            }
            if (offer.maxUses > 0 && offer.uses > 0 && offer.restockMinutes > 0
                    && now - offer.lastRestock >= (long) offer.restockMinutes * TradeData.TICKS_PER_MINUTE) {
                offer.uses = 0;
                offer.lastRestock = now;
            }
        }
    }

    /** Offers as the client sees them: the editable data plus whether this player is locked out. */
    public static CompoundTag offersTag(ServerPlayer player, NpcEntity npc) {
        TradeData trades = npc.trades();
        ReputationTier tier = Reputation.tier(player, npc.factionId());
        var bonus = ReputationBonuses.current(player, npc.factionId());
        int discount = bonus.pricing ? bonus.discount : 0;
        CompoundTag tag = trades.toTag();
        ListTag list = tag.getList("Offers", 10);
        for (int i = 0; i < list.size() && i < trades.offers.size(); i++) {
            TradeData.Offer offer = trades.offers.get(i);
            CompoundTag entry = list.getCompound(i);
            entry.putLong("Price", price(offer.price, discount));
            entry.putInt("QuotedA", (int)price(offer.costA.getCount(), discount));
            entry.putInt("QuotedB", (int)price(offer.costB.getCount(), discount));
            entry.putBoolean("Locked", offer.requiredTier != null && tier.ordinal() < offer.requiredTier.ordinal());
            entry.putInt("Stock", offer.maxUses > 0 ? offer.stockLeft() : -1);
        }
        tag.putInt("Entity", npc.getId());
        return tag;
    }

    /** One purchase, or as many as possible (up to a stack of the result) when {@code bulk} is set. */
    public static void buy(ServerPlayer player, NpcEntity npc, int index, boolean bulk) {
        if (!npc.isAlive() || player.distanceToSqr(npc) > MAX_DISTANCE * MAX_DISTANCE || refusal(player, npc) != null) {
            return;
        }
        restock(npc);
        List<TradeData.Offer> offers = npc.trades().offers;
        if (index < 0 || index >= offers.size()) {
            return;
        }
        TradeData.Offer offer = offers.get(index);
        if (!offer.isValid()) {
            return;
        }
        if (offer.requiredTier != null && Reputation.tier(player, npc.factionId()).ordinal() < offer.requiredTier.ordinal()) {
            player.displayClientMessage(Lang.msg("trade.locked", offer.requiredTier.displayName()).withStyle(ChatFormatting.RED), true);
            return;
        }
        var bonus = ReputationBonuses.current(player, npc.factionId());
        int discount = bonus.pricing ? bonus.discount : 0;
        long quotedPrice = price(offer.price, discount);
        List<ItemStack> costs = costs(offer, discount);
        int times = bulk ? Math.max(1, offer.result.getMaxStackSize() / Math.max(1, offer.result.getCount())) : 1;
        times = Math.min(times, offer.stockLeft());
        for (ItemStack cost : costs) {
            times = Math.min(times, count(player.getInventory(), cost, offer.matchNbt) / cost.getCount());
        }
        if (quotedPrice > 0) {
            // The price is paid in the currency (carried, then the wallet); currency items that are also the cost
            // of the offer cannot pay it twice.
            int currencyInCosts = costs.stream().filter(Currency::matches).mapToInt(ItemStack::getCount).sum();
            times = quotedPrice > Long.MAX_VALUE - currencyInCosts ? 0
                    : (int)Math.min(times, Currency.balance(player) / (quotedPrice + currencyInCosts));
        }
        if (times <= 0) {
            player.displayClientMessage(Lang.msg(offer.stockLeft() <= 0 ? "trade.sold_out" : "trade.cannot_afford")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        for (ItemStack cost : costs) {
            remove(player.getInventory(), cost, cost.getCount() * times, offer.matchNbt);
        }
        if (quotedPrice > 0) {
            Currency.pay(player, quotedPrice * times);
        }
        int amount = offer.result.getCount() * times;
        while (amount > 0) {
            ItemStack given = offer.result.copy();
            int portion = Math.min(amount, given.getMaxStackSize());
            given.setCount(portion);
            amount -= portion;
            if (!player.getInventory().add(given)) {
                player.drop(given, false);
            }
        }
        offer.uses += times;
        if (npc.trades().reputationPerTrade != 0) {
            Reputation.add(player, npc.factionId(), npc.trades().reputationPerTrade * times);
        }
        npc.level().playSound(null, npc.getX(), npc.getY(), npc.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6F, 1.2F);
        listener.bought(npc, player, index);
        NbtTransfer.sendToPlayer(player, CHANNEL_OFFERS, offersTag(player, npc));
    }

    /** Each nonzero input rounds up independently and stays positive, for barter and currency alike. */
    public static long price(long base, int discount) {
        if (base <= 0 || discount == 0) return Math.max(0, base);
        int factor = 100 - net.minecraft.util.Mth.clamp(discount, -100, 99);
        long whole = base / 100;
        long remainder = (base % 100 * factor + 99) / 100;
        if (whole > (Long.MAX_VALUE - remainder) / factor) return Long.MAX_VALUE;
        return whole * factor + remainder;
    }

    /** Costs merged per item, so the same item listed twice is counted together. */
    private static List<ItemStack> costs(TradeData.Offer offer, int discount) {
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack cost : List.of(offer.costA, offer.costB)) {
            if (cost.isEmpty()) {
                continue;
            }
            int quoted = (int)price(cost.getCount(), discount);
            boolean merged = false;
            for (ItemStack existing : result) {
                if (matches(existing, cost, offer.matchNbt)) {
                    existing.grow(quoted);
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                result.add(cost.copyWithCount(quoted));
            }
        }
        return result;
    }

    private static boolean matches(ItemStack stack, ItemStack cost, boolean matchNbt) {
        return matchNbt ? ItemStack.isSameItemSameComponents(stack, cost) : stack.is(cost.getItem());
    }

    public static int count(Inventory inventory, ItemStack cost, boolean matchNbt) {
        int total = 0;
        for (ItemStack stack : inventory.items) {
            if (matches(stack, cost, matchNbt)) {
                total += stack.getCount();
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (matches(stack, cost, matchNbt)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void remove(Inventory inventory, ItemStack cost, int amount, boolean matchNbt) {
        for (List<ItemStack> list : List.of(inventory.items, inventory.offhand)) {
            for (ItemStack stack : list) {
                if (amount <= 0) {
                    return;
                }
                if (matches(stack, cost, matchNbt)) {
                    int take = Math.min(amount, stack.getCount());
                    stack.shrink(take);
                    amount -= take;
                }
            }
        }
        inventory.setChanged();
    }
}
