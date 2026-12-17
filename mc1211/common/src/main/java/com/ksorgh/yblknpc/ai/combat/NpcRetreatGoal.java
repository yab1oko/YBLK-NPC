package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** Runs away from the target while health is below the retreat threshold. */
public class NpcRetreatGoal extends Goal {
    private final NpcEntity npc;
    private int repath;

    public NpcRetreatGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return npc.isRetreating() && npc.getTarget() != null && !npc.isImmovable();
    }

    @Override
    public void start() {
        repath = 0;
    }

    @Override
    public void tick() {
        LivingEntity target = npc.getTarget();
        if (target == null || --repath > 0) {
            return;
        }
        repath = 20;
        Vec3 away = DefaultRandomPos.getPosAway(npc, 16, 7, target.position());
        if (away != null) {
            npc.pathRequests().moveTo(this, away, npc.combat().chaseSpeed * 1.25);
        }
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
    }
}
