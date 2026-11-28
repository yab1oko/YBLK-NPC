package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * How an NPC uses one kind of ranged weapon. New weapon types (including modded guns) are supported by
 * registering an implementation in {@link RangedWeapons}. The {@link RangedState} passed in belongs to the NPC and
 * survives goal rebuilds and saving; handlers fire only when {@link RangedState#ready} and do any drawing, charging,
 * bolting or reloading while they wait, so those times overlap with the shot delay instead of adding to it.
 */
public interface RangedWeapon {
    boolean matches(ItemStack stack);

    /** Identifies the weapon kind; when it changes, bursts and reloads restart. */
    default String key(ItemStack stack) {
        return String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** The NPC just took this weapon in hand. */
    default void equip(NpcEntity npc, ItemStack stack, RangedState state) {
    }

    default float range(NpcEntity npc, ItemStack stack) {
        return npc.combat().rangedRange;
    }

    default float preferredRange(NpcEntity npc, ItemStack stack) {
        return npc.combat().preferredRange;
    }

    /**
     * Called every tick while the target is within range. Aims, draws, charges or reloads and fires when ready.
     *
     * @param canSee whether the target has been in sight long enough to shoot
     */
    void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee);

    /** The NPC stopped using the weapon (target lost, weapon switched): release it if it was being drawn. */
    default void stop(NpcEntity npc, ItemStack stack, RangedState state) {
        if (isUsing(npc, stack)) {
            npc.stopUsingItem();
        }
    }

    /** True while the weapon cannot fire for a while; the AI may look for cover meanwhile. */
    default boolean isReloading(NpcEntity npc, ItemStack stack, RangedState state) {
        return false;
    }

    /** Whether the weapon can fire at all right now (e.g. it has ammunition); otherwise the NPC fights in melee. */
    default boolean isUsable(NpcEntity npc, ItemStack stack) {
        return true;
    }

    /** Whether the NPC is drawing or charging this very weapon (not eating, drinking or blocking with a shield). */
    static boolean isUsing(NpcEntity npc, ItemStack stack) {
        return npc.isUsingItem() && npc.getUseItem() == stack;
    }
}
