package com.ksorgh.yblknpc.platform;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

public final class ItemPlatform {
    public static net.minecraft.world.item.SpawnEggItem spawnEgg(net.minecraft.world.entity.EntityType<?> type) {
        return net.minecraft.world.item.SpawnEggItem.byId(type);
    }
    public static boolean canEquip(ItemStack stack, net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.world.entity.player.Player player) {
        return player.getEquipmentSlotForItem(stack) == slot;
    }

    public static FoodProperties food(ItemStack stack, LivingEntity eater) {
        return stack.get(net.minecraft.core.component.DataComponents.FOOD);
    }
    public static AbstractArrow arrow(BowItem bow, AbstractArrow arrow,ItemStack weapon,ItemStack ammo) {
        return arrow;
    }
}
