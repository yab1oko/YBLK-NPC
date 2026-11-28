package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.editor.tabs.ModelSettingsEditor;
import com.ksorgh.yblknpc.client.gui.screen.ModelAnimationScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.client.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** Runs through real render/network/save paths from the command line. Never packaged in the release jar. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID,value=Dist.CLIENT)
public final class Bugfix6ClientChecks {
    private static final List<NpcEntity> SERVER=new CopyOnWriteArrayList<>();
    private static final List<LivingEntity> TARGETS=new CopyOnWriteArrayList<>();
    private static final List<Integer> IDS=new CopyOnWriteArrayList<>();
    private static final List<String> RESULTS=new CopyOnWriteArrayList<>();
    private static final Map<Integer,Float> HEALTH=new HashMap<>();
    private static int ticks,phase,at;
    private static boolean finished,hitSeen,timingValid=true,saved;
    private static NpcEditorScreen editor;
    private static Path moved;
    private static float previousRotation=Float.NaN;
    private static boolean movingBone;
    private static boolean nativeInitialized;

    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa6")||finished||event.phase!=TickEvent.Phase.END)return;
        for(int i=0;i<SERVER.size();i++){
            NpcEntity npc=SERVER.get(i);LivingEntity target=TARGETS.get(i);npc.setTarget(target);
            Float previous=HEALTH.put(i,target.getHealth());
            if(previous!=null&&target.getHealth()<previous){
                hitSeen=true;long age=npc.level().getGameTime()-npc.mobAttackState().getLong("Start");
                if(phase<=2&&age!=npc.appearance().animations.effectiveHitTick()){timingValid=false;RESULTS.add("Damage frame mismatch: "+age+" expected "+npc.appearance().animations.effectiveHitTick());}
            }
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(Boolean.getBoolean("yblk_npc.qa6native")){
            if(!nativeInitialized){nativeInitialized=true;Bugfix6NativeChecks.init();}return;
        }
        if(!Boolean.getBoolean("yblk_npc.qa6")||finished||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.getSingleplayerServer()==null)return;
        try{
            mc.options.pauseOnLostFocus=false;ticks++;
            if(phase==0&&ticks>40){
                mc.setScreen(null);ClientModels.reload();
                check("broken files are reported",ClientModels.errors().containsKey("broken"));
                List<AppearanceData> appearances=new ArrayList<>();
                for(String id:List.of("bb_test","extracted","remote_only")){
                    var pack=ClientModels.pack(id);check("package loads: "+id,pack!=null);
                    AppearanceData data=new AppearanceData();data.model=AppearanceData.Model.IMPORTED;data.importedModel=id;data.mob.enabled=true;data.mob.reach=3;data.mob.cooldown=30;
                    data.mob.width=.6F;data.mob.height=id.equals("extracted")?2.9F:1.5F;data.mob.eyeHeight=data.mob.height*.85F;
                    data.animations.mode=ModelAnimationData.Mode.MAPPED;ModelSettingsEditor.autoMap(data,pack.model());appearances.add(data);
                }
                // Force a genuinely missing client package after the logical server cached its files: subsequent
                // retrieval must traverse catalog/request/chunked S2C data, validation and cache writing.
                Path root=ModelLibrary.folder();moved=root.resolveSibling("qa_remote_"+System.nanoTime());
                Files.move(root.resolve("remote_only"),moved);ClientModels.reload();
                mc.getSingleplayerServer().execute(()->spawn(appearances));phase=1;at=ticks;
            }else if(phase==1&&ticks-at>60&&npcs().size()==3){
                mc.setScreen(new Models());phase=2;at=ticks;
            }else if(phase==2){
                inspectGecko();
                if(ticks-at>160){
                    check("remote package arrives through S2C",ClientModels.pack("remote_only")!=null);
                    check("remote package stored separately",Files.isDirectory(ModelLibrary.folder().resolve(".server")));
                    check("server deals damage",hitSeen);check("damage occurs at configured animation tick",timingValid);
                    check("source mod is absent",!ModList.get().isLoaded("endermanoverhaul"));
                    if(ModList.get().isLoaded("geckolib")){
                        var failures=(Set<?>)field(ImportedModelRenderer.class,null,"FAILED");check("real GeckoLib renderer without built-in fallback",failures.isEmpty());
                        check("GeckoLib bone actually changes",movingBone);
                    }
                    capture("bugfix6-models.png");
                    checkStates();
                    var npc=npcs().get(0);CompoundTag payload=new CompoundTag();payload.putInt("Entity",npc.getId());payload.putUUID("Uuid",npc.getUUID());payload.put("Sections",NpcSections.writeAll(npc));
                    editor=new NpcEditorScreen(new EditorSession(payload));mc.setScreen(editor);phase=3;at=ticks;
                }
            }else if(phase==3&&ticks-at>20){
                mc.setScreen(new ModelAnimationScreen(editor));phase=4;at=ticks;
            }else if(phase==4&&ticks-at>30){
                capture("bugfix6-mapping.png");
                var data=(AppearanceData)editor.session().get(NpcSections.APPEARANCE);data.animations.hitTick=4;data.animations.mappings.put(ModelAnimationData.State.ATTACK,"animation.test.attack");
                editor.markDirty(NpcSections.APPEARANCE);mc.setScreen(editor);
                var save=NpcEditorScreen.class.getDeclaredMethod("save",boolean.class);save.setAccessible(true);save.invoke(editor,false);
                phase=5;at=ticks;
            }else if(phase==5&&ticks-at>30){
                mc.getSingleplayerServer().execute(()->saved=SERVER.get(0).appearance().animations.hitTick==4&&SERVER.get(0).appearance().animations.mappings.get(ModelAnimationData.State.ATTACK).equals("animation.test.attack"));
                phase=6;at=ticks;
            }else if(phase==6&&ticks-at>10){check("mapping and hit tick persist through editor network save",saved);finish(true,null);}
            if(ticks>1400)throw new AssertionError("Timed out in phase "+phase);
        }catch(Throwable failure){finish(false,failure);}
    }

