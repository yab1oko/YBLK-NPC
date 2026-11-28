package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** A hired NPC attacks whoever hurts its employer and whatever its employer attacks. */
public class NpcDefendOwnerGoal extends TargetGoal {
    private final NpcEntity npc;
    @Nullable
    private LivingEntity candidate;
    private int hurtByTimestamp;
    private int hurtTimestamp;

    public NpcDefendOwnerGoal(NpcEntity npc) {
        super(npc, false);
        this.npc = npc;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        LivingEntity owner = npc.hireOwner();
        if (owner == null || !npc.combat().enabled) {
            return false;
        }
        LivingEntity attacker = owner.getLastHurtByMob();
        if (attacker != null && owner.getLastHurtByMobTimestamp() != hurtByTimestamp && valid(attacker)) {
            candidate = attacker;
            return true;
        }
        LivingEntity victim = owner.getLastHurtMob();
        if (victim != null && owner.getLastHurtMobTimestamp() != hurtTimestamp && valid(victim)) {
            candidate = victim;
            return true;
        }
        return false;
    }

    private boolean valid(LivingEntity target) {
        return !NpcTargeting.isAlly(npc, target) && canAttack(target, TargetingConditions.DEFAULT);
    }

    @Override
    public void start() {
        npc.setTarget(candidate);
        LivingEntity owner = npc.hireOwner();
        if (owner != null) {
            hurtByTimestamp = owner.getLastHurtByMobTimestamp();
            hurtTimestamp = owner.getLastHurtMobTimestamp();
        }
        super.start();
    }
}
