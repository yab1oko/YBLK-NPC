package com.ksorgh.yblknpc.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The six equipment slots of a living entity seen as a container (armor head to feet, then both hands). */
public class NpcEquipmentContainer implements Container {
    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private final LivingEntity entity;

    public NpcEquipmentContainer(LivingEntity entity) {
        this.entity = entity;
    }

    @Override
    public int getContainerSize() {
        return SLOTS.length;
    }

    @Override
    public boolean isEmpty() {
        for (EquipmentSlot slot : SLOTS) {
            if (!entity.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        return entity.getItemBySlot(SLOTS[index]);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        ItemStack stack = getItem(index);
        if (stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = stack.split(count);
        entity.setItemSlot(SLOTS[index], stack.isEmpty() ? ItemStack.EMPTY : stack);
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        ItemStack stack = getItem(index);
        entity.setItemSlot(SLOTS[index], ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        entity.setItemSlot(SLOTS[index], stack);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return entity.isAlive();
    }

    @Override
    public void clearContent() {
        for (EquipmentSlot slot : SLOTS) {
            entity.setItemSlot(slot, ItemStack.EMPTY);
        }
    }
}
