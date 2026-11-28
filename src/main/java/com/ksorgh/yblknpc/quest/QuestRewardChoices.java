package com.ksorgh.yblknpc.quest;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** One pending offer per player. The nonce and quest fingerprint make claims single-use and edit-safe. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class QuestRewardChoices {
    public static final String OFFER="quest_reward_offer",CHOOSE="quest_reward_choose",REQUEST="quest_reward_request";
    private record Pending(UUID token,String quest,int fingerprint,String dimension,UUID npc,long until) { }
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private QuestRewardChoices(){ }
    public static void init(){
        NbtTransfer.registerServer(CHOOSE,QuestRewardChoices::choose);
        NbtTransfer.registerServer(REQUEST,(player,tag)->{
            var quest=QuestManager.get(player.server).quest(tag.getString("Quest"));if(quest==null)return;QuestService.refresh(player,quest);if(QuestService.state(player,quest.id)!=QuestState.READY)return;
            var data=PlayerNpcData.get(player).quests().getCompound(quest.id);var entity=data.hasUUID("GiverId")?player.serverLevel().getEntity(data.getUUID("GiverId")):null;
            var npc=entity instanceof NpcEntity n&&n.isAlive()&&n.distanceToSqr(player)<100?n:null;
            if(quest.autoComplete||npc!=null)offer(player,quest,npc,true);else player.displayClientMessage(Lang.gui("quest_rewards.return_to_giver"),false);
        });
    }
    public static void offer(ServerPlayer player,Quest quest,NpcEntity npc){offer(player,quest,npc,false);}
    private static void offer(ServerPlayer player,Quest quest,NpcEntity npc,boolean resend){
        if(quest.choiceCount<=0)return;var old=PENDING.get(player.getUUID());long now=player.level().getGameTime();int fingerprint=quest.save().hashCode();
        if(!resend&&old!=null&&old.quest.equals(quest.id)&&old.fingerprint==fingerprint&&now<old.until)return;
        var pending=new Pending(UUID.randomUUID(),quest.id,fingerprint,player.level().dimension().location().toString(),npc==null?null:npc.getUUID(),now+1200);PENDING.put(player.getUUID(),pending);
        var tag=new CompoundTag();tag.putUUID("Token",pending.token);tag.putString("Quest",quest.id);tag.putString("Title",quest.displayTitle());tag.putInt("Count",quest.choiceCount);var items=new ListTag();for(var stack:quest.choiceRewards){var row=new CompoundTag();NbtUtil.putItem(row,"Item",stack);items.add(row);}tag.put("Items",items);NbtTransfer.sendToPlayer(player,OFFER,tag);
    }
    private static void choose(ServerPlayer player,CompoundTag tag){
        var pending=PENDING.get(player.getUUID());if(pending==null||!tag.hasUUID("Token")||!pending.token.equals(tag.getUUID("Token")))return;
        if(tag.getBoolean("Cancel")){PENDING.remove(player.getUUID());return;}
        var quest=QuestManager.get(player.server).quest(pending.quest);
        var entity=pending.npc==null?null:player.serverLevel().getEntity(pending.npc);
        var npc=entity instanceof NpcEntity n?n:null;
        if(quest==null||quest.save().hashCode()!=pending.fingerprint||player.level().getGameTime()>pending.until||!player.level().dimension().location().toString().equals(pending.dimension)
                ||pending.npc!=null&&(npc==null||!npc.isAlive()||npc.distanceToSqr(player)>=100)){
            PENDING.remove(player.getUUID());player.displayClientMessage(Lang.gui("quest_rewards.expired"),false);return;
        }
        int[] selected=tag.getIntArray("Selected");if(selected.length!=quest.choiceCount||Arrays.stream(selected).distinct().count()!=selected.length)return;
        for(int index:selected)if(index<0||index>=quest.choiceRewards.size())return;
        QuestService.refresh(player,quest);if(QuestService.state(player,quest.id)!=QuestState.READY)return;
        PENDING.remove(player.getUUID());QuestService.claimRewardChoices(player,quest,npc,selected);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){PENDING.remove(event.getEntity().getUUID());}
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event){PENDING.clear();}
}
