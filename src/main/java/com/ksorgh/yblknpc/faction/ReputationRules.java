package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.data.NbtUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** World defaults, with optional kill and threshold overrides stored on individual factions. */
public final class ReputationRules {
    public static final int MAX = 10000;
    public static final int MIN = -10000;
    public record Kills(int own, int allies, int enemies) {
        public static final Kills DEFAULT = new Kills(-25, -12, 12);

        public static Kills legacy(int own, boolean related) {
            return new Kills(own, related ? own / 2 : 0, related ? -own / 2 : 0);
        }

        public static Kills read(CompoundTag tag) {
            return new Kills(number(tag, "Own", DEFAULT.own), number(tag, "Allies", DEFAULT.allies),
                    number(tag, "Enemies", DEFAULT.enemies));
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Own", own);
            tag.putInt("Allies", allies);
            tag.putInt("Enemies", enemies);
            return tag;
        }
    }

    /** Applies to exactly one tier; an empty bonus keeps the existing game rules. */
    public static final class Bonus {
        public boolean pricing;
        public int discount;
        public boolean guard;
        public int guardRadius = 16;
        public boolean denyTrade;
        public boolean effect;
        public String effectId = "minecraft:speed";
        public int amplifier;

        public static Bonus read(CompoundTag tag) {
            Bonus bonus = new Bonus();
            bonus.pricing = tag.getBoolean("Pricing");
            bonus.discount = NbtUtil.getInt(tag, "Discount", 0, -100, 99);
            bonus.guard = tag.getBoolean("Guard");
            bonus.guardRadius = NbtUtil.getInt(tag, "GuardRadius", 16, 1, 64);
            bonus.denyTrade = tag.getBoolean("DenyTrade");
            bonus.effect = tag.getBoolean("Effect");
            String id = NbtUtil.getString(tag, "EffectId", "minecraft:speed", 128);
            bonus.effectId = ResourceLocation.tryParse(id) == null ? "" : id;
            bonus.amplifier = NbtUtil.getInt(tag, "Amplifier", 0, 0, 255);
            return bonus;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("Pricing", pricing);
            tag.putInt("Discount", discount);
            tag.putBoolean("Guard", guard);
            tag.putInt("GuardRadius", guardRadius);
            tag.putBoolean("DenyTrade", denyTrade);
            tag.putBoolean("Effect", effect);
            tag.putString("EffectId", effectId);
            tag.putInt("Amplifier", amplifier);
            return tag;
        }
    }

    public Kills kills = Kills.DEFAULT;
    @Nullable public int[] thresholds;

    public int[] thresholds() {
        return thresholds == null ? ReputationTier.thresholds() : thresholds;
    }

    public void load(CompoundTag tag) {
        kills = Kills.read(tag.getCompound("KillTable"));
        thresholds = readThresholds(tag);
    }

    @Nullable
    static int[] readThresholds(CompoundTag tag) {
        int[] values = tag.getIntArray("Thresholds");
        if (values.length != 4 || values[0] < ReputationRules.MIN || values[3] > ReputationRules.MAX
                || values[0] >= values[1] || (long)values[1] + 1 >= values[2] || values[2] >= values[3]) return null;
        return values;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("KillTable", kills.save());
        if (thresholds != null) tag.putIntArray("Thresholds", thresholds);
        return tag;
    }

    private static int number(CompoundTag tag, String key, int fallback) {
        return NbtUtil.getInt(tag, key, fallback, ReputationRules.MIN, ReputationRules.MAX);
    }
}
