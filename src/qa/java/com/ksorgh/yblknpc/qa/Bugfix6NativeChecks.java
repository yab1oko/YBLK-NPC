package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.editor.tabs.ModelSettingsEditor;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.client.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.renderer.GeoRenderer;
import java.nio.file.Files;
import java.util.*;

/** Verifies source model inspection, moving source bones, each locomotion state and original-controller restore. */
public final class Bugfix6NativeChecks {
    public static void init(){net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(Bugfix6NativeChecks.class);}
    private static NpcEntity serverNpc;private static LivingEntity target;private static volatile int id;
    private static int ticks,phase,at;private static boolean finished,moving;private static float previous=Float.NaN;
    private static SourceModels.Source source;private static final List<String> RESULTS=new ArrayList<>();
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){if(Boolean.getBoolean("yblk_npc.qa6native")&&serverNpc!=null&&event.phase==TickEvent.Phase.END)serverNpc.setTarget(target);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa6native")||finished||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null)return;
        try{
            ticks++;mc.options.pauseOnLostFocus=false;
            if(phase==0&&ticks>40){mc.setScreen(null);mc.getSingleplayerServer().execute(Bugfix6NativeChecks::spawn);phase=1;at=ticks;}
            var npc=mc.level.getEntity(id) instanceof NpcEntity n?n:null;
            if(phase==1&&npc!=null&&ticks-at>40){source=SourceModels.get(npc,npc.appearance());check("source geometry/texture/animation resources resolved",source!=null&&!source.animations().isEmpty());check("source registered controllers discovered",source.controllers().contains("attack_controller"));mc.setScreen(new ModelView(npc));state(npc,ModelAnimationData.State.ATTACK);phase=2;at=ticks;}
            else if(phase==2&&npc!=null){
                var renderer=(GeoRenderer<?>)mc.getEntityRenderDispatcher().getRenderer(DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),""));
                var attack=source.model().animations.get(source.model().guess(ModelAnimationData.State.ATTACK));
                for(String name:com.ksorgh.yblknpc.model.ModelDefinition.object(attack.json(),"bones").keySet()){
                    var bone=renderer.getGeoModel().getBone(name).orElse(null);if(bone!=null){float value=bone.getRotX();if(Float.isFinite(previous)&&Math.abs(previous-value)>.001)moving=true;previous=value;break;}
                }
                if(ticks-at>80){check("source mob bone actually animates",moving);state(npc,ModelAnimationData.State.IDLE);phase=3;at=ticks;}
            }else if(phase>=3&&phase<=6&&npc!=null&&ticks-at>20){
                var states=List.of(ModelAnimationData.State.IDLE,ModelAnimationData.State.WALK,ModelAnimationData.State.RUN,ModelAnimationData.State.ATTACK);
                var expected=states.get(phase-3);var controller=manager(npc).getAnimationControllers().get("yblk_state");
                check("source animation plays for "+expected,controller!=null&&controller.getCurrentRawAnimation()!=null&&controller.getCurrentRawAnimation().getAnimationStages().stream().anyMatch(stage->stage.animationName().equals(source.model().guess(expected))));
                if(phase<6)state(npc,states.get(phase-2));
                else{
                    Screenshot.grab(mc.gameDirectory,"bugfix6-native.png",mc.getMainRenderTarget(),message->{});ModelAnimationPlayer.clearPreview(npc);
                    CompoundTag payload=new CompoundTag();payload.putInt("Entity",npc.getId());payload.putUUID("Uuid",npc.getUUID());payload.put("Sections",NpcSections.writeAll(npc));
                    var editor=new NpcEditorScreen(new EditorSession(payload));mc.setScreen(editor);var data=(AppearanceData)editor.session().get(NpcSections.APPEARANCE);ModelSettingsEditor.copySource(editor,data);
                    check("editable source physics defaults copied",data.mob.enabled&&data.mob.height>2&&data.mob.eyeHeight>1&&data.mob.speed>0&&data.mob.cooldown>0);
                    mc.setScreen(new ModelView(npc));
                    mc.getSingleplayerServer().execute(()->{var value=serverNpc.appearance().copy();value.animations.mode=ModelAnimationData.Mode.ORIGINAL;serverNpc.setAppearance(value);});
                }
                phase++;at=ticks;
            }else if(phase==7&&npc!=null&&ticks-at>40){
                check("original controllers restored",manager(npc).getAnimationControllers().containsKey("attack_controller")&&!manager(npc).getAnimationControllers().containsKey("yblk_state"));
                state(npc,ModelAnimationData.State.IDLE);mc.getSingleplayerServer().execute(()->{var value=serverNpc.appearance().copy();value.animations.mode=ModelAnimationData.Mode.AUTO;serverNpc.setAppearance(value);});phase=8;at=ticks;
            }else if(phase==8&&npc!=null&&ticks-at>40){
                check("AUTO preserves responsive native idle controllers",manager(npc).getAnimationControllers().containsKey("attack_controller")&&!manager(npc).getAnimationControllers().containsKey("yblk_state"));
                mc.getSingleplayerServer().execute(()->{var value=serverNpc.appearance().copy();value.animations.overrides.add(ModelAnimationData.State.IDLE);value.animations.mappings.put(ModelAnimationData.State.IDLE,source.model().guess(ModelAnimationData.State.IDLE));serverNpc.setAppearance(value);});phase=9;at=ticks;
            }else if(phase==9&&npc!=null&&ticks-at>40){
                check("AUTO applies a manual idle override",manager(npc).getAnimationControllers().containsKey("yblk_state"));
                SourceModels.clear();check("source reload retains original controller names",SourceModels.get(npc,npc.appearance()).controllers().contains("attack_controller"));finish(true,null);
            }
            if(ticks>1000)throw new AssertionError("native test timeout phase "+phase);
        }catch(Throwable failure){finish(false,failure);}
    }
    @SuppressWarnings({"rawtypes","unchecked"})private static AnimatableManager<GeoAnimatable> manager(NpcEntity npc){var dummy=DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");GeoRenderer renderer=(GeoRenderer)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);var geo=(GeoAnimatable)dummy;return geo.getAnimatableInstanceCache().getManagerForId(renderer.getInstanceId(geo));}
    private static void state(NpcEntity npc,ModelAnimationData.State state){ModelAnimationPlayer.preview(npc,state);}
    private static void spawn(){
        var mc=Minecraft.getInstance();var level=mc.getSingleplayerServer().overworld();var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        var npc=ModEntities.NPC.get().create(level);npc.moveTo(player.getX()+5,player.getY(),player.getZ(),90,0);var appearance=new AppearanceData();appearance.model=AppearanceData.Model.ENTITY;appearance.entityType="endermanoverhaul:badlands_enderman";appearance.animations.timedAttacks=true;appearance.animations.mode=ModelAnimationData.Mode.MAPPED;npc.setAppearance(appearance);
        CombatData combat=new CombatData();combat.enabled=true;combat.attackHostileMobs=false;combat.attackEnemyNpcs=false;combat.attackHostilePlayers=false;combat.retaliate=false;combat.retreatHealth=0;npc.setCombat(combat);npc.setInvulnerable(true);npc.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
        var victim=EntityType.HUSK.create(level);victim.moveTo(npc.getX()+1.5,npc.getY(),npc.getZ(),0,0);victim.setNoAi(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);victim.setHealth(1000);level.addFreshEntity(victim);level.addFreshEntity(npc);serverNpc=npc;target=victim;id=npc.getId();npc.setTarget(victim);
    }
    private static void check(String name,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+name);if(!pass)throw new AssertionError(name);}
    private static void finish(boolean pass,Throwable failure){finished=true;var mc=Minecraft.getInstance();try{if(failure!=null){failure.printStackTrace();RESULTS.add(failure.toString());}RESULTS.add(pass?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(mc.gameDirectory.toPath().resolve("bugfix6-native-results.txt"),RESULTS);}catch(Exception exception){exception.printStackTrace();}mc.getSingleplayerServer().execute(()->{if(serverNpc!=null)serverNpc.discard();if(target!=null)target.discard();});mc.stop();}
    private static final class ModelView extends UiScreen{final NpcEntity npc;ModelView(NpcEntity npc){super(Component.literal("Native GeoEntity state mapping"),null);this.npc=npc;}@Override protected void build(){ui.root().add(new UiEntityPreview(()->npc).hideLabels()).setBounds(width/4,10,width/2,height-20);}}
}
