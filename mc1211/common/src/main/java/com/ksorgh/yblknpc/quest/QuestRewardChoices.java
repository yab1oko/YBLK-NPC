package com.ksorgh.yblknpc.quest;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.nbt.*;
import net.minecraft.core.BlockPos;
import com.ksorgh.yblknpc.role.PortOffice;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** One pending offer per player. The nonce and quest fingerprint make claims single-use and edit-safe. */
public final class QuestRewardChoices {
    public static final String OFFER="quest_reward_offer",CHOOSE="quest_reward_choose",REQUEST="quest_reward_request";
    private enum Offer { STANDARD, REOPEN, OPERATOR }
    private record Pending(UUID token,String quest,int fingerprint,String dimension,UUID npc,BlockPos board,Offer source,long until) { }
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private QuestRewardChoices(){ }
    public static void init(){
        NbtTransfer.registerServer(CHOOSE,QuestRewardChoices::choose);
        NbtTransfer.registerServer(REQUEST,(player,tag)->{
            var quest=QuestManager.get(player.server).quest(tag.getString("Quest"));if(quest==null)return;QuestService.refresh(player,quest);if(QuestService.state(player,quest.id)!=QuestState.READY)return;
            var data=PlayerNpcData.get(player).quests().getCompound(quest.id);var entity=data.hasUUID("GiverId")?player.serverLevel().getEntity(data.getUUID("GiverId")):null;
            var npc=entity instanceof NpcEntity n&&n.isAlive()&&n.distanceToSqr(player)<100?n:null;
            if(QuestService.canReceive(player,quest,npc))offer(player,quest,npc,null,Offer.REOPEN);else player.displayClientMessage(Lang.gui("quest_rewards.return_to_giver"),false);
        });
    }
    public static void offer(ServerPlayer player,Quest quest,NpcEntity npc){
        if (QuestService.canReceive(player,quest,npc)) offer(player,quest,npc,null,Offer.STANDARD);
    }
    static void offerAtBoard(ServerPlayer player,Quest quest,BlockPos board) {
        offer(player,quest,null,board.immutable(),Offer.REOPEN);
    }
    static void offerFromCommand(ServerPlayer player, Quest quest) {
        // Only the permission-checked command creates this offer. The client sends a token and indices.
        offer(player, quest, null, null, Offer.OPERATOR);
    }
    static void invalidate(ServerPlayer player, String questId) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending != null && pending.quest.equals(questId)) PENDING.remove(player.getUUID());
    }
    private static void offer(ServerPlayer player,Quest quest,NpcEntity npc,BlockPos board,Offer source){
        if(quest.choiceCount<=0)return;var old=PENDING.get(player.getUUID());long now=player.level().getGameTime();int fingerprint=quest.save().hashCode();
        if(source==Offer.STANDARD&&old!=null&&old.quest.equals(quest.id)&&old.fingerprint==fingerprint&&now<old.until)return;
        var pending=new Pending(UUID.randomUUID(),quest.id,fingerprint,player.level().dimension().location().toString(),npc==null?null:npc.getUUID(),board,source,now+1200);PENDING.put(player.getUUID(),pending);
        var tag=new CompoundTag();tag.putUUID("Token",pending.token);tag.putString("Quest",quest.id);tag.putString("Title",quest.displayTitle());tag.putInt("Count",quest.choiceCount);var items=new ListTag();for(var stack:quest.choiceRewards){var row=new CompoundTag();NbtUtil.putItem(row,"Item",stack);items.add(row);}tag.put("Items",items);NbtTransfer.sendToPlayer(player,OFFER,tag);
    }
    private static void choose(ServerPlayer player,CompoundTag tag){
        var pending=PENDING.get(player.getUUID());if(pending==null||!tag.hasUUID("Token")||!pending.token.equals(tag.getUUID("Token")))return;
        if(tag.getBoolean("Cancel")){PENDING.remove(player.getUUID());return;}
        var quest=QuestManager.get(player.server).quest(pending.quest);
        var entity=pending.npc==null?null:player.serverLevel().getEntity(pending.npc);
        var npc=entity instanceof NpcEntity n?n:null;
        if(quest==null||quest.save().hashCode()!=pending.fingerprint||player.level().getGameTime()>pending.until||!player.level().dimension().location().toString().equals(pending.dimension)
                || pending.source!=Offer.OPERATOR && (pending.board!=null ? !quest.boardOnly() || !PortOffice.valid(player,pending.board)
                                         : !QuestService.canReceive(player,quest,npc))){
            PENDING.remove(player.getUUID());player.displayClientMessage(Lang.gui("quest_rewards.expired"),false);return;
        }
        int[] selected=tag.getIntArray("Selected");if(selected.length!=quest.choiceCount||Arrays.stream(selected).distinct().count()!=selected.length)return;
        for(int index:selected)if(index<0||index>=quest.choiceRewards.size())return;
        QuestService.refresh(player,quest);if(QuestService.state(player,quest.id)!=QuestState.READY)return;
        PENDING.remove(player.getUUID());QuestService.grantChoices(player,quest,npc,selected);
    }
    public static void logout(java.util.UUID player){PENDING.remove(player);}
    public static void stopped(){PENDING.clear();}
}
