package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * Crossbows go through the vanilla item code: holding "use" charges them (loading ammo through
 * {@link NpcEntity#getProjectile}), and the NPC, being a crossbow mob, aims the bolts at its target.
 */
public final class CrossbowWeapon implements RangedWeapon {
    /** Ticks between a finished charge and the shot, as for players taking aim. */
    private static final int AIM_TICKS = 5;

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem() instanceof CrossbowItem;
    }

    @Override
    public boolean isUsable(NpcEntity npc, ItemStack stack) {
        return CrossbowItem.isCharged(stack) || !npc.getProjectile(stack).isEmpty();
    }

    @Override
    public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
        long now = npc.level().getGameTime();
        InteractionHand hand = npc.handHolding(stack);
        if (CrossbowItem.isCharged(stack)) {
            if (canSee && state.ready(now) && (!(state.marker instanceof Long aimUntil) || now >= aimUntil)) {
                CrossbowItem.performShooting(npc.level(), npc, hand, stack, 1.6F, NpcCombat.inaccuracy(npc));
                CrossbowItem.setCharged(stack, false);
                npc.onCrossbowAttackPerformed();
                // Charging again happens during the delay; the delay is never shorter than the charge itself.
                state.fired(now, NpcCombat.shotDelay(npc, CrossbowItem.getChargeDuration(stack) + AIM_TICKS));
            }
            return;
        }
        if (!RangedWeapon.isUsing(npc, stack)) {
            if (!npc.isUsingItem()) {
                npc.startUsingItem(hand);
            }
            return;
        }
        if (npc.getTicksUsingItem() >= CrossbowItem.getChargeDuration(stack)) {
            npc.releaseUsingItem();
            if (CrossbowItem.isCharged(stack)) state.marker = now + AIM_TICKS;
        }
    }

    @Override
    public boolean isReloading(NpcEntity npc, ItemStack stack, RangedState state) {
        return !CrossbowItem.isCharged(stack) && RangedWeapon.isUsing(npc, stack);
    }
}
