package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import java.nio.file.Files;
import java.util.*;

/** Command-driven source-controller diagnosis. Only included in -Pqa development runs. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID,value=Dist.CLIENT)
public final class Bugfix8ClientChecks {
    private static final List<String> TYPES=List.of("endermanoverhaul:badlands_enderman","creeperoverhaul:bamboo_creeper","graveyard:ghoul");
    private static final List<NpcEntity> SERVER=new ArrayList<>();
    private static final List<LivingEntity> TARGETS=new ArrayList<>();
    private static final List<Integer> IDS=new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<String> RESULTS=new ArrayList<>();
    private static final Set<String> ATTACKS=new HashSet<>();
    private static final Map<String,Set<Integer>> SERIALS=new HashMap<>();
    private static final Map<String,float[]> BONES=new HashMap<>();
    private static final Set<String> MOVING=new HashSet<>();
    private static final Set<String> DAMAGE=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Map<String,Set<Integer>> EXPECTED= new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<Integer,Float> PREVIOUS=new HashMap<>();
    private static volatile Throwable serverFailure;
    private static int editIndex;private static boolean late,recreated;private static com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen editor;
    private static boolean peerSeen;private static int peerAt;
    private static volatile int ticks,phase,at;private static boolean done;
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa8")||done||event.phase!=TickEvent.Phase.END)return;
        try{for(int i=0;i<SERVER.size();i++){
            var npc=SERVER.get(i);var target=TARGETS.get(i);npc.setNoGravity(true);npc.setTarget(target);target.setPos(npc.getX()+1.2,npc.getY(),npc.getZ());target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            var previous=PREVIOUS.put(i,target.getHealth());
            if(previous!=null&&target.getHealth()<previous&&npc.appearance().profile.matches(npc.appearance())){
                var signal=npc.mobAttackState();if(npc.level().getGameTime()-signal.getLong("Start")!=signal.getInt("Hit"))throw new AssertionError("Damage frame mismatch "+npc.appearance().entityType+" "+signal);
                DAMAGE.add(npc.appearance().entityType);
                if(phase==4&&ticks-at>20&&ticks-at<180)EXPECTED.computeIfAbsent(npc.appearance().entityType,k->java.util.concurrent.ConcurrentHashMap.newKeySet()).add(signal.getInt("Serial"));
            }
        }}catch(Throwable failure){serverFailure=failure;}
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa8")||done||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null){
            if(mc.screen!=null&&++ticks%80==0){System.out.println("QA8_BOOT_SCREEN "+mc.screen.getClass().getName()+" "+mc.screen.children().stream().filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).map(w->w.getMessage().getString()).toList());
                if(mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen||mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)mc.screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).filter(b->b.getMessage().getString().toLowerCase(Locale.ROOT).matches(".*(proceed|continue|продолжить|загрузить).*")).findFirst().ifPresent(net.minecraft.client.gui.components.Button::onPress);
            }return;
        }
        try{
            ticks++;mc.options.pauseOnLostFocus=false;
            boolean multiplayer=mc.getSingleplayerServer()==null;
            if(multiplayer&&mc.getConnection().getOnlinePlayers().size()>=2){if(!peerSeen)peerAt=ticks;peerSeen=true;}
            if(serverFailure!=null)throw new AssertionError("Server QA",serverFailure);
            if(phase==0&&ticks>60){
                mc.setScreen(null);
                if(!multiplayer){mc.getSingleplayerServer().execute(Bugfix8ClientChecks::spawn);phase=1;at=ticks;}
                else{var found=new ArrayList<Integer>();for(String type:TYPES)for(var entity:mc.level.entitiesForRendering())if(entity instanceof NpcEntity npc&&npc.getName().getString().equals("QA8/"+type))found.add(npc.getId());if(found.size()==TYPES.size()){IDS.addAll(found);phase=1;at=ticks;}}
            }
            var npcs=IDS.stream().map(id->mc.level.getEntity(id)).filter(NpcEntity.class::isInstance).map(NpcEntity.class::cast).toList();
            if(phase==1&&npcs.size()==TYPES.size()&&ticks-at>30){if(Boolean.getBoolean("yblk_npc.qa8observer")){mc.setScreen(new Models());phase=4;}else{requestEditor(npcs.get(0));phase=2;}at=ticks;}
            if(phase==2&&mc.screen instanceof com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen opened&&ticks-at>10){
                editor=opened;var appearance=(AppearanceData)editor.session().get(NpcSections.APPEARANCE);
                com.ksorgh.yblknpc.client.gui.editor.tabs.ModelSettingsEditor.selected(editor,appearance);
                check("automatic profile on model selection: "+appearance.entityType,appearance.profile.matches(appearance));
                RESULTS.add("PROFILE "+appearance.entityType+" "+appearance.profile.toTag());
                check("physical defaults captured",appearance.mob.enabled&&appearance.mob.width>0&&appearance.mob.height>0&&appearance.mob.speed>0);
                var method=editor.getClass().getDeclaredMethod("save",boolean.class);method.setAccessible(true);method.invoke(editor,false);phase=3;at=ticks;
            }
            if(phase==3&&ticks-at>30&&npcs.get(editIndex).appearance().profile.matches(npcs.get(editIndex).appearance())){
                check("real editor save synchronizes profile: "+TYPES.get(editIndex),!npcs.get(editIndex).appearance().profile.geometry.isEmpty());
                int expected=editIndex==2?2:0;check("verified source hit delay "+expected+": "+TYPES.get(editIndex),npcs.get(editIndex).appearance().profile.attacks.get(0).hit()==expected);editor.onClose();editIndex++;
                if(editIndex<TYPES.size()){requestEditor(npcs.get(editIndex));phase=2;at=ticks;}
                else{mc.setScreen(new Models());phase=4;at=ticks;}
            }
            if(phase==4){
                for(var npc:npcs){var dummy=DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");var source=SourceModels.get(npc,npc.appearance());if(source==null)throw new AssertionError("Source missing: "+npc.appearance().entityType);
                    var manager=((GeoAnimatable)dummy).getAnimatableInstanceCache().getManagerForId(dummy.getId());
                    var signal=npc.mobAttackState();long age=npc.level().getGameTime()-signal.getLong("Start");
                    for(var controller:manager.getAnimationControllers().values())if(controller.getCurrentRawAnimation()!=null&&!controller.getAnimationState().name().contains("STOP")&&controller.getCurrentRawAnimation().getAnimationStages().stream().anyMatch(stage->stage.animationName().toLowerCase(Locale.ROOT).contains("attack"))&&age>=0&&age<signal.getInt("Duration")){
                        ATTACKS.add(npc.appearance().entityType);SERIALS.computeIfAbsent(npc.appearance().entityType,k->new HashSet<>()).add(signal.getInt("Serial"));
                        var renderer=(software.bernie.geckolib.renderer.GeoRenderer<?>)mc.getEntityRenderDispatcher().getRenderer(dummy);
                        var attack=source.model().animations.get(controller.getCurrentRawAnimation().getAnimationStages().get(0).animationName());
                        if(attack!=null)for(String name:com.ksorgh.yblknpc.model.ModelDefinition.object(attack.json(),"bones").keySet()){
                            var bone=renderer.getGeoModel().getBone(name).orElse(null);if(bone==null)continue;var value=new float[]{bone.getRotX(),bone.getRotY(),bone.getRotZ(),bone.getPosX(),bone.getPosY(),bone.getPosZ()};String key=npc.appearance().entityType+"/"+name;var old=BONES.put(key,value);
                            if(old!=null)for(int k=0;k<value.length;k++)if(Math.abs(old[k]-value[k])>.005)MOVING.add(npc.appearance().entityType);
                        }
                        if(recreated&&!late&&age>=5&&age<signal.getInt("Duration")&&npc.appearance().entityType.equals("graveyard:ghoul")){
                            var clock=controller.getClass().getDeclaredField("lastSynchronizedTick");clock.setAccessible(true);double value=clock.getDouble(controller);if(Math.abs(value-age)<=2){late=true;RESULTS.add("PASS late source controller actual clock="+value+" server age="+age);}
                        }
                    }
                    if(!recreated&&age>=4&&age<signal.getInt("Duration")-2&&npc.appearance().entityType.equals("graveyard:ghoul")){DisguiseRenderer.clear();DisguiseRenderer.tick(npc);recreated=true;}
                    checkSilent("source dummy is untracked",mc.level.getEntity(dummy.getId())!=dummy);
                }
                if(ticks-at>220&&(!multiplayer||peerSeen&&ticks-peerAt>80)){
                    for(var npc:npcs){String type=npc.appearance().entityType;var expected=EXPECTED.getOrDefault(type,Set.of());var seen=SERIALS.getOrDefault(type,Set.of());if(!multiplayer)check("animation observed for every measured server hit: "+type+" count="+expected.size(),expected.size()>=5&&seen.containsAll(expected));else check("dedicated attack signals rendered: "+type+" count="+seen.size(),seen.size()>=5);check("real rendered attack bones move: "+type,MOVING.contains(type));if(!multiplayer)check("authoritative source hit timing: "+type,DAMAGE.contains(type));check("source renderer avoids fallback: "+type,DisguiseRenderer.isUsable(npc.appearance().disguiseType()));}
                    if(Boolean.getBoolean("yblk_npc.qaFullMP")){var bars=mc.gui.getBossOverlay().getClass().getDeclaredField("events");bars.setAccessible(true);check("boss bar received by multiplayer client",!((java.util.Map<?,?>)bars.get(mc.gui.getBossOverlay())).isEmpty());var music=com.ksorgh.yblknpc.client.BossMusic.class.getDeclaredField("PLAYING");music.setAccessible(true);check("encounter music received by multiplayer client",!((java.util.Map<?,?>)music.get(null)).isEmpty());}check("dummy recreated during ongoing Ghoul attack",late);if(multiplayer)check("two independent clients connected together",peerSeen);Screenshot.grab(mc.gameDirectory,"bugfix8-gecko-attacks.png",mc.getMainRenderTarget(),message->{});phase=5;at=ticks;if(!multiplayer)mc.getSingleplayerServer().execute(Bugfix8ClientChecks::persistence);
                }
            }
            if(phase==5&&ticks-at>20)finish(null);
            if(ticks>(multiplayer?2400:800))throw new AssertionError("QA8 timeout phase="+phase);
        }catch(Throwable failure){finish(failure);}
    }
    private static void requestEditor(NpcEntity npc){var payload=new net.minecraft.nbt.CompoundTag();payload.putUUID("Uuid",npc.getUUID());com.ksorgh.yblknpc.network.ModNetwork.sendToServer(new com.ksorgh.yblknpc.network.NpcActionPacket(npc.getId(),"reopen",payload));}
    private static void persistence(){try{for(var npc:SERVER){var tag=npc.saveWithoutId(new net.minecraft.nbt.CompoundTag());var restored=ModEntities.NPC.get().create(npc.level());restored.load(tag);if(!restored.appearance().profile.toTag().equals(npc.appearance().profile.toTag()))throw new AssertionError("Profile persistence "+npc.appearance().entityType);restored.discard();}RESULTS.add("PASS server NBT profile roundtrip all three mods");}catch(Throwable failure){serverFailure=failure;}}
    private static void check(String name,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+name);if(!pass)throw new AssertionError(name);}
    private static void checkSilent(String name,boolean pass){if(!pass)throw new AssertionError(name);}
    private static void spawn(){
        var mc=Minecraft.getInstance();var server=mc.getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().get(0);
        double x=player.getX()+256,z=player.getZ()+256;int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,(int)x,(int)z)+5;
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);player.teleportTo(x,y,z);player.getAbilities().flying=true;player.onUpdateAbilities();
        for(int i=0;i<TYPES.size();i++){
            var npc=ModEntities.NPC.get().create(level);npc.moveTo(x+i*3,y,z+3,180,0);npc.setCustomName(Component.literal("QA8/"+TYPES.get(i)));npc.setImmovable(true);npc.setNoGravity(true);npc.setInvulnerable(true);
            var appearance=new AppearanceData();appearance.model=AppearanceData.Model.ENTITY;appearance.entityType=TYPES.get(i);appearance.animations.mode=ModelAnimationData.Mode.ORIGINAL;npc.setAppearance(appearance);
            var combat=new CombatData();combat.enabled=true;combat.attackHostileMobs=false;combat.attackHostilePlayers=false;combat.attackEnemyNpcs=false;combat.retaliate=false;combat.retreatHealth=0;npc.setCombat(combat);
            var target=EntityType.HUSK.create(level);target.moveTo(npc.getX()+.8,y,npc.getZ(),0,0);target.setNoAi(true);target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);target.setHealth(100000);level.addFreshEntity(target);level.addFreshEntity(npc);SERVER.add(npc);TARGETS.add(target);IDS.add(npc.getId());npc.setTarget(target);
        }
    }
    private static void finish(Throwable failure){done=true;var mc=Minecraft.getInstance();try{if(failure!=null){failure.printStackTrace();RESULTS.add("FAIL "+failure);}RESULTS.add(failure==null?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(mc.gameDirectory.toPath().resolve("bugfix8-client-results.txt"),RESULTS);}catch(Exception e){e.printStackTrace();}if(mc.getSingleplayerServer()!=null)mc.getSingleplayerServer().execute(()->{SERVER.forEach(Entity::discard);TARGETS.forEach(Entity::discard);});mc.stop();}
    private static final class Models extends UiScreen{Models(){super(Component.literal("YBLK NPC — GeckoLib source diagnosis"),null);}@Override protected void build(){var mc=Minecraft.getInstance();for(int i=0;i<IDS.size();i++){var npc=(NpcEntity)mc.level.getEntity(IDS.get(i));int w=width/IDS.size();ui.root().add(new UiLabel(Component.literal(TYPES.get(i)))).setBounds(i*w,8,w,18);ui.root().add(new UiEntityPreview(()->npc).hideLabels()).setBounds(i*w,30,w,height-40);}}}
}
