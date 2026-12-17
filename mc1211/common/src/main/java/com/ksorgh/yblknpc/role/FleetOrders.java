package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-owned roster. Names and client entity ids never grant command authority. */
public final class FleetOrders extends SavedData {
    static final int LIMIT = 6;
    private static final Set<String> SHAPES = Set.of("wedge","pairs","column","line");
    private record Member(UUID npc, UUID ship, int gap) {}

    static final class Fleet {
        final UUID flag;
        final List<Member> crew = new ArrayList<>();
        String shape = "wedge";
        int spacing = 14;
        int flagGap;
        boolean paused;

        Fleet(UUID flag, int flagGap) { this.flag=flag; this.flagGap=flagGap; }

        int index(NpcEntity npc) {
            for (int i=0;i<crew.size();i++) {
                Member member=crew.get(i);
                if (member.npc.equals(npc.getUUID()) && npc.hire()!=null
                        && member.ship.equals(npc.hire().captainShip)) return i;
            }
            return -1;
        }
        int gap() {
            int value=Math.max(flagGap,spacing);
            for (var member:crew) value=Math.max(value,member.gap);
            return value;
        }
    }

    private final Map<UUID,Fleet> fleets = new HashMap<>();

    private static FleetOrders get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(FleetOrders::new, (tag, registries) -> FleetOrders.load(tag),null),"yblk_npc_fleets");
    }

    static Fleet current(NpcEntity npc) {
        if (npc.hire()==null || !(npc.level() instanceof ServerLevel sea)) return null;
        Fleet f=get(sea).fleets.get(npc.hire().owner);
        return f!=null && f.index(npc)>=0 ? f : null;
    }

    static void remove(NpcEntity npc) {
        if (npc.hire()==null || !(npc.level() instanceof ServerLevel sea)) return;
        var data=get(sea);
        UUID owner=npc.hire().owner;
        Fleet f=data.fleets.get(owner);
        if (f!=null && f.crew.removeIf(m->m.npc.equals(npc.getUUID()))) {
            if (f.crew.isEmpty()) data.fleets.remove(owner);
            data.setDirty();
        }
    }

    static boolean remote(ServerPlayer player, NpcEntity npc) {
        if (npc.hire()==null || !player.getUUID().equals(npc.hire().owner) || player.level()!=npc.level()
                || player.distanceToSqr(npc)>256*256 || player.getVehicle()==null
                || player.getVehicle().getControllingPassenger()!=player) return false;
        Fleet f=current(npc);
        return f!=null && f.flag.equals(player.getVehicle().getUUID());
    }

    static List<NpcEntity> roster(ServerPlayer player) {
        var list=new ArrayList<>(NpcSquads.owned(player));
        if (player.getVehicle()==null) return list;
        Fleet fleet=get(player.serverLevel()).fleets.get(player.getUUID());
        if (fleet!=null) for (Member m:fleet.crew) {
            if (player.serverLevel().getEntity(m.npc) instanceof NpcEntity npc && npc.isAlive()
                    && remote(player,npc) && !list.contains(npc)) list.add(npc);
        }
        return list;
    }

    static void menu(ServerPlayer player, NpcEntity npc, CompoundTag data) {
        Fleet fleet=get(player.serverLevel()).fleets.get(player.getUUID());
        boolean here=fleet!=null && data.hasUUID("Flagship") && fleet.flag.equals(data.getUUID("Flagship"));
        if (fleet!=null && fleet.index(npc)>=0) data.putInt("Slot",fleet.index(npc)+1);
        data.putInt("FleetSize",here ? fleet.crew.size() : 0);
        data.putString("Formation",here ? fleet.shape : "wedge");
        data.putInt("Spacing",here ? fleet.spacing : 14);
        data.putInt("EffectiveGap",here ? fleet.gap() : Math.max(14,Math.max(data.getInt("HullGap"),data.getInt("FlagGap"))));
        data.putBoolean("Paused",here && fleet.paused);
        data.putBoolean("OtherFleet",fleet!=null && !here);
    }

    static String command(ServerPlayer player, NpcEntity npc, String action, CompoundTag request, CompoundTag verified) {
        var data=get(player.serverLevel());
        UUID owner=player.getUUID();
        Fleet fleet=data.fleets.get(owner);
        if (action.equals("fleet_leave")) {
            if (fleet==null || fleet.index(npc)<0) return "invalid";
            remove(npc);
            npc.hire().captainState="idle";
            return "ok";
        }
        if (!verified.hasUUID("Flagship") || !request.hasUUID("Flagship")
                || !request.getUUID("Flagship").equals(verified.getUUID("Flagship"))) return "invalid";
        UUID flag=verified.getUUID("Flagship");
        boolean here=fleet!=null && fleet.flag.equals(flag);
        if (!here && fleet!=null && !action.equals("fleet_move")) return "other";
        if (!here && !Set.of("fleet_join","fleet_all","fleet_move").contains(action)) return "invalid";
        if (!here) fleet=new Fleet(flag,verified.getInt("FlagGap"));
        switch (action) {
            case "fleet_join", "fleet_all", "fleet_move" -> {
                if (action.equals("fleet_move") && here) return "invalid";
                if (action.equals("fleet_join") && fleet.crew.size()>=LIMIT) return "limit";
                var candidates = new ArrayList<>(action.equals("fleet_join") ? List.of(npc) : NpcSquads.owned(player));
                var axis = net.minecraft.world.phys.Vec3.directionFromRotation(0,player.getVehicle().getYRot());
                while (!candidates.isEmpty() && fleet.crew.size()<LIMIT) {
                    // Keep the nearest available ship on its own side when assembling a group.
                    int side = fleet.crew.size()%2==0 ? -1 : 1;
                    var candidate=candidates.stream().filter(c->{
                        var delta=c.position().subtract(player.position());
                        return (delta.x*axis.z-delta.z*axis.x)*side > 0;
                    }).findFirst().orElse(candidates.get(0));
                    candidates.remove(candidate);
                    if (candidate.hire().captainShip==null || candidate.isFrozen() || candidate.isNoAi()
                            || candidate.hire().expired() || candidate.role().type!=RoleTypes.FOLLOWER
                            || candidate.distanceToSqr(player)>64*64 || fleet.index(candidate)>=0) continue;
                    var info=ShipOrders.inspect(player,candidate);
                    if (!info.hasUUID("Flagship") || !flag.equals(info.getUUID("Flagship"))) continue;
                    fleet.crew.add(new Member(candidate.getUUID(),candidate.hire().captainShip,info.getInt("HullGap")));
                    candidate.hire().captainGoal=null;
                    candidate.hire().landOnArrival=false;
                    candidate.hire().followOwner=false;
                    candidate.hire().escortGoal=null;
                    candidate.hire().captainState=fleet.paused ? "waiting" : "following";
                }
                if (fleet.crew.isEmpty() || (action.equals("fleet_join") && fleet.index(npc)<0)) return "invalid";
                data.fleets.put(owner,fleet);
            }
            case "fleet_shape" -> {
                String shape=request.getString("Formation");
                int spacing=request.getInt("Spacing");
                if (!SHAPES.contains(shape) || spacing<12 || spacing>28) return "invalid";
                fleet.shape=shape;
                fleet.spacing=spacing;
            }
            case "fleet_pause" -> fleet.paused=true;
            case "fleet_resume" -> fleet.paused=false;
            case "fleet_disband" -> data.fleets.remove(owner);
            default -> { return "invalid"; }
        }
        data.setDirty();
        return "ok";
    }

    @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        var rows=new ListTag();
        fleets.forEach((owner,f)->{
            var row=new CompoundTag();
            row.putUUID("Owner",owner);
            row.putUUID("Flagship",f.flag);
            row.putInt("FlagGap",f.flagGap);
            row.putString("Formation",f.shape);
            row.putInt("Spacing",f.spacing);
            row.putBoolean("Paused",f.paused);
            var members=new ListTag();
            for (Member m:f.crew) {
                var t=new CompoundTag();
                t.putUUID("Captain",m.npc);
                t.putUUID("Ship",m.ship);
                t.putInt("Gap",m.gap);
                members.add(t);
            }
            row.put("Members",members);
            rows.add(row);
        });
        tag.put("Fleets",rows);
        return tag;
    }

    private static FleetOrders load(CompoundTag tag) {
        var data=new FleetOrders();
        for (Tag entry:tag.getList("Fleets",Tag.TAG_COMPOUND)) {
            CompoundTag row=(CompoundTag)entry;
            if (!row.hasUUID("Owner") || !row.hasUUID("Flagship")) continue;
            var fleet=new Fleet(row.getUUID("Flagship"),Math.min(28,row.getInt("FlagGap")));
            if (SHAPES.contains(row.getString("Formation"))) fleet.shape=row.getString("Formation");
            fleet.spacing=Math.max(12,Math.min(28,row.getInt("Spacing")));
            fleet.paused=row.getBoolean("Paused");
            for (Tag m:row.getList("Members",Tag.TAG_COMPOUND)) {
                CompoundTag member=(CompoundTag)m;
                if (member.hasUUID("Ship") && member.hasUUID("Captain") && fleet.crew.size()<LIMIT)
                    fleet.crew.add(new Member(member.getUUID("Captain"),member.getUUID("Ship"),Math.min(28,member.getInt("Gap"))));
            }
            if (!fleet.crew.isEmpty()) data.fleets.put(row.getUUID("Owner"),fleet);
        }
        return data;
    }
}
