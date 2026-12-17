package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Bows and every other projectile weapon that is drawn and released (not crossbows). */
public final class BowWeapon implements RangedWeapon {
    private static final int FULL_DRAW = 20;

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem() instanceof BowItem
                || stack.getItem() instanceof ProjectileWeaponItem && !(stack.getItem() instanceof CrossbowItem);
    }

    @Override
    public boolean isUsable(NpcEntity npc, ItemStack stack) {
        return !npc.getProjectile(stack).isEmpty();
    }

    @Override
    public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
        long now = npc.level().getGameTime();
        if (!canSee) {
            stop(npc, stack, state);
            return;
        }
        if (!RangedWeapon.isUsing(npc, stack)) {
            // The draw overlaps the end of the shot delay; it waits while the NPC eats, drinks or blocks.
            if (!npc.isUsingItem() && state.remaining(now) <= FULL_DRAW) {
                InteractionHand hand = npc.handHolding(stack);
                npc.startUsingItem(hand);
            }
            return;
        }
        int drawn = npc.getTicksUsingItem();
        if (drawn >= FULL_DRAW && state.ready(now)) {
            npc.stopUsingItem();
            shoot(npc, stack, target, BowItem.getPowerForTime(drawn));
            state.fired(now, NpcCombat.shotDelay(npc, FULL_DRAW + 1));
        }
    }

    private static void shoot(NpcEntity npc, ItemStack bow, LivingEntity target, float power) {
        ItemStack ammo = npc.getProjectile(bow);
        if (ammo.isEmpty()) {
            return;
        }
        AbstractArrow arrow = ProjectileUtil.getMobArrow(npc, ammo, power,bow);
        if (bow.getItem() instanceof BowItem bowItem) {
            arrow = com.ksorgh.yblknpc.platform.ItemPlatform.arrow(bowItem, arrow,bow,ammo);
        }
        Aim.shootAt(npc, arrow, target, 1.6F * Math.max(0.5F, power), 0.2);
        if (npc.consumeAmmo(ammo)) {
            arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        } else {
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        npc.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (npc.getRandom().nextFloat() * 0.4F + 0.8F));
        npc.level().addFreshEntity(arrow);
    }
}
