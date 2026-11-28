package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.data.CombatRoleData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;

public final class NpcRoleGoal extends Goal {
    private final NpcEntity npc;
    private LivingEntity patient;
    private long nextAction;
    private boolean distancing;
    private boolean approaching;
    public NpcRoleGoal(NpcEntity npc){this.npc=npc;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    private LivingEntity patient(){var role=npc.combat().role;return npc.level().getEntitiesOfClass(LivingEntity.class,npc.getBoundingBox().inflate(16,8,16),e->e.isAlive()&&e.getHealth()<e.getMaxHealth()*role.healThreshold&&NpcCombatRoles.canHeal(npc,e)).stream().min(java.util.Comparator.comparingDouble(e->e.getHealth()/e.getMaxHealth())).orElse(null);}
    @Override public boolean canUse(){var kind=npc.combat().role.kind;if(!npc.combat().enabled||npc.isRetreating()||npc.itemUser().isConsuming())return false;patient=kind==CombatRoleData.Kind.HEALER?patient():null;return kind==CombatRoleData.Kind.MAGE&&npc.getTarget()!=null||kind==CombatRoleData.Kind.HEALER&&(patient!=null||npc.getTarget()!=null);}
    @Override public boolean canContinueToUse(){return canUse();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void stop() {
        distancing = false;
        approaching = false;
        npc.getNavigation().stop();
        npc.getMoveControl().strafe(0, 0);
    }
    @Override public void tick(){
        var role = npc.combat().role;
        var threat = npc.getTarget();
        var target = role.kind == CombatRoleData.Kind.HEALER ? patient : threat;
        boolean inCastRange = target != null && npc.distanceTo(target) <= role.distance && npc.getSensing().hasLineOfSight(target);
        if (target != null) npc.getLookControl().setLookAt(target, 20.0F, 20.0F);

        // A healer may have both a patient ahead and a threat behind it. Choose one movement
        // destination for this tick; the ability below can still be used while backing away.
        distancing = threat != null && npc.distanceTo(threat) < role.distance * (distancing ? 0.80 : 0.65);
        if (distancing && !npc.isFrozen()) {
            Vec3 away = npc.position().subtract(threat.position()).normalize().scale(3.0);
            npc.pathRequests().moveTo(this, new Vec3(npc.getX() + away.x, npc.getY(), npc.getZ() + away.z), npc.combat().chaseSpeed);
            approaching = false;
        } else if (target != null) {
            approaching = !inCastRange || (approaching && npc.distanceTo(target) > role.distance * 0.90);
            if (approaching && !npc.isFrozen()) npc.pathRequests().moveTo(this, target, npc.combat().chaseSpeed);
            else if (npc.getNavigation().isInProgress()) npc.getNavigation().stop();
        } else if (npc.getNavigation().isInProgress()) {
            npc.getNavigation().stop();
        }
        if (!inCastRange) return;
        long now=npc.level().getGameTime();if(now<nextAction)return;
        if(npc.magic().enabled&&com.ksorgh.yblknpc.compat.CompatHooks.isLoaded("irons_spellbooks"))return;
        double dx=target.getX()-npc.getX(),dz=target.getZ()-npc.getZ(),dy=target.getEyeY()-.25-npc.getEyeY();
        if(role.kind==CombatRoleData.Kind.HEALER){var potion=new NpcHealingPotion(npc,(float)role.healAmount);potion.setPos(npc.getX(),npc.getEyeY()-.1,npc.getZ());potion.shoot(dx,dy+Math.sqrt(dx*dx+dz*dz)*.2,dz,.75F,1);npc.level().addFreshEntity(potion);nextAction=now+role.healCooldown;}
        else{if(NpcTargeting.isAlly(npc,target))return;var bolt=new NpcMagicBolt(npc,(float)role.projectilePower,role.effect);bolt.setPos(npc.getX(),npc.getEyeY()-.1,npc.getZ());bolt.shoot(dx,dy,dz,1.25F,0);npc.level().addFreshEntity(bolt);nextAction=now+role.projectileCooldown;}
        npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);npc.startRangedModelAnimation(target);
    }
}
