package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** Picks the nearest visible enemy within the aggro radius; drops it once it stops being an enemy. */
public class NpcTargetGoal extends TargetGoal {
    private final NpcEntity npc;
    @Nullable
    private LivingEntity candidate;
    private int scanCooldown;

    public NpcTargetGoal(NpcEntity npc) {
        super(npc, true, false);
        this.npc = npc;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!npc.combat().enabled || npc.getTarget() != null) {
            return false;
        }
        if (--scanCooldown > 0) {
            return false;
        }
        scanCooldown = 10;
        candidate = NpcTargeting.nearestEnemy(npc, npc.combat().aggroRadius);
        return candidate != null;
    }

    @Override
    public void start() {
        npc.setTarget(candidate);
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = npc.getTarget();
        return target != null && NpcTargeting.isEnemy(npc, target) && super.canContinueToUse();
    }

    @Override
    protected double getFollowDistance() {
        return Math.max(npc.combat().aggroRadius * 1.5, super.getFollowDistance());
    }
}
