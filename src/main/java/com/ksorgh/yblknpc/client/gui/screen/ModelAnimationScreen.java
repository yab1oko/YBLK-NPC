package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.editor.tabs.ModelSettingsEditor;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Per-state source animation picker, deterministic preview, timing controls; all changes remain in editor session. */
public final class ModelAnimationScreen extends UiScreen {
    private final NpcEditorScreen editor;
    private NpcEntity preview;
    private ModelAnimationData.State previewState=ModelAnimationData.State.IDLE;
    public ModelAnimationScreen(NpcEditorScreen editor){super(Lang.gui("models.mapping_title"),editor);this.editor=editor;}
    @Override protected void build(){
        int w=Math.min(width-12,620),h=height-12,x=(width-w)/2,y=6;
        UiPanel panel=ui.root().add(new UiPanel().title(title));panel.setBounds(x,y,w,h);
        panel.add(new UiButton(Lang.gui("common.done"),this::onClose)).setBounds(x+w-90,y+h-26,82,20);
        UiScrollPanel content=new UiScrollPanel();content.setBounds(x+6,panel.contentTop()+4,w-160,h-60);
        AppearanceData data=editor.session().get(NpcSections.APPEARANCE);preview=editor.modelPreview();
        if(preview!=null){preview.setAppearance(data);ModelAnimationPlayer.preview(preview,previewState);panel.add(new UiEntityPreview(()->preview).hideLabels()).setBounds(x+w-148,y+28,140,h-60);}
        // Render the 3D viewport before the controls: foreign/native entity render passes may flush shared GUI
        // buffers or change depth state. The interactive form must be drawn after that pass, inside its scissor.
        panel.add(content);
        var source=preview==null?null:SourceModels.get(preview,data);
        UiForm form=new UiForm(content,"models",content.getX()+5,content.getY()+4,content.getWidth()-16).onChange(()->editor.markDirty(NpcSections.APPEARANCE));
        if(source==null){
            form.hint(Lang.gui("models.native_hint"));
            form.integer("native_duration",0,1200,()->data.animations.nativeAttackTicks,value->data.animations.nativeAttackTicks=value);
            form.integer("native_hit",-1,1199,()->data.animations.nativeHitTick,value->data.animations.nativeHitTick=value);
            if(data.disguiseType()==net.minecraft.world.entity.EntityType.WARDEN)form.toggle("sonic_boom",()->data.animations.wardenSonicBoom,value->data.animations.wardenSonicBoom=value);
            return;
        }
        if(data.model==AppearanceData.Model.IMPORTED)form.dropdown("mode",()->List.of(ModelAnimationData.Mode.AUTO,ModelAnimationData.Mode.MAPPED),value->Lang.gui("models.mode."+value.name().toLowerCase(Locale.ROOT)),()->data.animations.mode,value->data.animations.mode=value);
        else form.choice("mode",ModelAnimationData.Mode.class,()->data.animations.mode,value->data.animations.mode=value);
        form.dropdown("preview_state",()->List.of(ModelAnimationData.State.values()),state->Lang.gui("models.state."+ModelAnimationData.key(state)),()->previewState,state->{previewState=state;ModelAnimationPlayer.preview(preview,state);});
        form.button("attack_list", () -> Minecraft.getInstance().setScreen(
                new AttackAnimationsScreen(this,editor,data,source.model())));
        com.ksorgh.yblknpc.client.gui.editor.tabs.AnimationMappingFields.add(
                form, data, source.model(), List.of(ModelAnimationData.State.values()), state -> {
                    previewState = state;
                    ModelAnimationPlayer.preview(preview, state);
                });
        form.toggle("timed",()->data.animations.timedAttacks,value->data.animations.timedAttacks=value);
        form.integer("attack_ticks",1,1200,()->data.animations.attackTicks,value->data.animations.attackTicks=value);
        form.integer("hit_tick",-1,1199,()->data.animations.hitTick,value->data.animations.hitTick=value);
        form.hint(Lang.gui("models.hit_default",data.animations.discoveredHitTick));
        form.number("walk_rate",.05,10,.05,()->data.animations.walkRate,value->data.animations.walkRate=(float)value);
        form.full(new UiButton(Lang.gui("models.autofill"),()->{ModelSettingsEditor.autoMap(data,source.model());editor.markDirty(NpcSections.APPEARANCE);rebuild();}),Theme.CONTROL_HEIGHT);
        if(!source.animations().isEmpty())form.hint(Lang.gui("models.resource",source.animations()));
        if(!source.controllers().isEmpty())form.hint(Lang.gui("models.controllers",String.join(", ",source.controllers())));
        form.hint(Lang.gui("models.defaults_hint"));
    }
    @Override public void tick(){super.tick();if(preview!=null){preview.tickCount++;preview.setAppearance(editor.session().get(NpcSections.APPEARANCE));}}
    @Override public void removed(){if(preview!=null)ModelAnimationPlayer.clearPreview(preview);super.removed();}
}
