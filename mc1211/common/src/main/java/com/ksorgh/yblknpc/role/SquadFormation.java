package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.List;
import java.util.Comparator;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class SquadFormation {
    private SquadFormation() {}
    public static NpcEntity leader(NpcEntity npc){var hire=npc.hire();if(hire==null||hire.leader==null||hire.leader.equals(npc.getUUID())||!(npc.level() instanceof ServerLevel level))return null;var entity=level.getEntity(hire.leader);return entity instanceof NpcEntity leader&&leader.isAlive()&&leader.hire()!=null&&leader.hire().owner.equals(hire.owner)?leader:null;}
    public static Vec3 destination(NpcEntity npc,LivingEntity target){
        var leader=leader(npc);if(leader==null||leader!=target)return target.position();int index=Math.max(0,npc.hire().formationSlot-1);double spacing=npc.formationSpacing();
        var offset=new Vec3((index%4-1.5)*spacing,0,(index/4+1)*spacing).yRot((float)-Math.toRadians(leader.getYRot()));return leader.position().add(offset);
    }
    public static List<NpcEntity> owned(ServerPlayer player){return player.serverLevel().getEntitiesOfClass(NpcEntity.class,player.getBoundingBox().inflate(64,32,64),n->n.hire()!=null&&n.hire().owner.equals(player.getUUID())&&n.isAlive()).stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(64).toList();}
    public static void join(ServerPlayer player,NpcEntity npc){
        var roster=owned(player);var leader=roster.stream().filter(n->n!=npc&&n.hire().leader!=null&&n.hire().leader.equals(n.getUUID())).findFirst().orElse(null);
        npc.hire().leader=leader==null?npc.getUUID():leader.getUUID();npc.hire().formationSlot=leader==null?0:roster.stream().filter(n->n.hire().leader!=null&&n.hire().leader.equals(leader.getUUID())).mapToInt(n->n.hire().formationSlot).max().orElse(0)+1;
    }
}
