package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Fights back against whoever hurt the NPC (unless it is an ally) and calls allied NPCs for help. */
public class NpcRetaliateGoal extends HurtByTargetGoal {
    private final NpcEntity npc;

    public NpcRetaliateGoal(NpcEntity npc) {
        super(npc);
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        LivingEntity attacker = npc.getLastHurtByMob();
        return npc.combat().enabled && npc.combat().retaliate && attacker != null
                && !NpcTargeting.isAlly(npc, attacker) && super.canUse();
    }

    @Override
    public void start() {
        super.start();
        LivingEntity attacker = npc.getTarget();
        if (attacker != null) {
            NpcTargeting.alertAllies(npc, attacker);
        }
    }
}
