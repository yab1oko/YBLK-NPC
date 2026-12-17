package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.Lang;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import java.util.List;
import com.ksorgh.yblknpc.action.*;
import com.ksorgh.yblknpc.script.ScriptEventType;
import com.ksorgh.yblknpc.script.ScriptEvents;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.util.Mth;

/** Server bridge to YBLK Ships. Only vanilla types cross the optional mod boundary.
 * Bind the public API once, including in intermediary/SRG builds. */
public final class ShipOrders {
    private record Bridge(Class<?> vessel, MethodHandle order, MethodHandle navigate, MethodHandle follow, MethodHandle pose) {}
    private static final Bridge API = link();

    private ShipOrders() {}

    static void registerScripts() {
        Conditions.register(ConditionType.of("ship_captain",List.of(),(cfg,ctx)->ctx.npc()!=null
            && ctx.npc().hire()!=null && ctx.npc().hire().captainShip!=null && aboard(ctx.npc())
            && ctx.npc().getVehicle().getControllingPassenger()==ctx.npc()));
        Actions.register(ActionType.of("ship_sail",List.of(Param.integer("X",0),Param.integer("Z",0),
            Param.bool("Land",false)),(cfg,ctx)->scriptOrder(ctx,cfg,"sail")));
        Actions.register(ActionType.of("ship_stop",List.of(),(cfg,ctx)->scriptOrder(ctx,cfg,"stop")));
        Actions.register(ActionType.of("ship_land",List.of(),(cfg,ctx)->scriptOrder(ctx,cfg,"land")));
    }

    private static void scriptOrder(ActionContext ctx,CompoundTag cfg,String op) {
        NpcEntity n=ctx.npc();
        if(n==null || n.hire()==null || n.hire().captainShip==null || !aboard(n)
                || !(n.hireOwner() instanceof ServerPlayer owner) || ctx.player()!=null && ctx.player()!=owner)return;
        var request=inspect(owner,n);
        if(!request.hasUUID("Ship"))return;
        if(op.equals("sail")) {
            request.putInt("X",cfg.getInt("X"));
            request.putInt("Z",cfg.getInt("Z"));
            request.putBoolean("Land",cfg.getBoolean("Land"));
        }
        command(owner,n,op,request);
    }

    private static Bridge link() {
        try {
            Class<?> type = Class.forName("com.yab1oko.yblkships.drakkar.CaptainApi");
            var lookup = MethodHandles.publicLookup();
            MethodHandle follow;
            try {
                follow = lookup.findStatic(type,"follow",MethodType.methodType(String.class,
                    Mob.class,UUID.class,UUID.class,int.class,int.class,String.class,int.class));
            } catch (NoSuchMethodException previousRelease) {
                follow = null;
            }
            MethodHandle pose;
            try {
                pose=lookup.findStatic(type,"deckPose",MethodType.methodType(float.class,Mob.class,float.class));
            } catch (NoSuchMethodException previousRelease) {
                pose=null;
            }
            return new Bridge(Class.forName(type.getName()+"$Vessel"),
                lookup.findStatic(type,"order",MethodType.methodType(String.class,
                    ServerPlayer.class, Mob.class, String.class, CompoundTag.class)),
                lookup.findStatic(type,"navigate",MethodType.methodType(String.class, Mob.class, BlockPos.class)),follow,pose);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LogUtils.getLogger().warn("YBLK Ships captain API unavailable",incompatible);
            return null;
        }
    }

    public static boolean aboard(NpcEntity npc) {
        return API != null && API.vessel.isInstance(npc.getVehicle());
    }

    public static float deckPose(NpcEntity npc,float partial) {
        if(!aboard(npc) || API.pose==null)return -1;
        try {
            return (float)API.pose.invokeExact((Mob)npc,partial);
        } catch(Throwable failure) {
            if(failure instanceof Error error)throw error;
            return -1;
        }
    }

    /** Optional Ships callbacks. Use the same diplomacy, hire and combat rules as the targeting goals. */
    public static boolean navalEnemy(Mob actor, Mob target) {
        return actor instanceof NpcEntity npc && target instanceof NpcEntity && npc.isAlive()
                && !npc.isNoAi() && !npc.isFrozen() && npc.combat().enabled
                && com.ksorgh.yblknpc.ai.combat.NpcTargeting.isEnemy(npc,target);
    }

    public static net.minecraft.world.entity.LivingEntity navalFocus(Mob mob) {
        return mob instanceof NpcEntity n ? n.visualCombatTarget() : null;
    }

