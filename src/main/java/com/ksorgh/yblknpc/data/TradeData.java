package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.faction.ReputationTier;

import java.util.ArrayList;
import java.util.List;

/** The "Trading" tab: offers of up to two items (plus optional money) for one item, with stock and restocking. */
public final class TradeData implements SectionData {
    public static final int MAX_OFFERS = 48;
    public static final int TICKS_PER_MINUTE = 1200;

    public static final class Offer {
        public ItemStack costA = ItemStack.EMPTY;
        public ItemStack costB = ItemStack.EMPTY;
        public ItemStack result = ItemStack.EMPTY;
        /** How often the offer can be used before it runs out; 0 = unlimited. */
        public int maxUses;
        /** Minutes until a sold-out offer is restocked; 0 = never. */
        public int restockMinutes = 20;
        /** Costs must match exactly, including NBT (names, enchantments, mod data). */
        public boolean matchNbt = true;
        @Nullable
        public ReputationTier requiredTier;
        /** Money cost in addition to the items. */
        public long price;
        // Runtime state, kept on the server.
        public int uses;
        public long lastRestock;

        public boolean isValid() {
            return !result.isEmpty() && (!costA.isEmpty() || !costB.isEmpty() || price > 0);
        }

        public boolean sameDeal(Offer other) {
            return ItemStack.matches(result, other.result) && ItemStack.matches(costA, other.costA)
                    && ItemStack.matches(costB, other.costB) && price == other.price;
        }

        public int stockLeft() {
            return maxUses <= 0 ? Integer.MAX_VALUE : Math.max(0, maxUses - uses);
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putItem(tag, "CostA", costA);
            NbtUtil.putItem(tag, "CostB", costB);
            NbtUtil.putItem(tag, "Result", result);
            tag.putInt("MaxUses", maxUses);
            tag.putInt("RestockMinutes", restockMinutes);
            tag.putBoolean("MatchNbt", matchNbt);
            tag.putString("RequiredTier", requiredTier != null ? requiredTier.id() : "");
            tag.putLong("Price", price);
            tag.putInt("Uses", uses);
            tag.putLong("LastRestock", lastRestock);
            return tag;
        }

        public static Offer fromTag(CompoundTag tag) {
            Offer offer = new Offer();
            offer.costA = NbtUtil.getItem(tag, "CostA");
            offer.costB = NbtUtil.getItem(tag, "CostB");
            offer.result = NbtUtil.getItem(tag, "Result");
            offer.maxUses = NbtUtil.getInt(tag, "MaxUses", 0, 0, 100000);
            offer.restockMinutes = NbtUtil.getInt(tag, "RestockMinutes", 20, 0, 100000);
            offer.matchNbt = NbtUtil.getBool(tag, "MatchNbt", true);
            String tier = tag.getString("RequiredTier");
            offer.requiredTier = tier.isEmpty() ? null : ReputationTier.byName(tier, ReputationTier.NEUTRAL);
            offer.price = Math.max(0, tag.getLong("Price"));
            offer.uses = Math.max(0, tag.getInt("Uses"));
            offer.lastRestock = tag.getLong("LastRestock");
            return offer;
        }
    }

    public final List<Offer> offers = new ArrayList<>();
    /** Players below this tier cannot trade at all (null = anyone the NPC is not hostile to). */
    @Nullable
    public ReputationTier minTier;
    /** Reputation gained with the NPC's faction per trade. */
    public int reputationPerTrade;

    public TradeData copy() {
        TradeData copy = new TradeData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Offer offer : offers) {
            list.add(offer.toTag());
        }
        tag.put("Offers", list);
        tag.putString("MinTier", minTier != null ? minTier.id() : "");
        tag.putInt("ReputationPerTrade", reputationPerTrade);
    }

    @Override
    public void load(CompoundTag tag) {
        offers.clear();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Offers", MAX_OFFERS)) {
            offers.add(Offer.fromTag(entry));
        }
        String tier = tag.getString("MinTier");
        minTier = tier.isEmpty() ? null : ReputationTier.byName(tier, ReputationTier.NEUTRAL);
        reputationPerTrade = NbtUtil.getInt(tag, "ReputationPerTrade", 0, -1000, 1000);
    }
}
