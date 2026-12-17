package com.ksorgh.yblknpc.inventory;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The NPC's own storage next to its equipment; up to 54 slots, of which the configured number is in use. */
public class NpcInventory extends SimpleContainer {
    public static final int MAX_SIZE = 54;

    private int activeSize;

    public NpcInventory(int activeSize) {
        super(MAX_SIZE);
        this.activeSize = activeSize;
    }

    public int activeSize() {
        return activeSize;
    }

    /** Shrinking the inventory returns the items that no longer fit, so they can be dropped. */
    public List<ItemStack> resize(int newSize) {
        List<ItemStack> overflow = new ArrayList<>();
        if (newSize < activeSize) {
            for (int i = newSize; i < activeSize; i++) {
                ItemStack stack = removeItemNoUpdate(i);
                if (!stack.isEmpty()) {
                    ItemStack rest = addInRange(stack, newSize);
                    if (!rest.isEmpty()) {
                        overflow.add(rest);
                    }
                }
            }
        }
        activeSize = newSize;
        setChanged();
        return overflow;
    }

    /** Adds as much of the stack as fits into the active slots; returns the remainder. */
    public ItemStack add(ItemStack stack) {
        return addInRange(stack, activeSize);
    }

    private ItemStack addInRange(ItemStack stack, int size) {
        ItemStack remaining = stack.copy();
        for (int i = 0; i < size && !remaining.isEmpty(); i++) {
            ItemStack slot = getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, remaining)) {
                int move = Math.min(remaining.getCount(), Math.min(slot.getMaxStackSize(), getMaxStackSize()) - slot.getCount());
                if (move > 0) {
                    slot.grow(move);
                    remaining.shrink(move);
                }
            }
        }
        for (int i = 0; i < size && !remaining.isEmpty(); i++) {
            if (getItem(i).isEmpty()) {
                setItem(i, remaining.split(Math.min(remaining.getCount(), remaining.getMaxStackSize())));
            }
        }
        setChanged();
        return remaining;
    }

    /** Index of the first active slot whose item matches, or -1. */
    public int find(Predicate<ItemStack> predicate) {
        for (int i = 0; i < activeSize; i++) {
            ItemStack stack = getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        NonNullList<ItemStack> items = NonNullList.withSize(MAX_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < MAX_SIZE; i++) {
            items.set(i, getItem(i));
        }
        ContainerHelper.saveAllItems(tag, items, false, com.ksorgh.yblknpc.platform.RegistryLookup.provider());
        return tag;
    }

    public void load(CompoundTag tag) {
        clearContent();
        NonNullList<ItemStack> items = NonNullList.withSize(MAX_SIZE, ItemStack.EMPTY);
        if (tag.contains("Items", Tag.TAG_LIST)) {
            ContainerHelper.loadAllItems(tag, items, com.ksorgh.yblknpc.platform.RegistryLookup.provider());
        }
        for (int i = 0; i < MAX_SIZE; i++) {
            setItem(i, items.get(i));
        }
    }
}
