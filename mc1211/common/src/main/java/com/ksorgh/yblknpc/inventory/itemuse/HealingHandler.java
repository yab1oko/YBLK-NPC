package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import com.ksorgh.yblknpc.data.InventoryData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcInventory;

/** At low health: drinks a healing or regeneration potion, otherwise eats the most nourishing food. */
public final class HealingHandler implements ItemUseHandler {
    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        InventoryData settings = npc.inventorySettings();
        if (npc.getHealth() > npc.getMaxHealth() * settings.healThreshold || !user.potionReady()) {
            return false;
        }
        NpcInventory inventory = npc.inventory();
        if (settings.drinkPotions) {
            int potion = inventory.find(HealingHandler::isHealingDrink);
            if (potion >= 0 && user.consumeFromInventory(potion)) {
                user.potionUsed(20);
                return true;
            }
        }
        if (settings.eatFood) {
            int best = -1;
            int bestNutrition = 0;
            for (int i = 0; i < inventory.activeSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                FoodProperties food = stack.isEmpty() ? null : com.ksorgh.yblknpc.platform.ItemPlatform.food(stack, npc);
                if (food != null && food.nutrition() > bestNutrition) {
                    best = i;
                    bestNutrition = food.nutrition();
                }
            }
            if (best >= 0 && user.consumeFromInventory(best)) {
                user.potionUsed(10);
                return true;
            }
        }
        return false;
    }

    static boolean isHealingDrink(ItemStack stack) {
        if (!(stack.getItem() instanceof PotionItem) || stack.getItem() instanceof ThrowablePotionItem) {
            return false;
        }
        for (MobEffectInstance effect : stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,PotionContents.EMPTY).getAllEffects()) {
            if (effect.getEffect() == MobEffects.HEAL || effect.getEffect() == MobEffects.REGENERATION) {
                return true;
            }
        }
        return false;
    }
}
