package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * A plain (vanilla) melee swing: how far it reaches and when in the swing the hit lands. Better Combat weapons are
 * handled by Better Combat's own attack data instead (see the Better Combat bridge).
 *
 * @param upswing fraction of the attack interval before the hit lands
 */
public record MeleeProfile(double reach, double upswing) {
    public static MeleeProfile vanilla(NpcEntity npc, LivingEntity target) {
        if (npc.appearance().mob.enabled) return new MeleeProfile(npc.appearance().mob.reach * npc.appearance().scale, 0.25);
        // Same reach as vanilla mobs: twice the attacker's width plus the target's width.
        double reach = npc.getBbWidth() * 2.0 * 0.5 + 0.9 + target.getBbWidth() * 0.25;
        return new MeleeProfile(Math.max(1.6, reach), 0.25);
    }
}