    public static boolean restoreSeat(NpcEntity npc,net.minecraft.world.entity.Entity ship,boolean helm) {
        if(API==null || !API.vessel.isInstance(ship))return false;
        try {
            var restore=MethodHandles.publicLookup().findStatic(Class.forName("com.yab1oko.yblkships.drakkar.CaptainApi"),
                "restoreSeat",MethodType.methodType(boolean.class,Mob.class,net.minecraft.world.entity.Entity.class,boolean.class));
            return (boolean)restore.invokeExact((Mob)npc,ship,helm);
        } catch(NoSuchMethodException absent) {
            return false;
        } catch(Throwable failure) {
            if(failure instanceof Error error)throw error;
            LogUtils.getLogger().warn("Could not return crew member to deck",failure);
            return false;
        }
    }

    /** After both vanilla look AI and vehicle positioning. Use the same ship-relative
     * reference on both logical sides, including across the -180/180 seam. */
    public static void seatedPose(NpcEntity npc) {
        if(!aboard(npc))return;
        var ship=npc.getVehicle();
        boolean helm=ship.getControllingPassenger()==npc;
        var offset=npc.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
        float side=helm || Math.abs(offset.x)<.35 ? 0 : -Math.signum((float)offset.x);
        float facing=ship.getYRot()+side*(Math.abs(offset.x)>1.65?84:32);
        var target=npc.visualCombatTarget();
        boolean watching=target!=null && target.isAlive() && target.getVehicle()!=ship && npc.distanceToSqr(target)<96*96;
        float pitch=0;
        if(watching) {
            var delta=target.getEyePosition().subtract(npc.getEyePosition());
            if(delta.horizontalDistanceSqr()>.16) facing=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            else facing=npc.yBodyRotO;
            pitch=Mth.clamp((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())),-45,45);
        }
        float body=Mth.approachDegrees(npc.yBodyRotO,facing,watching?11:7);
        float glance=watching?Mth.clamp(Mth.wrapDegrees(facing-body),-38,38):helm?0:6*Mth.sin((npc.tickCount+npc.getId()*31)*.045F);
        npc.setYRot(body);
        npc.setYBodyRot(body);
        npc.setYHeadRot(Mth.approachDegrees(npc.yHeadRotO,body+glance,11));
        npc.setXRot(Mth.approachDegrees(npc.xRotO,pitch,6));
        npc.walkAnimation.setSpeed(0);
    }

    private static String order(ServerPlayer owner, NpcEntity npc, String action, CompoundTag data) {
        try {
            return (String)API.order.invokeExact(owner,(Mob)npc,action,data);
        } catch (Throwable failure) {
            if (failure instanceof Error error) throw error;
            LogUtils.getLogger().error("Failed to process ship order {}",action,failure);
            return "invalid";
        }
    }

    private static boolean allowed(ServerPlayer player, NpcEntity npc) {
        HireState hire = npc.hire();
        return API != null && hire != null && !hire.expired() && hire.owner.equals(player.getUUID())
            && npc.role().type == RoleTypes.FOLLOWER && npc.isAlive() && npc.level() == player.level()
            && (npc.distanceToSqr(player) <= 64*64 || FleetOrders.remote(player,npc)) && player.isAlive() && !player.isSpectator();
    }

    private static CompoundTag assignment(HireState hire) {
        CompoundTag tag = new CompoundTag();
        if (hire.captainShip != null) {
            tag.putBoolean("Assigned",true);
            tag.putUUID("Ship",hire.captainShip);
        }
        return tag;
    }

    static CompoundTag inspect(ServerPlayer player, NpcEntity npc) {
        if (!allowed(player,npc)) return new CompoundTag();
        var data=assignment(npc.hire());
        return order(player,npc,"inspect",data).equals("ok") ? data : new CompoundTag();
    }

    public static void menu(ServerPlayer player, NpcEntity npc, CompoundTag packet) {
        CompoundTag data=inspect(player,npc);
        if (data.isEmpty()) return;
        HireState hire=npc.hire();
        if (API.follow!=null) {
            data.putBoolean("Fleets",true);
            FleetOrders.menu(player,npc,data);
        }
        if (hire.captainGoal != null) data.putLong("Goal",hire.captainGoal.asLong());
        data.putString("Status",hire.captainShip != null ? hire.captainState :
            data.getBoolean("Aboard") ? "passenger" : "ready");
        packet.put("ShipOrders",data);
    }

    public static String command(ServerPlayer player, NpcEntity npc, String action, CompoundTag request) {
        if (!allowed(player,npc) || !request.hasUUID("Ship")) return "invalid";
        HireState hire = npc.hire();
        if (action.startsWith("fleet_")) {
            if (API.follow==null || hire.captainShip==null || !hire.captainShip.equals(request.getUUID("Ship"))) return "invalid";
            var verified=inspect(player,npc);
            if (!verified.getBoolean("Assigned")) return "invalid";
            String result=FleetOrders.command(player,npc,action,request,verified);
            if(result.equals("ok")) event(npc,ScriptEventType.FLEET_CHANGE,action,npc.blockPosition());
            return result;
        }
        if (npc.distanceToSqr(player)>64*64) return "near";
        CompoundTag data = assignment(hire);
        if (hire.captainShip != null && !hire.captainShip.equals(request.getUUID("Ship"))) return "invalid";
        data.putUUID("Ship",request.getUUID("Ship"));
        if (action.equals("boarding") || action.equals("crew_shot")) {
            if(hire.captainShip!=null || npc.isFrozen() || npc.isNoAi() || !aboard(npc))return "invalid";
            String result=order(player,npc,action,data);
            if(result.equals("ok")) {
                if(action.equals("boarding"))hire.order=HireState.Order.ATTACK;
                event(npc,ScriptEventType.SHIP_ORDER,action,npc.blockPosition());
            }
            return result;
        }
        if (action.equals("escort")) {
            if(hire.captainShip==null || npc.isNoAi() || npc.isFrozen() || player.getVehicle()==npc.getVehicle()
                    || !inspect(player,npc).getBoolean("Assigned"))return "invalid";
            FleetOrders.remove(npc);
            hire.captainGoal=null;
            hire.landOnArrival=false;
            hire.followOwner=true;
            hire.escortGoal=null;
            hire.nextEscortCheck=0;
            hire.captainState="escorting";
            event(npc,ScriptEventType.SHIP_ORDER,"escort",player.blockPosition());
            return "ok";
        }
        if (action.equals("land")) {
            if (hire.captainShip==null || !aboard(npc) || !inspect(player,npc).getBoolean("Assigned")
                    || hire.captainGoal!=null || hire.followOwner || FleetOrders.current(npc)!=null)return "invalid";
            hire.shoreRange=shoreRange(player,npc);
            return ShoreLeave.land(npc)?"ok":"unsafe";
        }
        switch (action) {
            case "delegate" -> {
                if (API.follow==null || hire.captainShip!=null || npc.isFrozen() || npc.isNoAi()) return "invalid";
            }
            case "sail", "chart" -> {
                if (npc.isFrozen() || npc.isNoAi()) return "frozen";
                if (action.equals("sail")) {
                    int x = request.getInt("X"), z = request.getInt("Z");
                    if (!request.contains("X",3) || !request.contains("Z",3)
                            || Math.abs((long)x)>=30000000 || Math.abs((long)z)>=30000000) return "target";
                    data.putLong("Goal",new BlockPos(x,0,z).asLong());
                }
            }
            case "board", "leave" -> { if (hire.captainShip != null) return "invalid"; }
            case "stop", "take" -> { if (hire.captainShip == null) return "invalid"; }
            default -> { return "invalid"; }
        }
        String result = order(player,npc,action,data);
        if (!"ok".equals(result)) return result;
        FleetOrders.remove(npc);
        hire.followOwner=false;
        hire.escortGoal=null;
        hire.landOnArrival=action.equals("sail") && request.getBoolean("Land");
        npc.getNavigation().stop();
        npc.setTarget(null);
        switch (action) {
            case "delegate" -> {
                hire.captainShip=data.getUUID("Ship");
                hire.captainGoal=null;
                hire.captainState="idle";
            }
            case "chart", "sail" -> {
                hire.captainShip = data.getUUID("Ship");
                hire.captainGoal = BlockPos.of(data.getLong("Goal"));
                hire.captainState = "sailing";
                if(hire.landOnArrival) hire.shoreRange=shoreRange(player,npc);
            }
            case "stop" -> { hire.captainGoal = null; hire.captainState = "idle"; }
            case "take" -> clear(hire);
        }
        event(npc,ScriptEventType.SHIP_ORDER,action,hire.captainGoal==null?npc.blockPosition():hire.captainGoal);
        return "ok";
    }

    private static int shoreRange(ServerPlayer player,NpcEntity captain) {
        return Math.max(9,Math.min(17,inspect(player,captain).getInt("HullGap")/2+5));
    }

    static void event(NpcEntity npc,ScriptEventType type,String action,BlockPos pos) {
        var player=npc.hireOwner() instanceof ServerPlayer owner?owner:null;
        ScriptEvents.fire(type,ActionContext.of(npc,player).with("order",action)
            .with("x",pos.getX()).with("y",pos.getY()).with("z",pos.getZ()));
    }

    public static void dismissed(NpcEntity npc) {
        FleetOrders.remove(npc);
        if (aboard(npc)) npc.stopRiding();
    }

    static void clear(HireState hire) {
        hire.followOwner=false;
        hire.escortGoal=null;
        hire.landOnArrival=false;
        hire.captainShip = null;
        hire.captainGoal = null;
        hire.captainState = "idle";
    }

    private static final MethodHandle DUTY = dutyHandle();
    private static MethodHandle dutyHandle() {
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.yab1oko.yblkships.drakkar.CaptainApi"),
                "onDuty",MethodType.methodType(boolean.class,Mob.class,UUID.class));
        } catch(ReflectiveOperationException | LinkageError absent) { return null; }
    }

    private static boolean onDuty(NpcEntity npc,UUID hull) {
        if(DUTY==null)return false;
        try {
            return (boolean)DUTY.invokeExact((Mob)npc,hull);
        } catch(Throwable failure) {
            if(failure instanceof Error error)throw error;
            return false;
        }
    }

    public static void tick(NpcEntity npc) {
        HireState hire = npc.hire();
        if (hire == null || hire.captainShip == null) return;
        if (API!=null && !npc.isPassenger() && npc.isAlive() && !hire.expired() && onDuty(npc,hire.captainShip))return;
        if (!aboard(npc) || !npc.getVehicle().getUUID().equals(hire.captainShip)
                || npc.role().type != RoleTypes.FOLLOWER || hire.expired() || !npc.isAlive()) {
            FleetOrders.remove(npc);
            clear(hire);
            return;
        }
        if (npc.isFrozen() || npc.isNoAi()) {
            hire.captainGoal = null;
            hire.captainState = "idle";
        }
        String state;
        var fleet=API.follow==null ? null : FleetOrders.current(npc);
        try {
            if (fleet==null && hire.followOwner) {
                var goal=PlayerEscort.target(npc,hire);
                state=(String)API.navigate.invokeExact((Mob)npc,goal);
                if(state.equals("lost"))clear(hire);
                else if(state.equals("blocked") || (state.equals("idle") && goal!=null)) {
                    hire.followOwner=false;
                    hire.captainState=state;
                    if(state.equals("blocked"))event(npc,ScriptEventType.SHIP_BLOCKED,"escort",npc.blockPosition());
                } else hire.captainState=goal==null || state.equals("arrived")?"waiting":"escorting";
                return;
            }
            if (fleet!=null && !fleet.paused && !npc.isFrozen() && !npc.isNoAi()) {
                state=(String)API.follow.invokeExact((Mob)npc,hire.owner,fleet.flag,
                    fleet.index(npc)+1,fleet.crew.size(),fleet.shape,fleet.gap());
                if (state.equals("blocked") || state.equals("idle")) {
                    FleetOrders.remove(npc);
                    hire.captainState=state;
                    if(state.equals("blocked"))event(npc,ScriptEventType.SHIP_BLOCKED,"follow",npc.blockPosition());
                    if (npc.hireOwner() instanceof ServerPlayer owner)
                        owner.sendSystemMessage(Lang.msg("captain."+state,npc.getName()));
                    return;
                }
                if (!state.equals("lost")) { hire.captainState=state; return; }
            } else {
                state = (String)API.navigate.invokeExact((Mob)npc,hire.captainGoal);
                if (fleet!=null) hire.captainState="waiting";
                else if (hire.captainGoal==null && !hire.captainState.equals("arrived") && !hire.captainState.equals("blocked"))
                    hire.captainState="idle";
            }
        } catch (Throwable failure) {
            if (failure instanceof Error error) throw error;
            LogUtils.getLogger().error("Lost ship control for {}",npc.getUUID(),failure);
            FleetOrders.remove(npc);
            clear(hire);
            return;
        }
        if ("lost".equals(state)) { FleetOrders.remove(npc); clear(hire); return; }
        if (hire.captainGoal == null || "sailing".equals(state)) return;
        boolean land=hire.landOnArrival;
        hire.landOnArrival=false;
        hire.captainGoal = null;
        hire.captainState = state;
        if ("arrived".equals(state)) {
            event(npc,ScriptEventType.SHIP_ARRIVE,"arrived",npc.blockPosition());
            if(land && npc.hire()==hire && hire.captainGoal==null && FleetOrders.current(npc)==null) {
                if(ShoreLeave.land(npc))state="landed";
                else state="unsafe";
            }
        } else if ("blocked".equals(state))event(npc,ScriptEventType.SHIP_BLOCKED,"sail",npc.blockPosition());
        if (npc.hireOwner() instanceof ServerPlayer owner)
            owner.sendSystemMessage(Lang.msg("captain."+state,npc.getName()));
    }
}
