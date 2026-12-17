package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.List;

/** In a fight: drinks beneficial potions (strength, speed, fire resistance…) whose effect is not active yet. */
public final class BuffPotionHandler implements ItemUseHandler {
    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        if (!npc.inventorySettings().drinkPotions || npc.getTarget() == null || !user.potionReady()) {
            return false;
        }
        int slot = npc.inventory().find(stack -> isUsefulBuff(npc, stack));
        if (slot >= 0 && user.consumeFromInventory(slot)) {
            user.potionUsed(200);
            return true;
        }
        return false;
    }

    private static boolean isUsefulBuff(NpcEntity npc, ItemStack stack) {
        if (!(stack.getItem() instanceof PotionItem) || stack.getItem() instanceof ThrowablePotionItem) {
            return false;
        }
        var effects = stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,PotionContents.EMPTY).getAllEffects();
        if (!effects.iterator().hasNext()) {
            return false;
        }
        for (MobEffectInstance effect : effects) {
            if (effect.getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL || effect.getEffect().value().isInstantenous()
                    || npc.hasEffect(effect.getEffect())) {
                return false;
            }
            if (effect.getEffect() == MobEffects.FIRE_RESISTANCE && !npc.isOnFire()) {
                return false;
            }
        }
        return true;
    }
}
