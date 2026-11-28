package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import java.util.*;

/** Vanilla only exposes LivingDeathEvent for living entities. Records the immediate source of object destruction. */
public final class AssignedObjects {
    private record Hit(Entity target,ServerPlayer player,long until) { }
    private static final Map<UUID,Hit> HITS=new LinkedHashMap<>();
    public static void hit(Entity target,LivingEntity attacker){
        if(target instanceof LivingEntity||target.level().isClientSide||target.getServer()==null)return;var manager=FactionManager.get(target.getServer());if(!manager.mobs().isMapped(target.getType()))return;
        if(attacker instanceof ServerPlayer player){if(HITS.size()>=256)HITS.remove(HITS.keySet().iterator().next());HITS.put(target.getUUID(),new Hit(target,player,target.level().getGameTime()+2));}
        for(var npc:target.level().getEntitiesOfClass(NpcEntity.class,target.getBoundingBox().inflate(64,16,64)))if(npc.combat().enabled&&npc.combat().defendAllies&&npc.getTarget()==null&&npc.distanceToSqr(target)<=npc.combat().aggroRadius*npc.combat().aggroRadius&&manager.relation(npc.factionId(),manager.mobFaction(target))==Relation.ALLY&&!NpcTargeting.isAlly(npc,attacker)&&npc.canAttack(attacker))npc.setTarget(attacker);
    }
    public static void tick() {
        for (var iterator = HITS.values().iterator(); iterator.hasNext();) {
            var hit = iterator.next();
            if (hit.target.isRemoved()) {
                if (hit.target.getRemovalReason() == Entity.RemovalReason.KILLED) assignedKill(hit.player, hit.target);
                iterator.remove();
            } else if (hit.target.level().getGameTime() > hit.until) iterator.remove();
        }
    }
    public static void assignedKill(ServerPlayer player, Entity target) {
        var manager = FactionManager.get(player.server);
        if (manager.mobs().isMapped(target.getType())) {
            var faction = manager.getOrNeutral(manager.mobFaction(target));
            Reputation.applyKill(player, manager, faction, faction.kills(manager.rules()));
        }
    }
    public static void clear() { HITS.clear(); }
}
