package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.util.NpcPermissions;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;

/** Editable per anchor. A rotation is deterministic across menu opens and restarts. */
record BoardSettings(boolean manual,boolean personal,int limit,int seconds,long origin,long revision,Map<String,Integer> pool) {
    static final BoardSettings DEFAULT=new BoardSettings(false,false,6,0,0,0,Map.of());

    long period(ServerLevel level) {
        return seconds==0 ? Math.floorDiv(level.getDayTime(),24000L)
                : Math.floorDiv(level.getGameTime()-origin,20L*seconds);
    }

    List<Quest> draw(QuestManager manager,BlockPos board,long period) {
        Random random=new Random(board.asLong() ^ (period*0x9E3779B97F4A7C15L) ^ revision);
        List<Quest> options=new ArrayList<>();
        for(var e:pool.entrySet()) {
            Quest quest=manager.quest(e.getKey());
            if(random.nextInt(100)<e.getValue() && quest!=null) options.add(quest);
        }
        Collections.shuffle(options,random);
        return options.subList(0,Math.min(options.size(),limit));
    }

    CompoundTag save() {
        var tag=new CompoundTag();
        tag.putBoolean("Manual",manual);
        tag.putBoolean("Personal",personal);
        tag.putInt("Limit",limit);
        tag.putInt("Seconds",seconds);
        tag.putLong("Origin",origin);
        tag.putLong("Revision",revision);
        var list=new ListTag();
        pool.forEach((id,chance)->{
            var entry=new CompoundTag();
            entry.putString("Id",id);
            entry.putInt("Chance",chance);
            list.add(entry);
        });
        tag.put("Pool",list);
        return tag;
    }

    static BoardSettings load(CompoundTag tag) {
        var pool=new LinkedHashMap<String,Integer>();
        for(Tag item:tag.getList("Pool",Tag.TAG_COMPOUND)) {
            CompoundTag entry=(CompoundTag)item;
            String id=entry.getString("Id");
            if(Quest.isValidId(id))pool.put(id,Mth.clamp(entry.getInt("Chance"),1,100));
            if(pool.size()>=QuestManager.MAX_QUESTS) break;
        }
        return new BoardSettings(tag.getBoolean("Manual"),tag.getBoolean("Personal"),
            Mth.clamp(tag.getInt("Limit"),1,6),Mth.clamp(tag.getInt("Seconds"),0,604800),
            tag.getLong("Origin"),tag.getLong("Revision"),Collections.unmodifiableMap(pool));
    }

    static boolean editable(ServerPlayer player,BlockPos at) {
        return player.isCreative() && NpcPermissions.canEdit(player) && PortOffice.valid(player,at);
    }

    static void open(ServerPlayer player,BlockPos at) {
        if(!editable(player,at))return;
        var tag=PortOffice.get(player.serverLevel()).settings(at).save();
        tag.putLong("Board",at.asLong());
        var catalog=new ListTag();
        for(Quest q:QuestManager.get(player.server).all()) {
            if(q.category.equals("board_radiant"))continue;
            var row=new CompoundTag();
            row.putString("Id",q.id);
            row.putString("Name",q.displayTitle());
            catalog.add(row);
        }
        tag.put("Catalog",catalog);
        NbtTransfer.sendToPlayer(player,PortOffice.CHANNEL,tag);
    }

    static boolean apply(ServerPlayer player,BlockPos at,CompoundTag request) {
        if(!editable(player,at))return false;
        var level=player.serverLevel();
        var office=PortOffice.get(level);
        var old=office.settings(at);
        if(request.getLong("Revision")!=old.revision)return false;
        var input=load(request);
        var manager=QuestManager.get(player.server);
        for(String id:input.pool.keySet()) {
            var q=manager.quest(id);
            if(q==null || q.category.equals("board_radiant"))return false;
        }
        if(!request.getBoolean("Refill") && old.manual==input.manual && old.limit==input.limit
                && old.seconds==input.seconds && old.personal==input.personal && old.pool.equals(input.pool))return true;
        office.configure(at,new BoardSettings(input.manual,input.personal,input.limit,input.seconds,
                level.getGameTime(),old.revision+1,input.pool));
        NoticeBoardBlock.refresh(level,at);
        return true;
    }
}
