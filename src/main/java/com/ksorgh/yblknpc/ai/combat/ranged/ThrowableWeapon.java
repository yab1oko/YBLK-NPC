package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Snowballs, eggs and splash or lingering potions held in the hand are thrown at the target. */
public final class ThrowableWeapon implements RangedWeapon {
    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem() instanceof SnowballItem || stack.getItem() instanceof EggItem
                || stack.getItem() instanceof ThrowablePotionItem;
    }

    @Override
    public float range(NpcEntity npc, ItemStack stack) {
        return Math.min(npc.combat().rangedRange, stack.getItem() instanceof ThrowablePotionItem ? 10.0F : 16.0F);
    }

    @Override
    public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
        long now = npc.level().getGameTime();
        if (!canSee || !state.ready(now)) {
            return;
        }
        ThrowableItemProjectile projectile;
        float velocity;
        double arc;
        if (stack.getItem() instanceof ThrowablePotionItem) {
            ThrownPotion potion = new ThrownPotion(npc.level(), npc);
            potion.setXRot(potion.getXRot() + 20.0F);
            projectile = potion;
            velocity = 0.75F;
            arc = 0.2;
        } else if (stack.getItem() instanceof EggItem) {
            projectile = new ThrownEgg(npc.level(), npc);
            velocity = 1.5F;
            arc = 0.12;
        } else {
            projectile = new Snowball(npc.level(), npc);
            velocity = 1.5F;
            arc = 0.12;
        }
        ItemStack thrown = stack.copy();
        thrown.setCount(1);
        projectile.setItem(thrown);
        Aim.shootAt(npc, projectile, target, velocity, arc);
        npc.playSound(stack.getItem() instanceof ThrowablePotionItem ? SoundEvents.SPLASH_POTION_THROW : SoundEvents.SNOWBALL_THROW,
                0.5F, 0.4F / (npc.getRandom().nextFloat() * 0.4F + 0.8F));
        npc.level().addFreshEntity(projectile);
        if (!(stack.getItem() instanceof ThrowablePotionItem && npc.inventorySettings().unlimitedPotions)) npc.consumeHeld(stack);
        state.fired(now, npc.combat().rangedCooldown);
    }
}
