package com.ksorgh.yblknpc.inventory;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The curios an NPC wears, by Curios slot type id and index. Kept by the NPC itself (not in a Curios inventory, which
 * Curios only gives to entity types listed in a datapack), so the NPC can use exactly the slot types players have in
 * the current modpack. Items of a slot type that no longer exists stay stored until the slot type comes back.
 */
public final class NpcCurios {
    private static final int MAX_TYPES = 128;
    private static final int MAX_PER_TYPE = 64;

    private final Map<String, NonNullList<ItemStack>> stacks = new LinkedHashMap<>();
    private Runnable changed = () -> {
    };

    /** Called after every change (the NPC sends worn curios to clients for rendering). */
    public void onChange(Runnable changed) {
        this.changed = changed;
    }

    public ItemStack get(String id, int index) {
        NonNullList<ItemStack> list = stacks.get(id);
        return list != null && index >= 0 && index < list.size() ? list.get(index) : ItemStack.EMPTY;
    }

    public void set(String id, int index, ItemStack stack) {
        if (index < 0 || index >= MAX_PER_TYPE) {
            return;
        }
        NonNullList<ItemStack> list = stacks.get(id);
        if (list == null) {
            if (stack.isEmpty() || stacks.size() >= MAX_TYPES) {
                return;
            }
            list = NonNullList.create();
            stacks.put(id, list);
        }
        while (list.size() <= index) {
            list.add(ItemStack.EMPTY);
        }
        list.set(index, stack);
        changed.run();
    }

    /** Every stored stack, by slot type. */
    public Map<String, NonNullList<ItemStack>> all() {
        return stacks;
    }

    public boolean isEmpty() {
        return stacks.values().stream().allMatch(list -> list.stream().allMatch(ItemStack::isEmpty));
    }

    public void clear() {
        stacks.clear();
        changed.run();
    }

    public ListTag save() {
        ListTag list = new ListTag();
        stacks.forEach((id, items) -> {
            ListTag saved = new ListTag();
            for (int i = 0; i < items.size(); i++) {
                if (!items.get(i).isEmpty()) {
                    CompoundTag item = com.ksorgh.yblknpc.platform.StackData.save(items.get(i));
                    item.putInt("Slot", i);
                    saved.add(item);
                }
            }
            if (!saved.isEmpty()) {
                CompoundTag type = new CompoundTag();
                type.putString("Id", id);
                type.put("Items", saved);
                list.add(type);
            }
        });
        return list;
    }

    public void load(ListTag list) {
        stacks.clear();
        for (int i = 0; i < list.size() && stacks.size() < MAX_TYPES; i++) {
            CompoundTag type = list.getCompound(i);
            String id = NbtUtil.getString(type, "Id", "", 64);
            if (id.isEmpty()) {
                continue;
            }
            ListTag items = type.getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                CompoundTag item = items.getCompound(j);
                setQuietly(id, item.getInt("Slot"), com.ksorgh.yblknpc.platform.StackData.load(item));
            }
        }
        changed.run();
    }

    /**
     * Takes over what version 1.0 kept in the NPC's Curios inventory ({@code ForgeCaps."curios:inventory"}), which is
     * gone once the NPC type no longer has Curios slots of its own. True if anything was taken.
     */
    public boolean importCuriosInventory(CompoundTag forgeCaps) {
        ListTag curios = forgeCaps.getCompound("curios:inventory").getList("Curios", Tag.TAG_COMPOUND);
        boolean any = false;
        for (int i = 0; i < curios.size(); i++) {
            CompoundTag type = curios.getCompound(i);
            String id = type.getString("Identifier");
            ListTag items = type.getCompound("StacksHandler").getCompound("Stacks").getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                CompoundTag item = items.getCompound(j);
                ItemStack stack = com.ksorgh.yblknpc.platform.StackData.load(item);
                if (!id.isEmpty() && !stack.isEmpty()) {
                    setQuietly(id, item.getInt("Slot"), stack);
                    any = true;
                }
            }
        }
        if (any) {
            changed.run();
        }
        return any;
    }

    private void setQuietly(String id, int index, ItemStack stack) {
        Runnable notify = changed;
        changed = () -> {
        };
        try {
            set(id, index, stack);
        } finally {
            changed = notify;
        }
    }

    /** What clients need to draw the worn curios: slot type, index and item of every non-empty slot. */
    public CompoundTag renderTag() {
        ListTag list = new ListTag();
        stacks.forEach((id, items) -> {
            for (int i = 0; i < items.size(); i++) {
                if (!items.get(i).isEmpty()) {
                    CompoundTag item = com.ksorgh.yblknpc.platform.StackData.save(items.get(i));
                    item.putString("CurioId", id);
                    item.putInt("CurioIndex", i);
                    list.add(item);
                }
            }
        });
        CompoundTag tag = new CompoundTag();
        tag.put("Worn", list);
        return tag;
    }

    /** One worn curio as clients see it. */
    public record Worn(String id, int index, ItemStack stack) {
    }

    public static List<Worn> readRenderTag(CompoundTag tag) {
        List<Worn> result = new ArrayList<>();
        ListTag list = tag.getList("Worn", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < MAX_TYPES * 4; i++) {
            CompoundTag item = list.getCompound(i);
            ItemStack stack = com.ksorgh.yblknpc.platform.StackData.load(item);
            if (!stack.isEmpty()) {
                result.add(new Worn(item.getString("CurioId"), item.getInt("CurioIndex"), stack));
            }
        }
        return result;
    }

    /** The slots of the given layout as one container, for the server side of the inventory menu. */
    public Container container(List<CurioSlots.Group> layout) {
        List<String> ids = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        for (CurioSlots.Group group : layout) {
            for (int i = 0; i < group.count(); i++) {
                ids.add(group.id());
                indices.add(i);
            }
        }
        return new View(ids, indices);
    }

    private final class View implements Container {
        private final List<String> ids;
        private final List<Integer> indices;

        View(List<String> ids, List<Integer> indices) {
            this.ids = ids;
            this.indices = indices;
        }

        @Override
        public int getContainerSize() {
            return ids.size();
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < ids.size(); i++) {
                if (!getItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot >= 0 && slot < ids.size() ? get(ids.get(slot), indices.get(slot)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack stack = getItem(slot);
            if (stack.isEmpty() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = stack.split(amount);
            setItem(slot, stack);
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = getItem(slot);
            setItem(slot, ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot >= 0 && slot < ids.size()) {
                set(ids.get(slot), indices.get(slot), stack);
            }
        }

        @Override
        public void setChanged() {
            changed.run();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            for (int i = 0; i < ids.size(); i++) {
                setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
