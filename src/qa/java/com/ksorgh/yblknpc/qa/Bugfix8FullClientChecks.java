package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.*;
import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.editor.search.SearchLanguages;
import com.ksorgh.yblknpc.client.gui.screen.*;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.*;
import com.ksorgh.yblknpc.network.*;
import com.ksorgh.yblknpc.quest.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.role.*;
import net.minecraft.client.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Real client screens, packets, keybind and reward turn-in in a copied QA world. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID,value=Dist.CLIENT)
public final class Bugfix8FullClientChecks {
    private static final List<String> RESULTS=new ArrayList<>();private static int ticks,phase,at;private static boolean done;private static NpcEditorScreen editor;
    private static volatile NpcEntity npc;private static volatile Throwable serverFailure;private static volatile boolean rewardOnce,orderReceived;
    private static void check(String label,boolean value){RESULTS.add((value?"PASS ":"FAIL ")+label);System.out.println(RESULTS.get(RESULTS.size()-1));if(!value)throw new AssertionError(label);}
    private static void server(Runnable work){Minecraft.getInstance().getSingleplayerServer().execute(()->{try{work.run();}catch(Throwable failure){serverFailure=failure;}});}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){if(!Boolean.getBoolean("yblk_npc.qaFullClient")||done||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();ticks++;mc.options.pauseOnLostFocus=false;
        if(mc.player==null||mc.level==null){if(ticks%200==0)System.out.println("FULL_QA_BOOT "+(mc.screen==null?"none":mc.screen.getClass().getName()));if(ticks>4800)finish(new AssertionError("Boot timeout"));return;}
        try{
            if(serverFailure!=null)throw new AssertionError("Server test",serverFailure);if(CompatHooks.isLoaded("irons_spellbooks"))Bugfix8FullMagicClientChecks.observe();
            if(phase==0&&ticks>60){mc.setScreen(null);server(()->{var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);player.setGameMode(GameType.CREATIVE);npc=ModEntities.NPC.get().create(player.level());npc.moveTo(player.getX()+2,player.getY(),player.getZ()+2,180,0);npc.setCustomName(net.minecraft.network.chat.Component.literal("Full QA NPC"));npc.setInvulnerable(true);npc.spawnData().respawn=false;npc.setTransient(true);var behavior=npc.behavior().copy();var schedule=new ScheduleData.Entry();schedule.point=npc.blockPosition();behavior.schedule.entries.add(schedule);npc.setBehavior(behavior);var combat=npc.combat().copy();combat.enabled=false;combat.boss.enabled=true;combat.boss.name="Full QA Boss";combat.boss.phases.add(new BossData.Phase());npc.setCombat(combat);player.serverLevel().addFreshEntity(npc);NpcEditing.open(player,npc);if(CompatHooks.isLoaded("irons_spellbooks"))Bugfix8FullMagicClientChecks.spawn(player);});phase=1;at=ticks;}
            if(phase==1&&mc.screen instanceof NpcEditorScreen opened&&ticks-at>20){editor=opened;var tabs=EditorTabs.create();check("Magic tab follows installed mod",tabs.stream().anyMatch(t->t.id().equals(NpcSections.MAGIC))==CompatHooks.isLoaded("irons_spellbooks"));
                var index=editor.getClass().getDeclaredMethod("searchIndex");index.setAccessible(true);var rows=(List<?>)index.invoke(editor);Set<String> keys=new HashSet<>();for(var result:rows){var accessor=result.getClass().getDeclaredMethod("entry");accessor.setAccessible(true);var row=(UiForm.Entry)accessor.invoke(result);keys.add(SearchLanguages.key(row.label()));}
                for(String key:List.of("schedule.enabled","personality.fade_days","combat_role.kind","boss.threshold","editor.faction.entity_assignments","editor.role.hire_teleport"))check("new setting indexed: "+key,keys.contains("gui.yblk_npc."+key));
                var languages=new SearchLanguages();for(String key:List.of("gui.yblk_npc.boss.threshold","gui.yblk_npc.combat_role.heal_amount","gui.yblk_npc.schedule.activity","gui.yblk_npc.personality.fade_days"))check("both languages loaded: "+key,languages.texts(net.minecraft.network.chat.Component.translatable(key)).stream().distinct().count()>=3);
                for(var tab:tabs){var container=new UiContainer();tab.build(editor,container,10,30,320);check("tab builds: "+tab.id(),!container.children().isEmpty());}
                reveal("gui.yblk_npc.schedule.enabled");phase=2;at=ticks;
            }
            if(phase==2&&ticks-at>20){shot("full-schedule.png");reveal("gui.yblk_npc.boss.threshold");phase=3;at=ticks;}
            if(phase==3&&ticks-at>20){shot("full-boss-phases.png");if(CompatHooks.isLoaded("irons_spellbooks"))reveal("gui.yblk_npc.editor.magic.enabled");phase=4;at=ticks;}
            if(phase==4&&ticks-at>20){if(CompatHooks.isLoaded("irons_spellbooks"))shot("full-magic.png");editor.onClose();server(()->{var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);var quest=new Quest("full_client_choice");quest.title="Choose a reward";quest.autoComplete=true;quest.choiceCount=1;quest.choiceRewards.add(new ItemStack(Items.EMERALD,3));quest.choiceRewards.add(new ItemStack(Items.GOLD_INGOT,4));QuestService.reset(player,quest.id);QuestManager.get(player.server).put(quest);QuestService.start(player,quest,npc);QuestService.refresh(player,quest);});phase=5;at=ticks;}
            if(phase==5&&mc.screen instanceof QuestRewardScreen screen&&ticks-at>10){check("reward confirm disabled before choice",!button(screen,"gui.yblk_npc.quest_rewards.confirm").isEnabled());var item=buttons(screen).stream().filter(b->b.label().getString().contains("×3")).findFirst().orElseThrow();click(item);check("reward confirm enabled after one selection",button((UiScreen)mc.screen,"gui.yblk_npc.quest_rewards.confirm").isEnabled());phase=6;at=ticks;}
            if(phase==6&&ticks-at>20){shot("full-choice-reward.png");click(button((UiScreen)mc.screen,"gui.yblk_npc.quest_rewards.confirm"));server(()->{var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);rewardOnce=QuestService.state(player,"full_client_choice")==QuestState.COMPLETED;var role=npc.role().copy();role.type=RoleTypes.FOLLOWER;role.hirePrice=0;role.hireItem=ItemStack.EMPTY;role.hireMinutes=0;npc.setRole(role);RoleService.hire(player,npc);});phase=7;at=ticks;}
            if(phase==7&&ticks-at>30){check("real reward packet completed quest",rewardOnce);KeyMapping.click(ClientKeys.COMPANIONS.getDefaultKey());phase=8;at=ticks;}
            if(phase==8&&mc.screen instanceof FollowerScreen screen&&ticks-at>15){for(String order:List.of("attack","home","leader"))check("companion command visible: "+order,button(screen,"gui.yblk_npc.role.follower.order."+order)!=null);shot("full-companions.png");click(button(screen,"gui.yblk_npc.role.follower.order.stay"));phase=9;at=ticks;}
            if(phase==9&&ticks-at>30){server(()->orderReceived=npc.hire()!=null&&npc.hire().order==HireState.Order.STAY);phase=10;at=ticks;}
            if(phase==10&&ticks-at>10){check("keybind menu sent owner order",orderReceived);mc.setScreen(null);NbtTransfer.sendToServer(NpcTransfer.REQUEST,new CompoundTag());phase=11;at=ticks;}
            if(phase==11&&mc.screen instanceof ExportBrowserScreen screen&&ticks-at>20){shot("full-export-import.png");screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_F,0,org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL);check("global Ctrl+F popup",screen.ui().hasPopup());phase=12;at=ticks;}
            if(phase==12&&ticks-at>10){if(CompatHooks.isLoaded("irons_spellbooks")){Bugfix8FullMagicClientChecks.verify();check("Iron client packets, real keyframes and damage",true);}finish(null);}
            if(ticks>3600)throw new AssertionError("Client QA timeout at phase "+phase+" screen "+(mc.screen==null?"null":mc.screen.getClass().getName()));
        }catch(Throwable failure){finish(failure);}
    }
    private static void reveal(String key)throws Exception{var index=editor.getClass().getDeclaredMethod("searchIndex");index.setAccessible(true);for(var result:(List<?>)index.invoke(editor)){var accessor=result.getClass().getDeclaredMethod("entry");accessor.setAccessible(true);var entry=(UiForm.Entry)accessor.invoke(result);if(SearchLanguages.key(entry.label()).equals(key)){var method=editor.getClass().getDeclaredMethod("openResult",result.getClass());method.setAccessible(true);method.invoke(editor,result);return;}}throw new AssertionError("Missing setting "+key);}
    private static List<UiButton> buttons(UiScreen screen){List<UiButton> result=new ArrayList<>();walk(screen.ui().root(),result);return result;}
    private static void walk(UiContainer parent,List<UiButton> result){for(var element:parent.children()){if(element instanceof UiButton button)result.add(button);if(element instanceof UiContainer child)walk(child,result);}}
    private static UiButton button(UiScreen screen,String key){return buttons(screen).stream().filter(b->SearchLanguages.key(b.label()).equals(key)).findFirst().orElseThrow(()->new AssertionError("Missing button "+key));}
    private static void click(UiButton button){button.mouseClicked(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0);}
    private static void shot(String name){var mc=Minecraft.getInstance();Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),message->{});}
    private static void finish(Throwable failure){if(done)return;done=true;if(failure!=null){failure.printStackTrace();RESULTS.add("FAIL "+failure);}RESULTS.add(failure==null?"ALL CHECKS PASSED":"CHECKS FAILED");var mc=Minecraft.getInstance();try{Files.write(mc.gameDirectory.toPath().resolve("bugfix8-full-client-results.txt"),RESULTS);}catch(Exception e){e.printStackTrace();}if(mc.getSingleplayerServer()!=null)server(()->{if(npc!=null)npc.discard();if(CompatHooks.isLoaded("irons_spellbooks"))Bugfix8FullMagicClientChecks.clean();});mc.stop();}
}
