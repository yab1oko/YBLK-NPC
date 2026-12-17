package com.ksorgh.yblknpc.ai.combat.ranged;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;

/** Keep rejected damage separate from a projectile physically deflected by a shield. */
public final class ArrowContact {
    private ArrowContact() {}

    public static void rejected(NpcEntity target, DamageSource source, boolean cooldown) {
        // Vanilla rejects damage on the logical client even when the server embeds the arrow.
        // On the server only absorb a second hit inside the normal damage cooldown.
        if (!target.level().isClientSide && (!cooldown || source.is(DamageTypeTags.BYPASSES_COOLDOWN))) return;
        if (!(source.getDirectEntity() instanceof AbstractArrow arrow)
                || (arrow.getType() != EntityType.ARROW && arrow.getType() != EntityType.SPECTRAL_ARROW)
                || arrow.getPierceLevel() > 0 || !target.isAlive() || target.isInvulnerableTo(source)
                || target.isDamageSourceBlocked(source)) return;
        // Never return a fabricated successful hit. It would also apply potion effects,
        // knockback and an extra stuck arrow during the cooldown.
        arrow.discard();
    }
}
