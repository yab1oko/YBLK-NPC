package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.RoleService;

import java.util.EnumSet;

/**
 * Guards keep their area clear: monsters inside it, and creatures attacking players or allied NPCs there, become
 * targets even if the NPC's combat settings would ignore them.
 */
public class NpcGuardGoal extends TargetGoal {
    private final NpcEntity npc;
    @Nullable
    private LivingEntity candidate;
    private int scanCooldown;

    public NpcGuardGoal(NpcEntity npc) {
        super(npc, true, false);
        this.npc = npc;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!npc.combat().enabled || npc.getTarget() != null || !RoleService.guards(npc) || --scanCooldown > 0) {
            return false;
        }
        scanCooldown = 10;
        candidate = find();
        return candidate != null;
    }

    @Nullable
    private LivingEntity find() {
        RoleData role = npc.role();
        BlockPos post = npc.post();
        Vec3 center = post != null ? Vec3.atBottomCenterOf(post) : npc.position();
        double radius = role.guardRadius;
        AABB area = new AABB(center, center).inflate(radius, Math.min(radius, 12.0), radius);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity entity : npc.level().getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (entity == npc || NpcTargeting.isAlly(npc, entity) || entity instanceof Player
                    || entity.distanceToSqr(center) > radius * radius || !isThreat(role, entity)) {
                continue;
            }
            double distance = npc.distanceToSqr(entity);
            if (distance < bestDistance && npc.getSensing().hasLineOfSight(entity)) {
                best = entity;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean isThreat(RoleData role, LivingEntity entity) {
        if (role.guardMonsters && entity instanceof Enemy) {
            return true;
        }
        if (role.guardPlayers && entity instanceof Mob mob && mob.getTarget() != null) {
            LivingEntity victim = mob.getTarget();
            return victim instanceof Player player && !player.isCreative() && !player.isSpectator()
                    || victim instanceof NpcEntity other && (other == npc || NpcTargeting.isAlly(npc, other));
        }
        return NpcTargeting.isEnemy(npc, entity);
    }

    @Override
    public void start() {
        npc.setTarget(candidate);
        super.start();
    }

    @Override
    protected double getFollowDistance() {
        return Math.max(npc.role().guardRadius * 1.5, super.getFollowDistance());
    }
}
