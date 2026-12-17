package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.saveddata.SavedData;

public final class PortOffice extends SavedData {
    public static final String CHANNEL="notice_board";
    public static final String FLEET_CHANNEL="harbour_orders";
    record Point(BlockPos pos,String name,Direction face,boolean pier) {}
    private final Map<BlockPos,Point> points=new LinkedHashMap<>();

    private record Taken(long day, Set<String> ids) {}
    private final Map<BlockPos,Taken> taken=new HashMap<>();

    private final Map<BlockPos,BoardSettings> boards=new HashMap<>();
    BoardSettings settings(BlockPos at){return boards.getOrDefault(at,BoardSettings.DEFAULT);}
    void configure(BlockPos at,BoardSettings setup) {
        boards.put(at.immutable(),setup);
        taken.remove(at);
        setDirty();
    }
    String key(BlockPos at,ServerPlayer player,String id) {
        return settings(at).personal() ? id+"@"+player.getUUID() : id;
    }

    boolean claimed(ServerLevel level,BlockPos board,String id) {
        Taken row=taken.get(board);
        return row!=null && row.day==settings(board).period(level) && row.ids.contains(id);
    }

    void claim(ServerLevel level,BlockPos board,String id) {
        long today=settings(board).period(level);
        Taken row=taken.get(board);
        if(row==null || row.day!=today) {
            row=new Taken(today,new HashSet<>());
            taken.put(board.immutable(),row);
        }
        row.ids.add(id);
        setDirty();
        NoticeBoardBlock.refresh(level,board);
    }

    void forget(BlockPos board) { if((taken.remove(board)!=null) | (boards.remove(board)!=null))setDirty(); }

