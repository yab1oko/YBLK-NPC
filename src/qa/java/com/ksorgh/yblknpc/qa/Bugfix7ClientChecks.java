package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.debug.ClientDebug;
import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.screen.ModelAnimationScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.Files;
import java.util.*;

/** Tests actual native fields, rendered bones, packet telemetry and editor save in SP or a dedicated connection. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID,value=Dist.CLIENT)
public final class Bugfix7ClientChecks {
    private static final List<String> RESULTS=new ArrayList<>();
    private static final Set<String> SEEN=new HashSet<>();
    private static int ticks,phase,at;private static boolean finished,spawned,late,bone;private static NpcEditorScreen editor;
    private static float armMin=Float.POSITIVE_INFINITY,armMax=Float.NEGATIVE_INFINITY;
    private static boolean peerSeen;
    private static List<NpcEntity> npcs(){var level=Minecraft.getInstance().level;List<NpcEntity> result=new ArrayList<>();for(var entity:level.entitiesForRendering())if(entity instanceof NpcEntity npc&&npc.getName().getString().startsWith("QA7/")&&!npc.getName().getString().equals("QA7/sonic"))result.add(npc);return result;}
    private static NpcEntity find(String type){return npcs().stream().filter(npc->npc.getName().getString().equals("QA7/"+type)).findFirst().orElseThrow();}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa7")||finished||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        try{
            ticks++;mc.options.pauseOnLostFocus=false;
            if(mc.getSingleplayerServer()==null&&mc.getConnection()!=null&&mc.getConnection().getOnlinePlayers().size()>=2)peerSeen=true;
            if(!spawned&&mc.getSingleplayerServer()!=null&&ticks>60){spawned=true;mc.setScreen(null);var player=mc.player;mc.getSingleplayerServer().execute(()->Bugfix7ServerChecks.spawn(mc.getSingleplayerServer().overworld(),player.getX()+256,player.getY()+4,player.getZ()+256));}
            if(phase==0&&ticks>100&&npcs().size()>=Bugfix7ServerChecks.TYPES.size()){
                check("server high HP synchronized to client",find("warden").getHealth()>=2000&&find("warden").getMaxHealth()>=2000);
                mc.setScreen(new Models());phase=1;at=ticks;
            }else if(phase==1){
                inspect();
                int elapsed=ticks-at;
                if(elapsed>=120&&elapsed<=280&&elapsed%40==0){int first=5+(elapsed-120)/40*5;mc.setScreen(new Models(Bugfix7ServerChecks.TYPES.subList(first,Math.min(first+5,Bugfix7ServerChecks.TYPES.size()))));}
                if(elapsed==320)mc.setScreen(new Models());
                if(elapsed>360&&(!Boolean.getBoolean("yblk_npc.qa7observer")||peerSeen)){
                    RESULTS.add("Tracked NPC signals: "+npcs().stream().map(n->n.getName().getString()+"/"+n.getId()+"="+n.mobAttackState()).toList());
                    for(String name:List.of("warden","iron_golem","ravager","zombie","evoker","blaze","ghast","vex","guardian","creeper","hoglin","zoglin","bee","wolf","rabbit","shulker"))check("native animation state: "+name,SEEN.contains(name));
                    check("Warden real rendered arm moves",armMax-armMin>.3F);
                    check("late tracking reconstructs Warden animation time",late);
                    check("all "+Bugfix7ServerChecks.TYPES.size()+" vanilla model types avoid renderer fallback",npcs().stream().allMatch(n->DisguiseRenderer.isUsable(n.appearance().disguiseType())));
                    capture("bugfix7-vanilla.png");
                    if(Boolean.getBoolean("yblk_npc.qa7observer")){check("two physical clients present",peerSeen);check("observer sees high server health",find("warden").getMaxHealth()>=2000);finish(true,null);return;}
                    var npc=find("warden");var request=new CompoundTag();request.putUUID("Uuid",npc.getUUID());
                    com.ksorgh.yblknpc.network.ModNetwork.sendToServer(new com.ksorgh.yblknpc.network.NpcActionPacket(npc.getId(),"reopen",request));phase=2;at=ticks;
                }
            }else if(phase==2&&ticks-at>15&&mc.screen instanceof NpcEditorScreen opened){
                editor=opened;check("editor opened through real C2S/S2C",editor.session().context().getDouble("MaxHealthLimit")==1000000);
                mc.setScreen(new ModelAnimationScreen(editor));phase=3;at=ticks;
            }else if(phase==3&&ticks-at>25){
                check("native timing controls are present",mc.screen instanceof ModelAnimationScreen screen&&flatten(screen.ui().root()).stream().filter(UiNumberField.class::isInstance).count()>=2);
                capture("bugfix7-native-settings.png");mc.setScreen(editor);var select=NpcEditorScreen.class.getDeclaredMethod("selectTab",int.class);select.setAccessible(true);select.invoke(editor,1);
                var field=flatten(editor.ui().root()).stream().filter(UiNumberField.class::isInstance).map(UiNumberField.class::cast).filter(value->value.getValue().equals("2000")).findFirst().orElseThrow();
                field.setValue("100000");field.refresh();check("real HP field accepts 100000",((StatsData)editor.session().get(NpcSections.STATS)).maxHealth==100000);capture("bugfix7-health-editor.png");
                var save=NpcEditorScreen.class.getDeclaredMethod("save",boolean.class);save.setAccessible(true);save.invoke(editor,false);phase=4;at=ticks;
            }else if(phase==4&&ticks-at>60){
                RESULTS.add("Editor request HP: "+((StatsData)editor.session().get(NpcSections.STATS)).maxHealth+"; live client HP="+find("warden").getHealth()+"/"+find("warden").getMaxHealth());
                check("100000 HP editor save reaches server and client",find("warden").getHealth()==100000&&find("warden").getMaxHealth()==100000);
                var info=ClientDebug.npcs().stream().filter(n->n.name().equals("QA7/warden")).findFirst().orElseThrow();
                check("debug wand receives server attribute/armor/damage telemetry",info.healthDebug().contains("Base")&&info.healthDebug().contains("Armor")&&info.healthDebug().contains("Last"));
                if(mc.getSingleplayerServer()==null)check("editor and observer connected together",peerSeen);
                finish(true,null);
            }
            if(ticks==240&&phase==0)System.out.println("QA7_WAIT seen="+npcs().stream().map(n->n.getName().getString()).toList()+" server="+Bugfix7ServerChecks.NPCS.stream().map(n->n.getName().getString()+"/"+n.getId()+"@"+n.position()+" removed="+n.isRemoved()).toList());
            if(ticks>1600)throw new AssertionError("Client QA timeout phase "+phase+" NPCs "+npcs().stream().map(n->n.getName().getString()).toList());
        }catch(Throwable failure){finish(false,failure);}
    }
    private static List<UiElement> flatten(UiElement root){List<UiElement> result=new ArrayList<>();result.add(root);if(root instanceof UiContainer container)for(var child:container.children())result.addAll(flatten(child));return result;}
    private static void inspect(){
        for(var npc:npcs()){
            var dummy=DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");String name=npc.getName().getString().substring(4);
            if(dummy instanceof Warden warden&&warden.attackAnimationState.isStarted()){
                SEEN.add(name);
                var renderer=(LivingEntityRenderer<?,?>)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
                if(renderer.getModel() instanceof WardenModel<?> model){float rotation=model.root().getChild("bone").getChild("body").getChild("right_arm").xRot;armMin=Math.min(armMin,rotation);armMax=Math.max(armMax,rotation);}
                var signal=npc.mobAttackState();long age=npc.level().getGameTime()-signal.getLong("Start");
                if(!late&&age>=3&&age<12){DisguiseRenderer.clear();DisguiseRenderer.tick(npc);var fresh=(Warden)DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");fresh.attackAnimationState.updateTime(npc.tickCount,1);late=Math.abs(fresh.attackAnimationState.getAccumulatedTime()-age*50)<=1;}
            }
            if(dummy instanceof IronGolem golem&&golem.getAttackAnimationTick()>0)SEEN.add(name);
            if(dummy instanceof Ravager ravager&&ravager.getAttackTick()>0)SEEN.add(name);
            if(dummy instanceof Zombie&&dummy.attackAnim>.1)SEEN.add(name);
            if(dummy instanceof SpellcasterIllager caster&&caster.isCastingSpell())SEEN.add(name);
            if(dummy instanceof Blaze&&dummy.isOnFire())SEEN.add(name);
            if(dummy instanceof Ghast ghast&&ghast.isCharging())SEEN.add(name);
            if(dummy instanceof Vex vex&&vex.isCharging())SEEN.add(name);
            if(dummy instanceof Guardian guardian&&guardian.hasActiveAttackTarget())SEEN.add(name);
            if(dummy instanceof Creeper creeper&&creeper.getSwellDir()==1)SEEN.add(name);
            if(dummy instanceof net.minecraft.world.entity.monster.hoglin.Hoglin hoglin&&hoglin.getAttackAnimationRemainingTicks()>0)SEEN.add(name);
            if(dummy instanceof Zoglin zoglin&&zoglin.getAttackAnimationRemainingTicks()>0)SEEN.add(name);
            if(dummy instanceof net.minecraft.world.entity.animal.Bee bee&&bee.getRollAmount(1)>.01)SEEN.add(name);
            if(dummy instanceof net.minecraft.world.entity.animal.Wolf wolf&&wolf.isAngry())SEEN.add(name);
            if(dummy instanceof net.minecraft.world.entity.animal.Rabbit rabbit&&rabbit.getJumpCompletion(0)>0)SEEN.add(name);
            if(dummy instanceof Shulker shulker&&shulker.getClientPeekAmount(1)>.01)SEEN.add(name);
        }
    }
    private static void capture(String name){var mc=Minecraft.getInstance();Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),message->{});}
    private static void check(String name,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+name);if(!pass)throw new AssertionError(name);}
    private static void finish(boolean pass,Throwable failure){finished=true;var mc=Minecraft.getInstance();try{if(failure!=null){failure.printStackTrace();RESULTS.add(failure.toString());}RESULTS.add(pass?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(mc.gameDirectory.toPath().resolve("bugfix7-client-results.txt"),RESULTS);}catch(Exception exception){exception.printStackTrace();}if(mc.getSingleplayerServer()!=null)mc.getSingleplayerServer().execute(()->Bugfix7ServerChecks.finish(pass,failure,false));mc.stop();}
    private static final class Models extends UiScreen{
        private final List<String> names;
        Models(){this(List.of("warden","iron_golem","ravager","zombie","evoker"));}
        Models(List<String> names){super(Component.literal("YBLK NPC: native vanilla attacks"),null);this.names=names;}
        @Override protected void build(){for(int i=0;i<names.size();i++){var npc=find(names.get(i));int w=width/names.size(),x=i*w;ui.root().add(new UiLabel(Component.literal(names.get(i)))).setBounds(x,8,w,15);ui.root().add(new UiEntityPreview(()->npc).hideLabels()).setBounds(x,30,w,height-40);}}
    }
}
