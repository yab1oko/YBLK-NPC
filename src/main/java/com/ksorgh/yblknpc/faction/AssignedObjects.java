package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Vanilla only exposes LivingDeathEvent for living entities. Records the immediate source of object destruction. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class AssignedObjects {
    private record Hit(Entity target,ServerPlayer player,long until) { }
    private static final Map<UUID,Hit> HITS=new LinkedHashMap<>();
    private static void hit(Entity target,LivingEntity attacker){
        if(target instanceof LivingEntity||target.level().isClientSide||target.getServer()==null)return;var manager=FactionManager.get(target.getServer());if(!manager.mobs().isMapped(target.getType()))return;
        if(attacker instanceof ServerPlayer player){if(HITS.size()>=256)HITS.remove(HITS.keySet().iterator().next());HITS.put(target.getUUID(),new Hit(target,player,target.level().getGameTime()+2));}
        for(var npc:target.level().getEntitiesOfClass(NpcEntity.class,target.getBoundingBox().inflate(64,16,64)))if(npc.combat().enabled&&npc.combat().defendAllies&&npc.getTarget()==null&&npc.distanceToSqr(target)<=npc.combat().aggroRadius*npc.combat().aggroRadius&&manager.relation(npc.factionId(),manager.mobFaction(target))==Relation.ALLY&&!NpcTargeting.isAlly(npc,attacker)&&npc.canAttack(attacker))npc.setTarget(attacker);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event){hit(event.getTarget(),event.getEntity());}
    @SubscribeEvent public static void projectile(ProjectileImpactEvent event){if(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult result&&event.getProjectile().getOwner() instanceof LivingEntity owner)hit(result.getEntity(),owner);}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){if(event.phase!=TickEvent.Phase.END)return;for(var iterator=HITS.values().iterator();iterator.hasNext();){var hit=iterator.next();if(hit.target.isRemoved()){if(hit.target.getRemovalReason()==Entity.RemovalReason.KILLED)FactionEvents.assignedKill(hit.player,hit.target);iterator.remove();}else if(hit.target.level().getGameTime()>hit.until)iterator.remove();}}
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event){HITS.clear();}
}