    public static PortOffice get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(PortOffice::new, (tag, registries) -> PortOffice.load(tag),null),"yblk_npc_ports");
    }

    static PortOffice load(CompoundTag root) {
        var office=new PortOffice();
        for(Tag item:root.getList("Points",Tag.TAG_COMPOUND)) {
            CompoundTag row=(CompoundTag)item;
            BlockPos pos=BlockPos.of(row.getLong("Pos"));
            Direction face=Direction.from2DDataValue(row.getInt("Face")&3);
            office.points.put(pos,new Point(pos,row.getString("Name"),face,row.getBoolean("Pier")));
        }
        for(Tag item:root.getList("Boards",Tag.TAG_COMPOUND)) {
            CompoundTag row=(CompoundTag)item;
            Set<String> ids=new HashSet<>();
            for(Tag id:row.getList("Taken",Tag.TAG_STRING)) ids.add(id.getAsString());
            office.taken.put(BlockPos.of(row.getLong("Pos")),new Taken(row.getLong("Day"),ids));
        }
        for(Tag item:root.getList("Settings",Tag.TAG_COMPOUND)) {
            var row=(CompoundTag)item;
            office.boards.put(BlockPos.of(row.getLong("Pos")),BoardSettings.load(row));
        }
        return office;
    }

    @Override public CompoundTag save(CompoundTag root, net.minecraft.core.HolderLookup.Provider registries) { return save(root); }
    public CompoundTag save(CompoundTag root) {
        var list=new ListTag();
        for(Point p:points.values()) {
            var row=new CompoundTag();
            row.putLong("Pos",p.pos.asLong());
            row.putString("Name",p.name);
            row.putInt("Face",p.face.get2DDataValue());
            row.putBoolean("Pier",p.pier);
            list.add(row);
        }
        root.put("Points",list);
        ListTag boards=new ListTag();
        taken.forEach((pos,claims)->{
            CompoundTag row=new CompoundTag();
            row.putLong("Pos",pos.asLong());
            row.putLong("Day",claims.day);
            ListTag ids=new ListTag();
            claims.ids.forEach(id->ids.add(StringTag.valueOf(id)));
            row.put("Taken",ids);
            boards.add(row);
        });
        root.put("Boards",boards);
        var configs=new ListTag();
        this.boards.forEach((at,config)->{
            var row=config.save();
            row.putLong("Pos",at.asLong());
            configs.add(row);
        });
        root.put("Settings",configs);
        return root;
    }

    void place(BlockPos pos,String name,Direction face) {
        points.put(pos.immutable(),new Point(pos.immutable(),name.substring(0,Math.min(name.length(),40)),face,false));
        setDirty();
    }
    void toggle(BlockPos pos,Direction face) {
        Point p=points.get(pos);
        if(p==null) place(pos,pos.toShortString(),face);
        else {
            points.put(pos,new Point(p.pos,p.name,face,!p.pier));
            setDirty();
        }
    }
    void remove(BlockPos pos) { if(points.remove(pos)!=null)setDirty(); }
    String kind(BlockPos pos) {return points.containsKey(pos) && points.get(pos).pier?"pier":"survey";}
    String name(BlockPos pos) {return points.containsKey(pos)?points.get(pos).name:pos.toShortString();}
    List<Point> nearby(BlockPos origin,boolean pier) {
        return points.values().stream().filter(p->p.pier==pier && origin.distSqr(p.pos)<=2048*2048)
            .sorted(Comparator.comparingDouble(p->p.pos.distSqr(origin))).limit(64).toList();
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL,(player,tag)->{
            BlockPos board=BlockPos.of(tag.getLong("Board"));
            if(!valid(player,board))return;
            if("configure".equals(tag.getString("Op"))) {
                boolean applied=BoardSettings.apply(player,board,tag);
                player.displayClientMessage(com.ksorgh.yblknpc.util.Lang.gui(applied?"notice.saved":"notice.stale"),true);
                return;
            }
            String result=act(player,board,tag);
            if (!result.equals("choosing")) open(player,board,result);
        });
        NbtTransfer.registerServer(FLEET_CHANNEL,(player,tag)->{
            if (!player.isAlive() || player.isSpectator()) return;
            String result=dispatch(player,tag);
            var menu=fleetMenu(player);
            menu.putString("Result",result);
            NbtTransfer.sendToPlayer(player,CHANNEL,menu);
        });
    }

    public static boolean valid(ServerPlayer player,BlockPos board) {
        return player.isAlive() && !player.isSpectator() && player.distanceToSqr(board.getX()+.5,board.getY()+.5,board.getZ()+.5)<=64
            && player.level().hasChunkAt(board) && NoticeBoardBlock.isAnchor(player.level().getBlockState(board));
    }

    private static List<NpcEntity> ships(ServerPlayer player) {
        return NpcSquads.owned(player).stream().filter(n->n.hire().captainShip!=null && ShipOrders.aboard(n)
            && !n.hire().expired() && n.role().type==RoleTypes.FOLLOWER && player.distanceToSqr(n)<=64*64
            && n.getVehicle().getControllingPassenger()==n).toList();
    }

    public static CompoundTag menu(ServerPlayer player,BlockPos board) {
        var tag=new CompoundTag();
        tag.putLong("Board",board.asLong());
        tag.put("Quests",BoardQuests.list(player,board));
        var settings=get(player.serverLevel()).settings(board);
        tag.putInt("Seconds",settings.seconds());
        tag.putBoolean("Personal",settings.personal());
        return tag;
    }

    public static CompoundTag fleetMenu(ServerPlayer player) {
        var tag=new CompoundTag();
        var vessels=new ListTag();
        for(var npc:ships(player)) {
            CompoundTag row=ShipOrders.inspect(player,npc);
            if(!row.hasUUID("Ship"))continue;
            row.putUUID("Captain",npc.getUUID());
            row.putString("Name",npc.getName().getString());
            row.putString("Status",npc.hire().captainState);
            row.putInt("Range",(int)player.distanceTo(npc));
            row.putLong("At",npc.getVehicle().blockPosition().asLong());
            if(npc.hire().captainGoal!=null)row.putLong("Goal",npc.hire().captainGoal.asLong());
            row.putBoolean("Land",npc.hire().landOnArrival);
            vessels.add(row);
        }
        tag.put("Ships",vessels);
        var ports=new ListTag();
        for(Point point:get(player.serverLevel()).nearby(player.blockPosition(),true)) {
            var row=new CompoundTag();
            row.putLong("Pos",point.pos.asLong());
            row.putString("Name",point.name);
            ports.add(row);
        }
        tag.put("Ports",ports);
        return tag;
    }

    static void openNote(ServerPlayer player,BlockPos board,int slot) {
        if(!valid(player,board))return;
        var entries=BoardQuests.posted(player.serverLevel(),board);
        if(slot<0 || slot>=entries.size() || entries.get(slot)==null)return;
        String id=entries.get(slot).id;
        var tag=menu(player,board);
        var rows=tag.getList("Quests",Tag.TAG_COMPOUND);
        for(int i=0;i<rows.size();i++) {
            if(!id.equals(rows.getCompound(i).getString("Id")))continue;
            tag.putInt("Selected",i);
            NbtTransfer.sendToPlayer(player,CHANNEL,tag);
            return;
        }
        player.displayClientMessage(com.ksorgh.yblknpc.util.Lang.gui("port.invalid"),true);
    }

    static void open(ServerPlayer player,BlockPos board,String result) {
        if(!valid(player,board))return;
        var tag=menu(player,board);
        tag.putString("Result",result);
        NbtTransfer.sendToPlayer(player,CHANNEL,tag);
    }

    public static String act(ServerPlayer player,BlockPos board,CompoundTag request) {
        if(!valid(player,board))return "invalid";
        String op=request.getString("Op");
        if(op.equals("accept") || op.equals("turn_in"))return BoardQuests.act(player,board,op,request.getString("Id"));
        return op.equals("refresh") ? "" : "invalid";
    }

    public static String dispatch(ServerPlayer player,CompoundTag request) {
        if (!player.isAlive() || player.isSpectator() || request.contains("Board")) return "invalid";
        BlockPos origin=player.blockPosition();
        String op=request.getString("Op");
        if(op.equals("refresh"))return "";
        if(!op.equals("sail") && !op.equals("stop") && !op.equals("land"))return "invalid";
        boolean group=request.getBoolean("Group");
        var selected=ships(player).stream().filter(n->group || (request.hasUUID("Captain") &&
            n.getUUID().equals(request.getUUID("Captain")) && request.hasUUID("Ship") &&
            n.getVehicle().getUUID().equals(request.getUUID("Ship")))).toList();
        if(selected.isEmpty())return "invalid";
        int ok=0;
        Point port=null;
        if(op.equals("sail") && request.contains("Port",Tag.TAG_LONG)) {
            port=get(player.serverLevel()).points.get(BlockPos.of(request.getLong("Port")));
            if(port==null || !port.pier || port.pos.distSqr(origin)>2048*2048)return "invalid";
        }
        int gap=14;
        for(var n:selected)gap=Math.max(gap,ShipOrders.inspect(player,n).getInt("HullGap"));
        for(int i=0;i<selected.size();i++) {
            var npc=selected.get(i);
            var order=ShipOrders.inspect(player,npc);
            if(!order.getBoolean("Assigned"))continue;
            if(op.equals("sail")) {
                if(port==null && (!request.contains("X",3)||!request.contains("Z",3)))return "invalid";
                int offset=((i+1)/2)*(i%2==1?-1:1)*gap;
                int x=request.getInt("X"), z=request.getInt("Z");
                if(port!=null) {
                    var berth=port.pos.relative(port.face,Math.max(4,order.getInt("HullGap")/2)).relative(port.face.getClockWise(),offset);
                    x=berth.getX();z=berth.getZ();
                } else {
                    if(Math.abs((long)x)>30000000 || Math.abs((long)z)>30000000)return "invalid";
                    if(Math.abs((long)x-origin.getX())>Math.abs((long)z-origin.getZ()))z+=offset;
                    else x+=offset;
                }
                if(Math.abs((long)x)>=30000000 || Math.abs((long)z)>=30000000)continue;
                var surface=new BlockPos(x,npc.getVehicle().getBlockY(),z);
                var level=player.serverLevel();
                if(level.hasChunkAt(surface) && !level.getFluidState(surface).is(FluidTags.WATER)
                        && !level.getFluidState(surface.below()).is(FluidTags.WATER))continue;
                order.putInt("X",x);order.putInt("Z",z);
                order.putBoolean("Land",request.getBoolean("Land"));
            }
            if(ShipOrders.command(player,npc,op,order).equals("ok"))ok++;
        }
        return ok==selected.size()?"sent":ok>0?"partial":op.equals("land")?"unsafe":"failed";
    }
}
