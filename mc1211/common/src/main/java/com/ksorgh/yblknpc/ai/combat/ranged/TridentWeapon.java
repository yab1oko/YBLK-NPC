package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Tridents are thrown as a copy, so the NPC keeps its own; the thrown one cannot be picked up. */
public final class TridentWeapon implements RangedWeapon {
    private static final int WIND_UP = 10;
    /** A trident is never thrown more often than this. */
    private static final int MIN_INTERVAL = 30;

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem() instanceof TridentItem;
    }

    @Override
    public float range(NpcEntity npc, ItemStack stack) {
        return Math.min(npc.combat().rangedRange, 20.0F);
    }

    @Override
    public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
        long now = npc.level().getGameTime();
        if (!canSee) {
            stop(npc, stack, state);
            return;
        }
        if (!RangedWeapon.isUsing(npc, stack)) {
            if (!npc.isUsingItem() && state.remaining(now) <= WIND_UP) {
                InteractionHand hand = npc.handHolding(stack);
                npc.startUsingItem(hand);
            }
            return;
        }
        if (npc.getTicksUsingItem() >= WIND_UP && state.ready(now)) {
            npc.stopUsingItem();
            ThrownTrident trident = new ThrownTrident(npc.level(), npc, stack.copy());
            Aim.shootAt(npc, trident, target, 1.6F, 0.2);
            trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            npc.playSound(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.0F / (npc.getRandom().nextFloat() * 0.4F + 0.8F));
            npc.level().addFreshEntity(trident);
            state.fired(now, Math.max(MIN_INTERVAL, npc.combat().rangedCooldown));
        }
    }
}
