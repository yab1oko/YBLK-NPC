package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Inventory" tab settings. The items themselves live in the NPC and are edited through the inventory screen,
 * so they never travel through the editor's save.
 */
public final class InventoryData implements SectionData {
    public enum FilterMode { BLACKLIST, WHITELIST }

    public static final int MAX_FILTERS = 64;

    public int size = 27;
    public boolean unlimitedPotions;
    public boolean infiniteAmmo = true;
    public boolean eatFood = true;
    public boolean drinkPotions = true;
    public boolean throwPotions = true;
    public boolean useShield = true;
    public boolean useTotem = true;
    public boolean switchWeapons = true;
    /** Health fraction below which the NPC eats, drinks healing potions or readies a totem. */
    public float healThreshold = 0.5F;
    public boolean pickupItems;
    public FilterMode filterMode = FilterMode.BLACKLIST;
    /** Item ids ({@code minecraft:stone}) or item tags ({@code #minecraft:logs}). */
    public final List<String> filters = new ArrayList<>();

    public InventoryData copy() {
        InventoryData copy = new InventoryData();
        copy.load(toTag());
        return copy;
    }

    /** Whether the pickup filter lets this item through. */
    public boolean allows(ItemStack stack) {
        boolean listed = false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        for (String filter : filters) {
            if (filter.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(filter.substring(1));
                if (tag != null && stack.is(TagKey.create(Registries.ITEM, tag))) {
                    listed = true;
                    break;
                }
            } else if (id != null && filter.equals(id.toString())) {
                listed = true;
                break;
            }
        }
        return filterMode == FilterMode.WHITELIST ? listed : !listed;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("Size", size);
        tag.putBoolean("UnlimitedPotions", unlimitedPotions);
        tag.putBoolean("InfiniteAmmo", infiniteAmmo);
        tag.putBoolean("EatFood", eatFood);
        tag.putBoolean("DrinkPotions", drinkPotions);
        tag.putBoolean("ThrowPotions", throwPotions);
        tag.putBoolean("UseShield", useShield);
        tag.putBoolean("UseTotem", useTotem);
        tag.putBoolean("SwitchWeapons", switchWeapons);
        tag.putFloat("HealThreshold", healThreshold);
        tag.putBoolean("PickupItems", pickupItems);
        NbtUtil.putEnum(tag, "FilterMode", filterMode);
        tag.put("Filters", NbtUtil.strings(filters));
    }

    @Override
    public void load(CompoundTag tag) {
        int rows = NbtUtil.getInt(tag, "Size", 27, 9, 54) / 9;
        size = Math.max(1, rows) * 9;
        unlimitedPotions = tag.getBoolean("UnlimitedPotions");
        infiniteAmmo = NbtUtil.getBool(tag, "InfiniteAmmo", true);
        eatFood = NbtUtil.getBool(tag, "EatFood", true);
        drinkPotions = NbtUtil.getBool(tag, "DrinkPotions", true);
        throwPotions = NbtUtil.getBool(tag, "ThrowPotions", true);
        useShield = NbtUtil.getBool(tag, "UseShield", true);
        useTotem = NbtUtil.getBool(tag, "UseTotem", true);
        switchWeapons = NbtUtil.getBool(tag, "SwitchWeapons", true);
        healThreshold = NbtUtil.getFloat(tag, "HealThreshold", 0.5F, 0.05F, 0.95F);
        pickupItems = tag.getBoolean("PickupItems");
        filterMode = NbtUtil.getEnum(tag, "FilterMode", FilterMode.BLACKLIST);
        filters.clear();
        filters.addAll(NbtUtil.getStrings(tag, "Filters", MAX_FILTERS, 128));
    }
}
