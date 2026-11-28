package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.faction.ReputationTier;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Drops" tab: custom item drops with conditions, an optional loot table, XP and delivery options. The corpse is
 * set on the Spawn &amp; Respawn tab ({@link SpawnData}).
 */
public final class DropsData implements SectionData {
    public static final int MAX_ENTRIES = 64;

    public static final class Entry {
        public ItemStack item = ItemStack.EMPTY;
        public float chance = 1.0F;
        public int min = 1;
        public int max = 1;
        public boolean playerKillOnly;
        /** Extra items per Looting level (0 to ignore Looting). */
        public int lootingBonus;
        public int minLooting;
        /** The killer's reputation tier with the NPC's faction must be at least / at most this (null = any). */
        @Nullable
        public ReputationTier minTier;
        @Nullable
        public ReputationTier maxTier;

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putItem(tag, "Item", item);
            tag.putFloat("Chance", chance);
            tag.putInt("Min", min);
            tag.putInt("Max", max);
            tag.putBoolean("PlayerKillOnly", playerKillOnly);
            tag.putInt("LootingBonus", lootingBonus);
            tag.putInt("MinLooting", minLooting);
            tag.putString("MinTier", minTier != null ? minTier.id() : "");
            tag.putString("MaxTier", maxTier != null ? maxTier.id() : "");
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            Entry entry = new Entry();
            entry.item = NbtUtil.getItem(tag, "Item");
            entry.chance = NbtUtil.getFloat(tag, "Chance", 1.0F, 0.0F, 1.0F);
            entry.min = NbtUtil.getInt(tag, "Min", 1, 0, 1024);
            entry.max = Math.max(entry.min, NbtUtil.getInt(tag, "Max", entry.min, 0, 1024));
            entry.playerKillOnly = tag.getBoolean("PlayerKillOnly");
            entry.lootingBonus = NbtUtil.getInt(tag, "LootingBonus", 0, 0, 64);
            entry.minLooting = NbtUtil.getInt(tag, "MinLooting", 0, 0, 10);
            entry.minTier = tier(tag.getString("MinTier"));
            entry.maxTier = tier(tag.getString("MaxTier"));
            return entry;
        }

        @Nullable
        private static ReputationTier tier(String id) {
            return id.isEmpty() ? null : ReputationTier.byName(id, ReputationTier.NEUTRAL);
        }
    }

    public final List<Entry> entries = new ArrayList<>();
    /** Loot table id, empty for none. */
    public String lootTable = "";
    public boolean dropEquipment;
    public boolean dropInventory;
    public int experience = 5;
    public boolean giveToKiller;

    public DropsData copy() {
        DropsData copy = new DropsData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            list.add(entry.toTag());
        }
        tag.put("Entries", list);
        tag.putString("LootTable", lootTable);
        tag.putBoolean("DropEquipment", dropEquipment);
        tag.putBoolean("DropInventory", dropInventory);
        tag.putInt("Experience", experience);
        tag.putBoolean("GiveToKiller", giveToKiller);
    }

    @Override
    public void load(CompoundTag tag) {
        entries.clear();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Entries", MAX_ENTRIES)) {
            entries.add(Entry.fromTag(entry));
        }
        lootTable = NbtUtil.getString(tag, "LootTable", "", 256);
        dropEquipment = tag.getBoolean("DropEquipment");
        dropInventory = tag.getBoolean("DropInventory");
        experience = NbtUtil.getInt(tag, "Experience", 5, 0, 100000);
        giveToKiller = tag.getBoolean("GiveToKiller");
    }
}
