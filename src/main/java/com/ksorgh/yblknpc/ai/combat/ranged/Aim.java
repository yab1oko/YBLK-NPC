package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Aiming shared by projectile weapons: lead the target's body with an arc that grows with distance. */
final class Aim {
    private Aim() {
    }

    static void shootAt(NpcEntity npc, Projectile projectile, LivingEntity target, float velocity, double arcFactor) {
        double dx = target.getX() - npc.getX();
        double dy = target.getY(0.3333) - projectile.getY();
        double dz = target.getZ() - npc.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        projectile.shoot(dx, dy + horizontal * arcFactor, dz, velocity, NpcCombat.inaccuracy(npc));
    }
}
