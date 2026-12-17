package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcInventory;

/**
 * Throws harmful splash or lingering potions from the inventory at a target a few blocks away, and a healing splash
 * potion at its own feet when hurt and nothing drinkable is left.
 */
public final class PotionThrowHandler implements ItemUseHandler {
    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        if (!npc.inventorySettings().throwPotions || !user.throwReady() || !user.potionAttackReady()) {
            return false;
        }
        NpcInventory inventory = npc.inventory();
        LivingEntity target = npc.getTarget();
        if (npc.getHealth() < npc.getMaxHealth() * npc.inventorySettings().healThreshold) {
            int heal = inventory.find(stack -> stack.getItem() instanceof ThrowablePotionItem && isCategory(stack, MobEffectCategory.BENEFICIAL));
            if (heal >= 0 && inventory.find(HealingHandler::isHealingDrink) < 0) {
                throwAt(npc, inventory, heal, null);
                user.thrown(60);
                return true;
            }
        }
        if (target == null || !npc.getSensing().hasLineOfSight(target)) {
            return false;
        }
        double distance = npc.distanceTo(target);
        if (distance < 3.0 || distance > 10.0) {
            return false;
        }
        int harmful = inventory.find(stack -> stack.getItem() instanceof ThrowablePotionItem && isCategory(stack, MobEffectCategory.HARMFUL));
        if (harmful < 0) {
            return false;
        }
        throwAt(npc, inventory, harmful, target);
        user.thrown(80);
        return true;
    }

    private static boolean isCategory(ItemStack stack, MobEffectCategory category) {
        for (MobEffectInstance effect : stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,PotionContents.EMPTY).getAllEffects()) {
            if (effect.getEffect().value().getCategory() == category) {
                return true;
            }
        }
        return false;
    }

    private static void throwAt(NpcEntity npc, NpcInventory inventory, int slot, LivingEntity target) {
        ItemStack source = inventory.getItem(slot);
        ItemStack potion = npc.inventorySettings().unlimitedPotions ? source.copyWithCount(1) : source.split(1);
        npc.itemUser().reservePotionAttack();
        inventory.setChanged();
        ThrownPotion thrown = new ThrownPotion(npc.level(), npc);
        thrown.setItem(potion);
        if (target == null) {
            thrown.shoot(0.0, -1.0, 0.0, 0.3F, 0.0F);
        } else {
            double dx = target.getX() + target.getDeltaMovement().x - npc.getX();
            double dy = target.getEyeY() - 1.1 - npc.getY();
            double dz = target.getZ() + target.getDeltaMovement().z - npc.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            thrown.setXRot(thrown.getXRot() + 20.0F);
            thrown.shoot(dx, dy + horizontal * 0.2, dz, 0.75F, NpcCombat.inaccuracy(npc) / 2.0F);
        }
        npc.playSound(SoundEvents.SPLASH_POTION_THROW, 0.8F, 0.8F + npc.getRandom().nextFloat() * 0.4F);
        npc.level().addFreshEntity(thrown);
    }
}