    private static void checkStates(){
        var model=ClientModels.pack("bb_test").model();var npc=ModEntities.NPC.get().create(Minecraft.getInstance().level);
        var data=new AppearanceData();data.model=AppearanceData.Model.IMPORTED;data.importedModel="bb_test";npc.setAppearance(data);
        for(var state:ModelAnimationData.State.values()){
            ModelAnimationPlayer.preview(npc,state);var selected=ModelAnimationPlayer.select(npc,model,0);
            check("animation state resolves: "+state,selected.state()==state&&selected.name().equals("animation.test."+ModelAnimationData.key(state)));
        }
        ModelAnimationPlayer.preview(npc,ModelAnimationData.State.WALK);double speed=ModelAnimationPlayer.select(npc,model,0).speed();
        npc.appearance().animations.walkRate=2;check("walk animation speed is adjustable",Math.abs(ModelAnimationPlayer.select(npc,model,0).speed()-2*speed)<.001);
        npc.appearance().animations.mappings.put(ModelAnimationData.State.WALK,"-");
        check("None override stops animation",ModelAnimationPlayer.select(npc,model,0).name().isEmpty());
        ModelAnimationPlayer.clearPreview(npc);npc.appearance().animations.mappings.clear();npc.hurtTime=5;npc.hurtDuration=10;
        check("hurt state takes priority",ModelAnimationPlayer.select(npc,model,0).state()==ModelAnimationData.State.HURT);
        npc.setHealth(0);check("death state takes priority",ModelAnimationPlayer.select(npc,model,0).state()==ModelAnimationData.State.DEATH);
        npc.discard();
    }

    private static void spawn(List<AppearanceData> appearances){
        var server=Minecraft.getInstance().getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().get(0);
        for(int i=0;i<appearances.size();i++){
            var npc=ModEntities.NPC.get().create(level);npc.moveTo(player.getX()+5+i*4,player.getY(),player.getZ(),90,0);npc.setAppearance(appearances.get(i));
            CombatData combat=new CombatData();combat.enabled=true;combat.attackHostileMobs=false;combat.attackEnemyNpcs=false;combat.attackHostilePlayers=false;combat.retaliate=false;combat.retreatHealth=0;npc.setCombat(combat);npc.setInvulnerable(true);npc.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
            var target=EntityType.HUSK.create(level);target.moveTo(npc.getX()+1.5,npc.getY(),npc.getZ(),0,0);target.setNoAi(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
            level.addFreshEntity(target);level.addFreshEntity(npc);TARGETS.add(target);SERVER.add(npc);IDS.add(npc.getId());npc.setTarget(target);
        }
    }
    private static List<NpcEntity> npcs(){var level=Minecraft.getInstance().level;return IDS.stream().map(level::getEntity).filter(NpcEntity.class::isInstance).map(NpcEntity.class::cast).toList();}
    @SuppressWarnings("unchecked") private static void inspectGecko()throws Exception{
        if(!ModList.get().isLoaded("geckolib"))return;
        var renderers=(Map<?,?>)field(com.ksorgh.yblknpc.compat.geckolib.GeckoImportedRenderer.class,null,"RENDERERS");
        for(Object value:renderers.values()){
            var renderer=(software.bernie.geckolib.renderer.GeoObjectRenderer<?>)value;var bone=renderer.getGeoModel().getBone("arm").orElse(null);
            if(bone!=null){float angle=bone.getRotX();if(Float.isFinite(previousRotation)&&Math.abs(previousRotation-angle)>.001)movingBone=true;previousRotation=angle;}
        }
    }
    private static Object field(Class<?> type,Object object,String name)throws Exception{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(object);}
    private static void capture(String file){var mc=Minecraft.getInstance();Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->{});}
    private static void check(String label,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+label);if(!pass)throw new AssertionError(label);}
    private static void finish(boolean pass,Throwable failure){
        finished=true;var mc=Minecraft.getInstance();
        try{if(failure!=null){RESULTS.add(failure.toString());failure.printStackTrace();}RESULTS.add(pass?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(mc.gameDirectory.toPath().resolve("bugfix6-results.txt"),RESULTS);
            if(moved!=null&&Files.exists(moved)&&!Files.exists(ModelLibrary.folder().resolve("remote_only")))Files.move(moved,ModelLibrary.folder().resolve("remote_only"));
        }catch(Exception exception){exception.printStackTrace();}
        mc.getSingleplayerServer().execute(()->{SERVER.forEach(Entity::discard);TARGETS.forEach(Entity::discard);});mc.stop();
    }
    private static final class Models extends UiScreen{
        Models(){super(Component.literal("YBLK NPC imported models: source mod absent"),null);}
        @Override protected void build(){var list=npcs();for(int i=0;i<list.size();i++){var npc=list.get(i);int w=width/list.size(),x=i*w;ui.root().add(new UiLabel(Component.literal(npc.appearance().importedModel))).setBounds(x,5,w,20);ui.root().add(new UiEntityPreview(()->npc).hideLabels()).setBounds(x,30,w,height-40);}}
    }
}
