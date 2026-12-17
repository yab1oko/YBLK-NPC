package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.quest.*;
import com.ksorgh.yblknpc.util.Lang;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;

/** Resolve today's offers again on the server. Accepted contracts retain their original objectives. */
final class BoardQuests {
    static final String CATEGORY="board";
    private static final String GENERATED="board_radiant";
    private static final List<Item> SUPPLIES=List.of(Items.PAPER,Items.COD,Items.OAK_LOG,Items.WHEAT,Items.LEATHER,Items.WHITE_WOOL);

    private static Quest generated(String id,String title,int xp) {
        Quest q=new Quest(id);
        q.category=GENERATED;
        q.repeat=Quest.Repeat.REPEATABLE;
        q.cooldownMinutes=20;
        q.rewardXp=xp;
        q.title=title;
        q.rewardItems.add(new ItemStack(Items.EMERALD,xp>=20?2:1));
        return q;
    }

    private static Quest supplies(int index) {
        var item=new ItemStack(SUPPLIES.get(index));
        int count=4+index%3*2;
        var q=generated("port_supply_"+index,Lang.gui("port.job."+index).getString(),12);
        var obj=new Quest.Objective();
        obj.type=Quest.ObjectiveType.ITEM;
        obj.item=item;
        obj.count=count;
        obj.consume=true;
        q.objectives.add(obj);
        q.description=Lang.gui("port.request."+index,count).getString();
        return q;
    }

    private static Quest survey(ServerLevel level,PortOffice.Point point) {
        BlockPos pos=point.pos();
        String dim=level.dimension().location().toString();
        String id="port_visit_"+UUID.nameUUIDFromBytes((dim+"@"+pos.asLong()).getBytes(StandardCharsets.UTF_8));
        Quest q=generated(id,Lang.gui("port.visit",point.name()).getString(),20);
        var obj=new Quest.Objective();
        obj.type=Quest.ObjectiveType.LOCATION;
        obj.dimension=dim;
        obj.x=pos.getX()+.5;
        obj.y=pos.getY();
        obj.z=pos.getZ()+.5;
        obj.radius=5;
        q.objectives.add(obj);
        q.description=Lang.gui("port.inspect",pos.toShortString()).getString();
        return q;
    }

    // Keep slot numbers independent of personal quest progress and gaps left by other players.
    static List<Quest> posted(ServerLevel level,BlockPos board) {
        var manager=QuestManager.get(level.getServer());
        var settings=PortOffice.get(level).settings(board);
        long period=settings.period(level);
        if(settings.manual())return settings.draw(manager,board,period);
        long turn=period+board.asLong()+settings.revision();
        var points=PortOffice.get(level).nearby(board,false);
        var rotating=new ArrayList<Quest>();
        if(!points.isEmpty()) rotating.add(survey(level,points.get(Math.floorMod(turn,points.size()))));
        for(int i=0;i<(points.isEmpty()?3:2);i++) rotating.add(supplies(Math.floorMod(turn+i,SUPPLIES.size())));
        rotating.replaceAll(q->{
            var stored=manager.quest(q.id);
            return stored==null || GENERATED.equals(stored.category) ? (stored!=null?stored:q) : null;
        });
        var custom=manager.all().stream().filter(q->CATEGORY.equals(q.category))
            .sorted(Comparator.comparing(q->q.id)).toList();
        for(int i=0;i<Math.min(3,custom.size());i++) rotating.add(custom.get(Math.floorMod(turn+i,custom.size())));
        return rotating.subList(0,Math.min(rotating.size(),settings.limit()));
    }

    private static Map<String,Quest> offers(ServerPlayer player,BlockPos board) {
        var manager=QuestManager.get(player.server);
        var result=new LinkedHashMap<String,Quest>();
        for(Quest q:manager.all()) {
            if(!q.boardOnly() && !CATEGORY.equals(q.category) && !GENERATED.equals(q.category)) continue;
            QuestState state=QuestService.state(player,q.id);
            if(state==QuestState.READY || state==QuestState.ACTIVE) result.put(q.id,q);
        }
        var level=player.serverLevel();
        var office=PortOffice.get(level);
        for(Quest q:posted(level,board))
            if(q!=null && !office.claimed(level,board,office.key(board,player,q.id))) result.putIfAbsent(q.id,q);
        if(office.settings(board).equals(BoardSettings.DEFAULT))for(Quest q:manager.all()) if(CATEGORY.equals(q.category) && !office.claimed(level,board,office.key(board,player,q.id))
                && QuestService.canStart(player,q,null)) result.putIfAbsent(q.id,q);
        return result;
    }

    static String take(ServerPlayer player,BlockPos board,int slot) {
        var entries=posted(player.serverLevel(),board);
        if(slot<0 || slot>=entries.size() || entries.get(slot)==null) return "invalid";
        if(player.getInventory().getFreeSlot()<0) return "bag_full";
        Quest q=entries.get(slot);
        String result=act(player,board,"accept",q.id);
        if(result.equals("accepted")) {
            int layout=player.level().getBlockState(board).getValue(NoticeBoardBlock.LAYOUT);
            ItemStack note=QuestNoteItem.create(q,BoardPaper.LAYOUTS[layout][5-slot]);
            if(player.getMainHandItem().isEmpty()) player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,note);
            else if(!player.getInventory().add(note)) player.drop(note,false);
        }
        return result;
    }

    static ListTag list(ServerPlayer player,BlockPos board) {
        var rows=new ListTag();
        for(Quest q:offers(player,board).values()) {
            if(rows.size()>=64)break;
            var row=new CompoundTag();
            row.putString("Id",q.id);
            row.putString("Name",q.displayTitle());
            row.putString("Details",q.description.substring(0,Math.min(300,q.description.length())));
            row.putString("State",QuestService.state(player,q.id).id());
            row.putBoolean("BoardOnly",q.boardOnly());
            row.putString("Return",q.returnLabel().getString());
            row.putBoolean("CanStart",QuestService.canStart(player,q,null));
            row.putBoolean("Radiant",GENERATED.equals(q.category));
            row.putInt("Xp",q.rewardXp);
            if(!q.rewardItems.isEmpty())row.put("Reward",com.ksorgh.yblknpc.platform.StackData.save(q.rewardItems.get(0)));
            rows.add(row);
        }
        return rows;
    }

    static String act(ServerPlayer player,BlockPos board,String action,String id) {
        Quest q=offers(player,board).get(id);
        if(q==null)return "invalid";
        if(action.equals("turn_in")) {
            if (!q.boardOnly()) return "wrong_place";
            if (!QuestService.turnInAtBoard(player,id,board)) return "unfinished";
            return q.choiceCount > 0 ? "choosing" : "reward";
        }
        var level=player.serverLevel();
        var office=PortOffice.get(level);
        String key=office.key(board,player,id);
        if(!action.equals("accept") || office.claimed(level,board,key)
                || !QuestService.canStart(player,q,null))return "invalid";
        var manager=QuestManager.get(player.server);
        if(manager.quest(id)==null) {
            manager.put(q);
            if(manager.quest(id)!=q)return "full";
        }
        if(!QuestService.start(player,q,null)) return "invalid";
        office.claim(level,board,key);
        return "accepted";
    }
}
