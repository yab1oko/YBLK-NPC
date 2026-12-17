package com.ksorgh.yblknpc.inventory;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.compat.CompatHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Curios slots of an NPC in its inventory menu, described without any Curios class so the menu works the same
 * whether Curios is installed or not (then there are simply no groups).
 */
public final class CurioSlots {
    public static final int MAX_GROUPS = 64;
    public static final int MAX_PER_GROUP = 32;

    /** A slot type (ring, necklace...) as players have it: how many of it and the icon of an empty slot. */
    public record Group(String id, int count, @Nullable ResourceLocation icon) {
    }

    private CurioSlots() {
    }

    public static int total(List<Group> groups) {
        return groups.stream().mapToInt(Group::count).sum();
    }

    /** The groups within the limits both sides of the menu use, so their slot counts always agree. */
    public static List<Group> limit(List<Group> groups) {
        List<Group> limited = new ArrayList<>();
        for (Group group : groups) {
            if (limited.size() >= MAX_GROUPS) {
                break;
            }
            limited.add(new Group(group.id(), Math.max(0, Math.min(MAX_PER_GROUP, group.count())), group.icon()));
        }
        return limited;
    }

    public static void write(FriendlyByteBuf buf, List<Group> groups) {
        List<Group> limited = limit(groups);
        buf.writeVarInt(limited.size());
        for (Group group : limited) {
            buf.writeUtf(group.id(), 64);
            buf.writeVarInt(group.count());
            buf.writeBoolean(group.icon() != null);
            if (group.icon() != null) {
                buf.writeResourceLocation(group.icon());
            }
        }
    }

    public static List<Group> read(FriendlyByteBuf buf) {
        int size = Math.min(MAX_GROUPS, buf.readVarInt());
        List<Group> groups = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String id = buf.readUtf(64);
            int count = Math.max(0, Math.min(MAX_PER_GROUP, buf.readVarInt()));
            ResourceLocation icon = buf.readBoolean() ? buf.readResourceLocation() : null;
            groups.add(new Group(id, count, icon));
        }
        return groups;
    }

    /** One curio slot: what fits is decided by Curios (on the client as a hint, on the server for real). */
    public static class CurioSlot extends Slot {
        private final String id;
        private final int slotIndex;
        @Nullable
        private final ResourceLocation icon;
        private final Supplier<LivingEntity> wearer;

        public CurioSlot(Container container, int index, int x, int y, Group group, int slotIndex, Supplier<LivingEntity> wearer) {
            super(container, index, x, y);
            this.id = group.id();
            this.icon = group.icon();
            this.slotIndex = slotIndex;
            this.wearer = wearer;
        }

        public String curioId() {
            return id;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            LivingEntity entity = wearer.get();
            return entity != null && CompatHooks.curioMayPlace(entity, id, slotIndex, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        /** The slot type's own icon, a sprite in the block atlas as for Curios' screen. */
        @Nullable
        @Override
        public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            return icon != null ? Pair.of(InventoryMenu.BLOCK_ATLAS, icon) : null;
        }
    }
}
