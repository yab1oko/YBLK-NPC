package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;

/** Vanilla spiders have no separate limb attack animation: their visible attack is the real vanilla leap goal. */
public final class NpcDisguiseLeapGoal extends LeapAtTargetGoal {
    private final NpcEntity npc;

    public NpcDisguiseLeapGoal(NpcEntity npc) {
        // Spider.registerGoals in Minecraft 1.20.1 installs LeapAtTargetGoal(this, 0.4F).
        super(npc, 0.4F);
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        var type = npc.appearance().disguiseType();
        return (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) && npc.combat().enabled
                && !npc.isFrozen() && !npc.isRetreating() && !npc.itemUser().isConsuming() && super.canUse();
    }
}
