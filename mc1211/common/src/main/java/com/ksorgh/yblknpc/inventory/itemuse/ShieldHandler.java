package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ShieldItem;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Readies a shield from the inventory in a fight and raises it when the target swings, aims or shoots. */
public final class ShieldHandler implements ItemUseHandler {
    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        LivingEntity target = npc.getTarget();
        if (!npc.inventorySettings().useShield || target == null || npc.combat().role.kind==com.ksorgh.yblknpc.data.CombatRoleData.Kind.TANK&&!npc.combat().role.shield) {
            return false;
        }
        if (!(npc.getOffhandItem().getItem() instanceof ShieldItem)) {
            if (npc.getOffhandItem().isEmpty()) {
                int slot = npc.inventory().find(stack -> stack.getItem() instanceof ShieldItem);
                if (slot >= 0) {
                    return user.swapIntoHand(slot, InteractionHand.OFF_HAND);
                }
            }
            return false;
        }
        double distance = npc.distanceTo(target);
        boolean threatened = distance < 4.5 && target.swinging
                || distance < 24.0 && target.isUsingItem()
                || !npc.level().getEntitiesOfClass(Projectile.class, npc.getBoundingBox().inflate(5.0),
                        projectile -> projectile.getOwner() == target && projectile.getDeltaMovement().lengthSqr() > 0.2).isEmpty();
        if (threatened && npc.getRandom().nextFloat() < 0.7F) {
            user.block(20 + npc.getRandom().nextInt(20));
            return true;
        }
        return false;
    }
}
