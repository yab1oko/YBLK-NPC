package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcInventory;

/** With the automatic fighting style: takes out a ranged weapon for distant targets and the best melee weapon up close. */
public final class WeaponSwitchHandler implements ItemUseHandler {
    private static final double RANGED_FROM = 7.0;
    private static final double MELEE_UNDER = 3.5;

    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        LivingEntity target = npc.getTarget();
        if (!npc.inventorySettings().switchWeapons || target == null || npc.combat().style != CombatData.Style.AUTO
                || !user.switchReady() || npc.isUsingItem()) {
            return false;
        }
        double distance = npc.distanceTo(target);
        ItemStack main = npc.getMainHandItem();
        boolean holdingRanged = isUsableRanged(npc, main);
        NpcInventory inventory = npc.inventory();
        if (distance > RANGED_FROM && !holdingRanged) {
            int slot = inventory.find(stack -> isUsableRanged(npc, stack));
            if (slot >= 0 && user.swapIntoHand(slot, InteractionHand.MAIN_HAND)) {
                user.switched();
                return true;
            }
        } else if (distance < MELEE_UNDER) {
            double current = holdingRanged ? -1.0 : meleeScore(main);
            int best = -1;
            double bestScore = current;
            for (int i = 0; i < inventory.activeSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (!stack.isEmpty() && RangedWeapons.find(stack) == null) {
                    double score = meleeScore(stack);
                    if (score > bestScore) {
                        best = i;
                        bestScore = score;
                    }
                }
            }
            if (best >= 0 && user.swapIntoHand(best, InteractionHand.MAIN_HAND)) {
                user.switched();
                return true;
            }
        }
        return false;
    }

    private static boolean isUsableRanged(NpcEntity npc, ItemStack stack) {
        RangedWeapon weapon = RangedWeapons.find(stack);
        return weapon != null && weapon.isUsable(npc, stack);
    }

    /** Attack damage the item adds in the main hand; 0 for non-weapons. */
    private static double meleeScore(ItemStack stack) {
        double score = 0.0;
        for (AttributeModifier modifier : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                score += modifier.getAmount();
            }
        }
        return score;
    }
}
