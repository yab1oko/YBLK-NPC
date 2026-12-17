package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Moves a Totem of Undying into the offhand at low health, so the vanilla totem rescue can trigger. */
public final class TotemHandler implements ItemUseHandler {
    @Override
    public boolean tryUse(NpcEntity npc, NpcItemUser user) {
        if (!npc.inventorySettings().useTotem || npc.getHealth() > npc.getMaxHealth() * npc.inventorySettings().healThreshold) {
            return false;
        }
        if (npc.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || npc.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            return false;
        }
        int slot = npc.inventory().find(stack -> stack.is(Items.TOTEM_OF_UNDYING));
        return slot >= 0 && user.swapIntoHand(slot, InteractionHand.OFF_HAND);
    }
}
