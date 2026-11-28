package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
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
        List<MobEffectInstance> effects = PotionUtils.getMobEffects(stack);
        if (effects.isEmpty()) {
            return false;
        }
        for (MobEffectInstance effect : effects) {
            if (effect.getEffect().getCategory() != MobEffectCategory.BENEFICIAL || effect.getEffect().isInstantenous()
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
