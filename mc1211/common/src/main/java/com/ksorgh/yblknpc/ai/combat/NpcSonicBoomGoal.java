package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.api.MobMovesets;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;

/** Explicit opt-in Warden ranged ability: the verified 1.20.1 34/60/40-tick contract and 10 sonic damage. */
public final class NpcSonicBoomGoal extends Goal {
    private final NpcEntity npc;
    private LivingEntity target;
    private long began, nextReady;
    private boolean fired;
    public NpcSonicBoomGoal(NpcEntity npc) { this.npc=npc; setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
    private boolean enabled() { return npc.appearance().disguiseType()==EntityType.WARDEN && npc.appearance().animations.wardenSonicBoom
            && npc.combat().enabled && npc.combat().style!=CombatData.Style.MELEE && !npc.isRetreating() && !npc.itemUser().isConsuming()
            && !NpcCombat.wantsRanged(npc); }
    private boolean inRange(LivingEntity victim) { return victim!=null && victim.isAlive()
            && npc.position().subtract(victim.position()).horizontalDistance()<=Math.min(15,npc.combat().rangedRange)
            && Math.abs(npc.getY()-victim.getY())<=20; }
    @Override public boolean canUse() { var victim=npc.getTarget(); return enabled() && npc.level().getGameTime()>=nextReady
            && inRange(victim) && NpcCombat.edgeDistance(npc,victim)>MeleeProfile.vanilla(npc,victim).reach(); }
    @Override public boolean canContinueToUse() { return enabled() && npc.isAlive() && target!=null && target.isAlive()
            && npc.getTarget()==target && npc.level().getGameTime()-began<60; }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() {
        target=npc.getTarget(); began=npc.level().getGameTime(); fired=false;
        npc.getNavigation().stop(); npc.setAggressive(true);
        npc.startSonicBoomAnimation(); npc.playSound(SoundEvents.WARDEN_SONIC_CHARGE,3,1);
    }
    @Override public void tick() {
        npc.getLookControl().setLookAt(target,90,90);
        if (!fired && npc.level().getGameTime()-began>=34) {
            fired=true;
            if (npc.level().getGameTime()-began!=34) return;
            if (!inRange(target)) return;
            Vec3 from=npc.position().add(0,1.6,0), delta=target.getEyePosition().subtract(from), direction=delta.normalize();
            for(int i=1;i<Math.min(48,(int)delta.length()+7);i++) {
                Vec3 point=from.add(direction.scale(i));
                ((ServerLevel)npc.level()).sendParticles(ParticleTypes.SONIC_BOOM,point.x,point.y,point.z,1,0,0,0,0);
            }
            npc.playSound(SoundEvents.WARDEN_SONIC_BOOM,3,1);
            target.hurt(npc.damageSources().sonicBoom(npc),10);
            double resistance=1-target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            target.push(direction.x*2.5*resistance,direction.y*.5*resistance,direction.z*2.5*resistance);
        }
    }
    @Override public void stop() { nextReady=npc.level().getGameTime()+40; npc.cancelModelAttack(); npc.setAggressive(false); target=null; }
}
