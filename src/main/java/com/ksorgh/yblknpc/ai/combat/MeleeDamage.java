package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.UUID;

public final class MeleeDamage {
    private static final UUID COMBO_MODIFIER = UUID.fromString("6a1f3e2c-6f0b-4c1e-9b0c-4f5a6c7d8e91");

    private MeleeDamage() {}

    /** Hits a target with the NPC's attack damage scaled by a combo multiplier. */
    public static boolean strike(Mob npc, LivingEntity victim, double multiplier) {
        AttributeInstance damage = npc.getAttribute(Attributes.ATTACK_DAMAGE);
        boolean modified = damage != null && Math.abs(multiplier - 1.0) > 1.0E-4;
        if (modified) {
            damage.removeModifier(COMBO_MODIFIER);
            damage.addTransientModifier(new AttributeModifier(COMBO_MODIFIER, "yblk_npc combo", multiplier - 1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        try {
            return npc.doHurtTarget(victim);
        } finally {
            if (modified) {
                damage.removeModifier(COMBO_MODIFIER);
            }
        }
    }
}
