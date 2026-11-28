package com.ksorgh.yblknpc.attackqa;

import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.gui.editor.EditorSession;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.AttackAnimationsScreen;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.nio.file.Files;
import java.util.*;

@Mod.EventBusSubscriber(modid="npcattackqa",value=Dist.CLIENT)
public final class AttackWatcher {
    private static final String ROLE=System.getProperty("npcattackqa.role");
    private static final Set<Integer> observed=new HashSet<>();
    private static final Map<String,float[]> bones=new HashMap<>();
    private static boolean done;
    private static NpcEntity npc;

    @SubscribeEvent @SuppressWarnings({"rawtypes","unchecked"})
    public static void tick(TickEvent.ClientTickEvent event) {
        if(done||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        try{
            if(Files.exists(AttackScene.DIR.resolve("complete"))){AttackScene.line("done-"+ROLE,"done");mc.stop();done=true;return;}
            if(mc.level==null||mc.player==null)return;
            if(npc==null){
                var idFile=AttackScene.DIR.resolve("npc-id");
                if(!Files.exists(idFile))return;
                String id=Files.readString(idFile).strip();
                for(var e:mc.level.entitiesForRendering())if(e instanceof NpcEntity n && n.getUUID().toString().equals(id))npc=n;
                if(npc==null)return;
                if("editor".equals(ROLE))editorCheck(mc);
                mc.setScreen(new Preview());AttackScene.line("ready-"+ROLE,"ready");return;
            }
            var signal=npc.mobAttackState();int serial=signal.getInt("Serial");String clip=signal.getString("Animation");
            if(clip.isEmpty()||observed.contains(serial)||npc.level().getGameTime()-signal.getLong("Start")>=signal.getInt("Duration"))return;
            var dummy=DisguiseRenderer.dummyFor(npc,npc.appearance().disguiseType(),"");
            var geo=(GeoRenderer<?>)mc.getEntityRenderDispatcher().getRenderer(dummy);
            var raw=(GeoRenderer)geo;var entity=(GeoAnimatable)dummy;
            var manager=entity.getAnimatableInstanceCache().getManagerForId(raw.getInstanceId(entity));
            var source=SourceModels.get(npc,npc.appearance());var definition=source.model().animations.get(clip);
            for(AnimationController<?> ctl:manager.getAnimationControllers().values()){
                var current=ctl.getCurrentAnimation();
                if(current==null||ctl.getAnimationState()==AnimationController.State.STOPPED||!clip.equals(current.animation().name()))continue;
                for(var name:ModelDefinition.object(definition.json(),"bones").keySet()){
                    var bone=geo.getGeoModel().getBone(name).orElse(null);if(bone==null)continue;
                    float[] pose={bone.getRotX(),bone.getRotY(),bone.getRotZ(),bone.getPosX(),bone.getPosY(),bone.getPosZ(),bone.getScaleX(),bone.getScaleY(),bone.getScaleZ()};
                    var last=bones.put(serial+":"+name,pose);if(last==null)continue;
                    for(int i=0;i<pose.length;i++)if(Math.abs(last[i]-pose[i])>.0001f){
                        observed.add(serial);AttackScene.line(ROLE+".tsv",serial+"\t"+clip+"\t"+ctl.getName()+"\t"+name);return;
                    }
                }
            }
        }catch(Throwable t){t.printStackTrace();AttackScene.line("failed",ROLE+" "+t);done=true;mc.stop();}
    }
    private static void editorCheck(Minecraft minecraft) {
        var payload = new net.minecraft.nbt.CompoundTag();
        payload.putUUID("Uuid",npc.getUUID());
        payload.putInt("Entity",npc.getId());
        var sections = new net.minecraft.nbt.CompoundTag();
        sections.put(NpcSections.APPEARANCE,npc.appearance().toTag());
        payload.put("Sections",sections);
        var session = new EditorSession(payload);
        AppearanceData appearance = session.get(NpcSections.APPEARANCE);
        var model = SourceModels.get(npc,appearance).model();
        var screen = new AttackAnimationsScreen(null,new NpcEditorScreen(session),appearance,model);
        minecraft.setScreen(screen);
        var entries = appearance.animations.attacks.entries;
        for(int i=0;i<6;i++) press(screen,"common.add");
        if(entries.stream().map(e->e.clip).distinct().count()!=6)throw new AssertionError("Editor add");
        var last=entries.get(5);
        press(screen,"attack_list.up");
        if(entries.get(4)!=last)throw new AssertionError("Editor move up");
        press(screen,"attack_list.down");
        if(entries.get(5)!=last)throw new AssertionError("Editor move down");
        press(screen,"common.remove");
        if(entries.size()!=5 || entries.contains(last))throw new AssertionError("Editor remove");
        press(screen,"common.add");
        if(!session.isDirty(NpcSections.APPEARANCE) || entries.size()!=6)throw new AssertionError("Editor save");
        AttackScene.line("editor-ui","PASS");
    }

    private static void press(AttackAnimationsScreen screen,String key) {
        String label=Lang.gui(key).getString();
        var pending=new ArrayDeque<UiContainer>();
        pending.add(screen.ui().root());
        while(!pending.isEmpty())for(var child:pending.remove().children()){
            if(child instanceof UiContainer container)pending.add(container);
            if(child instanceof UiButton button && label.equals(button.label().getString())
                    && button.mouseClicked(button.getX()+2,button.getY()+2,0))return;
        }
        throw new AssertionError("Missing button "+key);
    }

    private static final class Preview extends UiScreen {
        Preview(){super(Component.literal("Attack playback QA"),null);}
        @Override protected void build(){ui.root().add(new UiEntityPreview(()->npc).hideLabels().fixed()).setBounds(12,12,width-24,height-24);}
    }
}
