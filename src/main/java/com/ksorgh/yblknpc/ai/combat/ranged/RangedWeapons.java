package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry of ranged weapon behaviors. Mod-specific handlers (guns) are put first, so they win over the generic
 * vanilla ones; any item extending BowItem, CrossbowItem or ProjectileWeaponItem works through the generic ones.
 */
public final class RangedWeapons {
    private static final List<RangedWeapon> WEAPONS = new CopyOnWriteArrayList<>(List.of(
            new CrossbowWeapon(), new BowWeapon(), new TridentWeapon(), new ThrowableWeapon()));

    private RangedWeapons() {
    }

    public static void register(RangedWeapon weapon) {
        WEAPONS.add(weapon);
    }

    /** Registers a handler that takes priority over all existing ones. */
    public static void registerFirst(RangedWeapon weapon) {
        WEAPONS.add(0, weapon);
    }

    @Nullable
    public static RangedWeapon find(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (RangedWeapon weapon : WEAPONS) {
            if (weapon.matches(stack)) {
                return weapon;
            }
        }
        return null;
    }
}
