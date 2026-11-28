package com.ksorgh.yblknpc.platform;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

public final class ItemPlatform {
    public static net.minecraft.world.item.SpawnEggItem spawnEgg(net.minecraft.world.entity.EntityType<?> type) {
        return net.minecraftforge.common.ForgeSpawnEggItem.fromEntityType(type);
    }
    public static boolean canEquip(ItemStack stack, net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.world.entity.player.Player player) {
        return stack.canEquip(slot, player) || net.minecraft.world.entity.Mob.getEquipmentSlotForItem(stack) == slot;
    }

    public static FoodProperties food(ItemStack stack, LivingEntity eater) {
        return stack.getFoodProperties(eater);
    }
    public static AbstractArrow arrow(BowItem bow, AbstractArrow arrow) {
        return bow.customArrow(arrow);
    }
}
