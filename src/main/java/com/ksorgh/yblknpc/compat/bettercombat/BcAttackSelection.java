package com.ksorgh.yblknpc.compat.bettercombat;

import net.bettercombat.api.AttackHand;
import net.bettercombat.api.ComboState;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Which Better Combat attack comes next, chosen the way Better Combat 1.9.0 chooses it for players
 * ({@code PlayerAttackHelper.getCurrentAttack}): its methods take a Player, so the same rules are applied here to an
 * NPC - dual wielding alternates the hands, attacks are filtered by their conditions and taken in combo order.
 */
public final class BcAttackSelection {
    private BcAttackSelection() {
    }

    /** As for players, the offhand counts as empty while either hand holds a two-handed weapon. */
    public static ItemStack offhand(LivingEntity entity) {
        WeaponAttributes main = WeaponRegistry.getAttributes(entity.getMainHandItem());
        WeaponAttributes off = WeaponRegistry.getAttributes(entity.getOffhandItem());
        if (main != null && main.isTwoHanded() || off != null && off.isTwoHanded()) {
            return ItemStack.EMPTY;
        }
        return entity.getOffhandItem();
    }

    public static boolean isDualWielding(LivingEntity entity) {
        WeaponAttributes main = WeaponRegistry.getAttributes(entity.getMainHandItem());
        WeaponAttributes off = WeaponRegistry.getAttributes(offhand(entity));
        return main != null && !main.isTwoHanded() && off != null && !off.isTwoHanded();
    }

    /** The attack for this combo count, or null if the held weapon has no Better Combat attacks. */
    @Nullable
    public static AttackHand currentAttack(LivingEntity entity, int comboCount) {
        if (isDualWielding(entity)) {
            boolean offHand = comboCount % 2 == 1;
            ItemStack stack = offHand ? offhand(entity) : entity.getMainHandItem();
            WeaponAttributes attributes = WeaponRegistry.getAttributes(stack);
            if (attributes != null && attributes.attacks() != null) {
                int handCombo = (offHand && comboCount > 0 ? comboCount - 1 : comboCount) / 2;
                return select(handCombo, attributes, entity, offHand, stack);
            }
            return null;
        }
        ItemStack stack = entity.getMainHandItem();
        WeaponAttributes attributes = WeaponRegistry.getAttributes(stack);
        return attributes != null && attributes.attacks() != null ? select(comboCount, attributes, entity, false, stack) : null;
    }

    @Nullable
    private static AttackHand select(int comboCount, WeaponAttributes attributes, LivingEntity entity, boolean offHand, ItemStack stack) {
        WeaponAttributes.Attack[] attacks = Arrays.stream(attributes.attacks())
                .filter(attack -> attack.conditions() == null
                        || Arrays.stream(attack.conditions()).allMatch(condition -> evaluate(condition, entity, offHand)))
                .toArray(WeaponAttributes.Attack[]::new);
        if (attacks.length == 0) {
            return null;
        }
        int index = Math.max(0, comboCount) % attacks.length;
        return new AttackHand(attacks[index], new ComboState(index + 1, attacks.length), offHand, attributes, stack);
    }

    private static boolean evaluate(@Nullable WeaponAttributes.Condition condition, LivingEntity entity, boolean offHand) {
        if (condition == null) {
            return true;
        }
        return switch (condition) {
            case NOT_DUAL_WIELDING -> !isDualWielding(entity);
            case DUAL_WIELDING_ANY -> isDualWielding(entity);
            case DUAL_WIELDING_SAME -> isDualWielding(entity) && entity.getMainHandItem().getItem() == offhand(entity).getItem();
            case DUAL_WIELDING_SAME_CATEGORY -> {
                if (!isDualWielding(entity)) {
                    yield false;
                }
                WeaponAttributes main = WeaponRegistry.getAttributes(entity.getMainHandItem());
                WeaponAttributes off = WeaponRegistry.getAttributes(offhand(entity));
                yield main.category() != null && !main.category().isEmpty() && main.category().equals(off.category());
            }
            case NO_OFFHAND_ITEM -> offhand(entity).isEmpty();
            // Better Combat 1.9.0's own check for this condition never fails; kept the same so NPCs attack like players.
            case OFF_HAND_SHIELD -> true;
            case MAIN_HAND_ONLY -> !offHand;
            case OFF_HAND_ONLY -> offHand;
            case MOUNTED -> entity.getVehicle() != null;
            case NOT_MOUNTED -> entity.getVehicle() == null;
        };
    }
}
