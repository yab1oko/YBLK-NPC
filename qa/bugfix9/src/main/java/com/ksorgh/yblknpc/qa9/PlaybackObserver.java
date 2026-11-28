package com.ksorgh.yblknpc.qa9;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.editor.tabs.ModelSettingsEditor;
import com.ksorgh.yblknpc.client.gui.screen.ModelAnimationScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.ksorgh.yblknpc.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.renderer.GeoRenderer;
import java.util.*;
import java.util.function.*;

/** Samples the active baked animation and its bones, not just the requested RawAnimation. */
@Mod.EventBusSubscriber(modid="npcqa9",value=Dist.CLIENT)
public final class PlaybackObserver {
    private static final Map<String,NpcEntity> models=new LinkedHashMap<>();
    private static final Map<String,float[]> transforms=new HashMap<>();
    private static final Set<String> screenshots=new HashSet<>();
    private static int index,wait,ticks;
    private static boolean requested,ready,editRequested,edited,done;
    private static String latestPhase="";

    private static void open(NpcEntity npc){
        var payload=new net.minecraft.nbt.CompoundTag();payload.putUUID("Uuid",npc.getUUID());
        ModNetwork.sendToServer(new NpcActionPacket(npc.getId(),"reopen",payload));
    }
    private static void save(NpcEditorScreen editor) throws Exception{
        editor.markDirty(NpcSections.APPEARANCE);
        var save=NpcEditorScreen.class.getDeclaredMethod("save",boolean.class);save.setAccessible(true);save.invoke(editor,false);editor.onClose();
    }
    private static void createProfiles(Minecraft mc) throws Exception{
        if(PlaybackScene.role().equals("observer")){ready=true;return;}
        if(index>=PlaybackScene.MODELS.size()){ready=true;return;}
        var npc=models.get(PlaybackScene.MODELS.get(index));
        if(wait>0){wait--;return;}
        if(!requested){open(npc);requested=true;return;}
        if(mc.screen instanceof NpcEditorScreen editor){
            AppearanceData data=editor.session().get(NpcSections.APPEARANCE);ModelSettingsEditor.selected(editor,data);
            if(!data.profile.matches(data))throw new AssertionError("editor did not capture "+data.entityType);
            PlaybackScene.line("profiles.txt",data.entityType+" "+data.profile.toTag());save(editor);index++;requested=false;wait=8;
        }
    }
    @SuppressWarnings("unchecked")
    private static void override(Minecraft mc) throws Exception{
        if(edited||PlaybackScene.role().equals("observer"))return;
        if(!editRequested){open(models.get("dwarven_sphere"));editRequested=true;return;}
        if(!(mc.screen instanceof NpcEditorScreen editor))return;
        var settings=new ModelAnimationScreen(editor);mc.setScreen(settings);
        var entries=UiScreen.class.getDeclaredField("settings");entries.setAccessible(true);
        UiForm.Entry row=((List<UiForm.Entry>)entries.get(settings)).stream().filter(e->e.label().getString().equals(com.ksorgh.yblknpc.util.Lang.gui("models.state.attack").getString())).findFirst().orElseThrow();
        var dropdown=row.target().children().stream().filter(UiDropdown.class::isInstance).map(UiDropdown.class::cast).min(Comparator.comparingInt(w->Math.abs(w.getY()-row.y()))).orElseThrow();
        var options=UiDropdown.class.getDeclaredField("options");options.setAccessible(true);
        var setter=UiDropdown.class.getDeclaredField("setter");setter.setAccessible(true);
        var actualOptions=((Supplier<List<String>>)options.get(dropdown)).get();
        if(!actualOptions.containsAll(List.of("","move_forward","attack1","attack_bow")))throw new AssertionError("incomplete dropdown "+actualOptions);
        ((Consumer<String>)setter.get(dropdown)).accept("attack_bow");
        AppearanceData changed=editor.session().get(NpcSections.APPEARANCE);
        if(!"attack_bow".equals(changed.animations.mappings.get(ModelAnimationData.State.ATTACK)))throw new AssertionError("wrong dropdown: "+changed.animations.mappings);
        settings.onClose();save(editor);mc.setScreen(new Previews());edited=true;PlaybackScene.line("override-editor","attack_bow");
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void sample(Minecraft mc,NpcEntity npc,String kind,String phase){
        var dummy=DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");
        if(!(dummy instanceof GeoAnimatable animatable))throw new AssertionError("missing Geo dummy "+kind);
        GeoRenderer geo=(GeoRenderer)mc.getEntityRenderDispatcher().getRenderer(dummy);
        var manager=animatable.getAnimatableInstanceCache().getManagerForId(geo.getInstanceId(animatable));
        var source=SourceModels.get(npc,npc.appearance());
        var signal=npc.mobAttackState();int serial=signal.getInt("Serial");long elapsed=npc.level().getGameTime()-signal.getLong("Start");
        double displacement=Math.hypot(npc.getX()-npc.xo,npc.getZ()-npc.zo);
        List<String> tracks=new ArrayList<>();Set<String> movingBones=new LinkedHashSet<>();
        for(AnimationController<?> controller:manager.getAnimationControllers().values()){
            var current=controller.getCurrentAnimation();if(current==null||controller.getAnimationState()==AnimationController.State.STOPPED)continue;
            String clip=current.animation().name();tracks.add(clip);
            var definition=source.model().animations.get(clip);if(definition==null)continue;
            var javaRenderer=(GeoRenderer<?>)geo;
            for(String boneName:ModelDefinition.object(definition.json(),"bones").keySet()){
                var bone=javaRenderer.getGeoModel().getBone(boneName).orElse(null);if(bone==null)continue;
                float[] frame={bone.getRotX(),bone.getRotY(),bone.getRotZ(),bone.getPosX(),bone.getPosY(),bone.getPosZ()};
                String key=kind+"/"+phase+"/"+clip+"/"+(phase.equals("walk")?0:serial)+"/"+boneName;
                float[] prev=transforms.put(key,frame);
                if(prev!=null)for(int i=0;i<frame.length;i++)if(Math.abs(prev[i]-frame[i])>.0001f){movingBones.add(clip);break;}
            }
        }
        PlaybackScene.line("frames-"+PlaybackScene.role()+".tsv",String.join("\t",phase,kind,""+npc.level().getGameTime(),""+serial,""+elapsed,""+signal.getInt("Duration"),""+displacement,""+npc.walkAnimation.speed(),String.join(",",tracks),String.join(",",movingBones)));
    }
    @SubscribeEvent public static void clientTick(TickEvent.ClientTickEvent event){
        if(done||event.phase!=TickEvent.Phase.END||Boolean.getBoolean("yblk.qa9.relog"))return;
        var mc=Minecraft.getInstance();
        try{
            ticks++;mc.options.pauseOnLostFocus=false;
            if(mc.player==null||mc.level==null){
                if(ticks%20==0&&(mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen||mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen))
                    mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getMessage().getString().toLowerCase(Locale.ROOT).matches(".*(proceed|continue|продолжить|загрузить).*")).findFirst().ifPresent(Button::onPress);
                if(ticks%100==0)System.out.println("QA9 waiting on screen "+(mc.screen==null?"null":mc.screen.getClass().getName()));
                if(ticks>4200)throw new AssertionError("no QA world");
                return;
            }
            for(var entity:mc.level.entitiesForRendering())if(entity instanceof NpcEntity npc&&npc.getName().getString().startsWith("QA9/")){
                String[] parts=npc.getName().getString().split("/");models.put(parts[1],npc);
            }
            if(models.size()<4)return;
            String phase=models.get(PlaybackScene.MODELS.get(0)).getName().getString().split("/")[2];
            if(!ready){
                createProfiles(mc);
                if(ready){mc.setScreen(new Previews());PlaybackScene.line("ready-"+PlaybackScene.role(),"ready");}
                return;
            }
            if(!phase.equals(latestPhase)){PlaybackScene.line("client-"+PlaybackScene.role()+".txt","phase "+phase);latestPhase=phase;}
            if(phase.equals("edit"))override(mc);
            for(String kind:PlaybackScene.MODELS)sample(mc,models.get(kind),kind,phase);
            if((phase.equals("walk")||phase.equals("attack"))&&ticks%30==0&&screenshots.add(phase))
                Screenshot.grab(mc.gameDirectory,"bugfix9-"+phase+".png",mc.getMainRenderTarget(),msg->{});
            if(phase.equals("complete")){done=true;PlaybackScene.line("done-"+PlaybackScene.role(),"COMPLETE");mc.stop();}
            if(ticks>4200)throw new AssertionError("client timeout "+phase);
        }catch(Throwable failure){failure.printStackTrace();PlaybackScene.line("client-failed",PlaybackScene.CLIENT+" "+failure);done=true;mc.stop();}
    }
    private static final class Previews extends UiScreen {
        private Previews(){super(Component.literal("Dwarven Automaton release QA"),null);}
        @Override protected void build(){
            int widthPer=width/4;
            for(int i=0;i<4;i++){
                var npc=models.get(PlaybackScene.MODELS.get(i));
                ui.root().add(new UiLabel(Component.literal(PlaybackScene.MODELS.get(i)))).setBounds(i*widthPer,4,widthPer,17);
                ui.root().add(new UiEntityPreview(()->npc).hideLabels().fixed()).setBounds(i*widthPer,22,widthPer,height-25);
            }
        }
    }
}
