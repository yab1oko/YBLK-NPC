package com.ksorgh.yblknpc.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.trade.TradeService;

import java.util.ArrayList;
import java.util.List;

/**
 * An NPC's trade offers, in the format of the Trading tab (each offer a compound with {@code CostA}, {@code CostB},
 * {@code Result} as SNBT item text, {@code MaxUses}, {@code RestockMinutes}, {@code MatchNbt}, {@code RequiredTier},
 * {@code Price}). Who may trade (minimum reputation, reputation per trade) stays with the NPC.
 */
public final class TradeApi {
    /** One offer, read-only. Costs and result are copies. */
    public record Offer(ItemStack costA, ItemStack costB, ItemStack result, long price, int maxUses, int restockMinutes, boolean matchNbt) {
        /** Has a result and something to pay with. */
        public boolean valid() {
            return !result.isEmpty() && (!costA.isEmpty() || !costB.isEmpty() || price > 0);
        }
    }

    public static final TradeApi INSTANCE = new TradeApi();

    private TradeApi() {
    }

    /** A copy of the NPC's offers (with their sales counters). */
    public ListTag offers(NpcEntity npc) {
        return npc.trades().toTag().getList("Offers", Tag.TAG_COMPOUND).copy();
    }

    /**
     * Replaces the NPC's offers. Offers that stay the same at the same place keep their sales counters, so the stock is
     * not refilled; players trading with the NPC right now see the new offers at once.
     */
    public void setOffers(NpcEntity npc, ListTag offers) {
        TradeData data = npc.trades().copy();
        data.offers.clear();
        for (int i = 0; i < offers.size() && data.offers.size() < TradeData.MAX_OFFERS; i++) {
            data.offers.add(TradeData.Offer.fromTag(offers.getCompound(i)));
        }
        npc.setTrades(data);
        TradeService.refreshViewers(npc);
    }

    public List<Offer> view(NpcEntity npc) {
        List<Offer> result = new ArrayList<>();
        for (TradeData.Offer offer : npc.trades().offers) {
            result.add(view(offer));
        }
        return result;
    }

    /** Reads one offer compound. */
    public Offer parse(CompoundTag offer) {
        return view(TradeData.Offer.fromTag(offer));
    }

    private static Offer view(TradeData.Offer offer) {
        return new Offer(offer.costA.copy(), offer.costB.copy(), offer.result.copy(), offer.price, offer.maxUses, offer.restockMinutes,
                offer.matchNbt);
    }
}
