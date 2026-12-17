package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.action.*;
import com.ksorgh.yblknpc.ai.NpcMovement;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Owner-checked orders and formations; all world queries are bounded to the local command range. */
public final class NpcSquads {
    public static final String CHANNEL_MENU="companion_menu";
    private record Aim(int target,BlockPos point) { }
    private static final Map<ServerPlayer,Aim> AIMS=new WeakHashMap<>();
    private NpcSquads(){ }
    public static void init(){
        NbtTransfer.registerServer(CHANNEL_MENU,(player,tag)->{
            var owned=FleetOrders.roster(player);NpcEntity npc=owned.stream().filter(n->n.getId()==tag.getInt("Npc")).findFirst().orElse(owned.isEmpty()?null:owned.get(0));
            if(npc==null){player.displayClientMessage(Lang.gui("companion.none"),true);return;}
            var point=NbtUtil.getPos(tag,"Point");if(!validPoint(player,point))point=npc.blockPosition();
            AIMS.put(player,new Aim(tag.getInt("Target"),point));RoleService.sendFollower(player,npc);
        });
        Actions.register(ActionType.of("hire_npc",List.of(),(cfg,ctx)->{if(ctx.npc()!=null&&ctx.player()!=null&&RoleService.hire(ctx.player(),ctx.npc())){ctx.closeDialog();RoleService.sendFollower(ctx.player(),ctx.npc());}}));
        Actions.register(ActionType.of("companion_menu",List.of(),(cfg,ctx)->{if(ctx.npc()!=null&&ctx.player()!=null&&ctx.npc().role().type==RoleTypes.FOLLOWER){ctx.closeDialog();RoleService.sendFollower(ctx.player(),ctx.npc());}}));
        Actions.register(ActionType.of("companion_order",List.of(Param.text("Order","follow"),Param.bool("Squad",false)),(cfg,ctx)->{if(ctx.npc()!=null&&ctx.player()!=null)command(ctx.player(),ctx.npc(),cfg.getString("Order"),cfg.getBoolean("Squad"),new CompoundTag());}));
    }
    public static List<NpcEntity> owned(ServerPlayer player) { return SquadFormation.owned(player); }
    public static NpcEntity resolve(ServerPlayer player,int id){return owned(player).stream().filter(n->n.getId()==id).findFirst().orElse(null);}
    public static void fillMenu(ServerPlayer player,NpcEntity npc,CompoundTag tag){
        var list=new ListTag();for(var member:FleetOrders.roster(player)){var row=new CompoundTag();row.putInt("Id",member.getId());row.putString("Name",member.getName().getString());
            if (member.hire().captainShip != null && ShipOrders.aboard(member))
                row.putString("Vessel",member.getVehicle().getDisplayName().getString());list.add(row);}tag.put("Followers",list);
        var aim=AIMS.get(player);if(aim!=null){tag.putInt("Target",aim.target);NbtUtil.putPos(tag,"Point",aim.point);}
        else if(player.getLastHurtMob()!=null)tag.putInt("Target",player.getLastHurtMob().getId());
        if(npc.hire()!=null&&npc.hire().leader!=null)tag.putUUID("Leader",npc.hire().leader);
    }
    public static void join(ServerPlayer player, NpcEntity npc) { SquadFormation.join(player, npc); }
    public static NpcEntity leader(NpcEntity npc) { return SquadFormation.leader(npc); }
    public static Vec3 destination(NpcEntity npc, LivingEntity target) { return SquadFormation.destination(npc, target); }
    public static boolean command(ServerPlayer player,NpcEntity selected,String action,boolean squad,CompoundTag payload){
        if(selected.hire()==null||!selected.hire().owner.equals(player.getUUID())||selected.level()!=player.level()||player.distanceToSqr(selected)>64*64)return false;
        var members=squad?owned(player).stream().filter(n->Objects.equals(n.hire().leader,selected.hire().leader)||n==selected).toList():List.of(selected);
        if(action.equals("leader")){int slot=0;for(var member:owned(player)){member.hire().leader=selected.getUUID();member.hire().formationSlot=member==selected?0:++slot;}return true;}
        LivingEntity target=player.level().getEntity(payload.getInt("Target")) instanceof LivingEntity living?living:null;
        if(action.equals("attack")&&(target==null||!target.isAlive()||target==selected||player.distanceToSqr(target)>32*32||!player.hasLineOfSight(target)||NpcTargeting.isAlly(selected,target))){player.displayClientMessage(Lang.gui("companion.invalid_target"),true);return false;}
        for(var npc:members){
            var state=npc.hire();var point=NbtUtil.getPos(payload,"Point");
            switch(action){
                case "follow" -> state.order=HireState.Order.FOLLOW;
                case "stay" -> {state.order=HireState.Order.STAY;state.post=npc.blockPosition();state.postYaw=npc.getYRot();}
                case "guard" -> {state.order=HireState.Order.GUARD;state.post=validPoint(player,point)?point:npc.blockPosition();state.postYaw=npc.getYRot();}
                case "home" -> {state.order=HireState.Order.RETURN_HOME;state.post=npc.behavior().home==null?state.home:npc.behavior().home;}
                case "attack" -> {if(NpcTargeting.isAlly(npc,target))continue;state.order=HireState.Order.ATTACK;}
                default -> {return false;}
            }
            npc.getNavigation().stop();npc.setTarget(action.equals("attack")?target:null);
        }
        return true;
    }
    private static boolean validPoint(ServerPlayer player,BlockPos point){return point!=null&&player.serverLevel().isLoaded(point)&&point.distToCenterSqr(player.position())<=32*32;}
    public static void tick(NpcEntity npc){
        var state=npc.hire();if(state==null)return;
        // A boarding order acquires its target only on landing. A cancelled jump should
        // fall back to FOLLOW just like an ordinary attack without a live target.
        if(state.order==HireState.Order.ATTACK && (npc.getTarget()==null || !npc.getTarget().isAlive())
                && ShipOrders.deckPose(npc,.5F)<=0)state.order=HireState.Order.FOLLOW;
        if(state.order==HireState.Order.RETURN_HOME&&NpcMovement.isAt(npc,state.post,1))state.order=HireState.Order.STAY;
        var leader=leader(npc);if(state.order==HireState.Order.FOLLOW&&leader!=null&&leader.getTarget()!=null&&npc.combat().enabled&&!NpcTargeting.isAlly(npc,leader.getTarget()))npc.setTarget(leader.getTarget());
    }
}
