package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings of the "resource giver" role: what it gives (items with NBT, experience, money, commands, loot tables -
 * all of them or one picked by weight), how often (per player and for everyone, in real or game time, with an
 * optional daily reset), how much it has in stock, who may receive it, and how it is handed out.
 */
public final class ResourceGiverData {
    public static final int MAX_ENTRIES = 24;
    public static final int MAX_CONDITIONS = 16;

    public enum Kind { ITEM, XP, CURRENCY, COMMAND, LOOT_TABLE }

    /** GIVE_ALL hands out every entry; PICK_ONE one entry chosen by weight. */
    public enum Mode { GIVE_ALL, PICK_ONE }

    public enum Clock { REAL, GAME }

    /** On right-click, through a dialog action, or by itself to players nearby. */
    public enum Delivery { INTERACT, DIALOG, AUTO }

    public static final class Entry {
        public Kind kind = Kind.ITEM;
        public ItemStack item = ItemStack.EMPTY;
        /** XP points, money, or how many times a loot table is rolled. */
        public int amount = 1;
        public String command = "";
        public String lootTable = "";
        public int weight = 1;

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putEnum(tag, "Kind", kind);
            NbtUtil.putItem(tag, "Item", item);
            tag.putInt("Amount", amount);
            tag.putString("Command", command);
            tag.putString("LootTable", lootTable);
            tag.putInt("Weight", weight);
            return tag;
        }

        public static Entry load(CompoundTag tag) {
            Entry entry = new Entry();
            entry.kind = NbtUtil.getEnum(tag, "Kind", Kind.ITEM);
            entry.item = NbtUtil.getItem(tag, "Item");
            entry.amount = NbtUtil.getInt(tag, "Amount", 1, 1, 1_000_000);
            entry.command = NbtUtil.getString(tag, "Command", "", 512);
            entry.lootTable = NbtUtil.getString(tag, "LootTable", "", 256);
            entry.weight = NbtUtil.getInt(tag, "Weight", 1, 1, 10000);
            return entry;
        }
    }

    public final List<Entry> entries = new ArrayList<>();
    public Mode mode = Mode.GIVE_ALL;
    /** Seconds before the same player may receive again; 0 = no limit. */
    public int playerCooldown = 600;
    /** Seconds before anyone may receive again; 0 = no limit. */
    public int globalCooldown;
    public Clock clock = Clock.REAL;
    /** Cooldowns end at the start of each new day (real midnight, or dawn in game time). */
    public boolean dailyReset;
    /** How many times it can give before running out; 0 = unlimited. */
    public int stock;
    /** Stock added back every restock interval (seconds), up to {@link #stock}. */
    public int restockAmount = 1;
    public int restockInterval = 600;
    public final List<CompoundTag> conditions = new ArrayList<>();
    public Delivery delivery = Delivery.INTERACT;
    /** AUTO: players within this many blocks receive. */
    public int radius = 6;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        entries.forEach(entry -> list.add(entry.save()));
        tag.put("Entries", list);
        NbtUtil.putEnum(tag, "Mode", mode);
        tag.putInt("PlayerCooldown", playerCooldown);
        tag.putInt("GlobalCooldown", globalCooldown);
        NbtUtil.putEnum(tag, "Clock", clock);
        tag.putBoolean("DailyReset", dailyReset);
        tag.putInt("Stock", stock);
        tag.putInt("RestockAmount", restockAmount);
        tag.putInt("RestockInterval", restockInterval);
        ListTag conditionList = new ListTag();
        conditions.forEach(condition -> conditionList.add(condition.copy()));
        tag.put("Conditions", conditionList);
        NbtUtil.putEnum(tag, "Delivery", delivery);
        tag.putInt("Radius", radius);
        return tag;
    }

    public void load(CompoundTag tag) {
        entries.clear();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Entries", MAX_ENTRIES)) {
            entries.add(Entry.load(entry));
        }
        mode = NbtUtil.getEnum(tag, "Mode", Mode.GIVE_ALL);
        playerCooldown = NbtUtil.getInt(tag, "PlayerCooldown", 600, 0, 31_536_000);
        globalCooldown = NbtUtil.getInt(tag, "GlobalCooldown", 0, 0, 31_536_000);
        clock = NbtUtil.getEnum(tag, "Clock", Clock.REAL);
        dailyReset = tag.getBoolean("DailyReset");
        stock = NbtUtil.getInt(tag, "Stock", 0, 0, 1_000_000);
        restockAmount = NbtUtil.getInt(tag, "RestockAmount", 1, 0, 1_000_000);
        restockInterval = NbtUtil.getInt(tag, "RestockInterval", 600, 1, 31_536_000);
        conditions.clear();
        conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", MAX_CONDITIONS));
        delivery = NbtUtil.getEnum(tag, "Delivery", Delivery.INTERACT);
        radius = NbtUtil.getInt(tag, "Radius", 6, 1, 64);
    }
}
