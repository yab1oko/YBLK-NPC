package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.gui.screen.ModelAnimationScreen;
import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.*;

/** Appearance subpanels share the existing UiForm/theme/preview framework. */
public final class ModelSettingsEditor {
    private ModelSettingsEditor(){ }
    public static void selected(NpcEditorScreen editor,AppearanceData data){
        data.profile.clear();
        data.animations.attacks.clear();
        data.animations.mappings.clear();data.animations.overrides.clear();data.animations.timedAttacks=false;data.animations.mode=ModelAnimationData.Mode.AUTO;
        data.animations.hitTick=-1;data.animations.attackTicks=20;data.animations.discoveredHitTick=10;data.animations.walkRate=1;
        data.animations.nativeHitTick=-1;data.animations.nativeAttackTicks=0;data.animations.wardenSonicBoom=false;
        if(data.model==AppearanceData.Model.ENTITY)copySource(editor,data);
        else if(data.model==AppearanceData.Model.IMPORTED)copyImported(editor,data);
        else data.mob.enabled=false;
    }
    public static void copySource(NpcEditorScreen editor,AppearanceData data){
        var preview=editor.modelPreview();var type=data.disguiseType();if(preview==null||type==null)return;
        var entity=com.ksorgh.yblknpc.client.render.DisguiseRenderer.dummyFor(preview,type,data.entityNbt);if(entity==null)return;
        var mob=data.mob;mob.enabled=true;mob.width=entity.getBbWidth();mob.height=entity.getBbHeight();mob.eyeHeight=entity.getEyeHeight();
        mob.flying=entity instanceof FlyingMob||entity instanceof net.minecraft.world.entity.animal.FlyingAnimal
                ||entity instanceof Mob m&&m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
        mob.aquatic=entity instanceof net.minecraft.world.entity.animal.WaterAnimal
                ||entity instanceof Mob m&&m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
        mob.swimming=true;
        var speed=entity.getAttribute(mob.flying?Attributes.FLYING_SPEED:Attributes.MOVEMENT_SPEED);mob.speed=speed==null?0.25:speed.getValue();
        var attackSpeed=entity.getAttribute(Attributes.ATTACK_SPEED);mob.cooldown=attackSpeed==null?20:Math.max(1,(int)Math.round(20/Math.max(0.1,attackSpeed.getValue())));
        // Vanilla MeleeAttackGoal's public dimensions are the editable baseline. Private mod AI reach/cooldowns
        // are not exposed by GeckoLib and cannot be inferred from animation geometry.
        mob.reach=Math.max(0.5,Math.sqrt(4*mob.width*mob.width+0.6)-0.3);
        copySpeed(editor,data);
        var source=SourceModels.get(preview,data);if(source!=null){
            autoMap(data,source.model());
            if(com.ksorgh.yblknpc.compat.CompatHooks.isLoaded(com.ksorgh.yblknpc.compat.CompatHooks.GECKOLIB)) {
                var profile=com.ksorgh.yblknpc.compat.geckolib.GeckoProfileCapture.capture(preview,data,source);
                if(profile!=null){data.profile.load(profile.toTag());data.animations.timedAttacks=false;mob.cooldown=Math.max(mob.cooldown,profile.attacks.stream().mapToInt(com.ksorgh.yblknpc.data.ModelAnimationProfile.Attack::duration).max().orElse(20));}
            }
        }
    }
    public static void copyImported(NpcEditorScreen editor,AppearanceData data){
        var pack=ClientModels.pack(data.importedModel);if(pack==null)return;var meta=pack.model().meta;var mob=data.mob;
        mob.enabled=true;mob.width=0.6F;mob.height=1.8F;
        if(meta.has("hitbox")&&meta.get("hitbox").isJsonArray()&&meta.getAsJsonArray("hitbox").size()>=2){mob.width=(float)Math.max(.05,Math.min(32,meta.getAsJsonArray("hitbox").get(0).getAsDouble()));mob.height=(float)Math.max(.05,Math.min(32,meta.getAsJsonArray("hitbox").get(1).getAsDouble()));}
        mob.eyeHeight=(float)ModelDefinition.number(meta,"eye_height",mob.height*.85);mob.speed=ModelDefinition.number(meta,"movement_speed",.25);
        mob.reach=ModelDefinition.number(meta,"attack_reach",2);mob.cooldown=(int)ModelDefinition.number(meta,"attack_cooldown",20);
        mob.flying=meta.has("flying")&&meta.get("flying").getAsBoolean();mob.swimming=!meta.has("swimming")||meta.get("swimming").getAsBoolean();mob.aquatic=meta.has("aquatic")&&meta.get("aquatic").getAsBoolean();
        autoMap(data,pack.model());copySpeed(editor,data);
    }
    private static void copySpeed(NpcEditorScreen editor,AppearanceData data){
        StatsData stats=editor.session().get(NpcSections.STATS);stats.movementSpeed=data.mob.speed;
        BehaviorData behavior=editor.session().get(NpcSections.BEHAVIOR);behavior.canSwim=data.mob.swimming;
        editor.markDirty(NpcSections.APPEARANCE);editor.markDirty(NpcSections.STATS);editor.markDirty(NpcSections.BEHAVIOR);
    }
    public static void autoMap(AppearanceData data,ModelDefinition definition){
        data.animations.mappings.clear();data.animations.overrides.clear();
        data.animations.attacks.entries.clear();
        data.animations.attacks.importedAuto.clear();
        if (!definition.sourceEntity) definition.animations.keySet().stream()
                .filter(n -> com.ksorgh.yblknpc.model.ModelClipNames.score(ModelAnimationData.State.ATTACK,n) < com.ksorgh.yblknpc.model.ModelClipNames.NO_MATCH)
                .limit(512).forEach(data.animations.attacks.importedAuto::add);
        for(var state:ModelAnimationData.State.values()){String guess=definition.guess(state);if(!guess.isEmpty())data.animations.mappings.put(state,guess);if(ModelDefinition.object(definition.meta,"animations").has(ModelAnimationData.key(state)))data.animations.overrides.add(state);}
        timing(data,definition);
    }
    public static void timing(AppearanceData data,ModelDefinition definition){
        String attack=ModelAnimationPlayer.effective(data.animations,definition,data.profile,ModelAnimationData.State.ATTACK);
        var animation=definition.animations.get(attack);
        if(animation!=null){data.animations.timedAttacks=true;data.animations.attackTicks=Math.max(1,Math.min(1200,(int)Math.ceil(animation.seconds()*20)));data.animations.discoveredHitTick=Math.min(data.animations.attackTicks-1,Math.max(0,(int)Math.round(animation.hitSeconds()*20)));}
    }
    public static void imported(NpcEditorScreen editor,UiForm form,AppearanceData data){
        form.section(Lang.gui("models.imported"));
        form.dropdown("imported_id",ClientModels::ids,id->Component.literal(ClientModels.name(id)),()->data.importedModel,id->{data.importedModel=id;selected(editor,data);editor.rebuildTab();})
                .popupWidth(Math.max(220,form.width()));
        form.full(new UiButton(Lang.gui("models.reload"),()->{ClientModels.reloadAll();editor.rebuildTab();}),Theme.CONTROL_HEIGHT);
        form.hint(Lang.gui("models.folder"));
        var pack=ClientModels.pack(data.importedModel);
        if(pack==null&&!data.importedModel.isEmpty())form.hint(Lang.gui("models.missing",data.importedModel)).color(Theme.WARNING);
        if(pack!=null&&pack.model().textures.size()>1)form.dropdown("imported_texture",()->pack.model().textures.keySet().stream().sorted().toList(),Component::literal,
                ()->data.texture.isEmpty()?pack.model().textureName():data.texture,value->data.texture=value);
        ClientModels.errors().entrySet().stream().limit(8).forEach(entry->form.hint(Lang.gui("models.invalid",entry.getKey(),Lang.gui(entry.getValue()))).color(Theme.DANGER));
    }
    public static void controls(NpcEditorScreen editor,UiContainer content,UiForm form,AppearanceData data){
        var preview=editor.modelPreview();var source=preview==null?null:SourceModels.get(preview,data);
        form.section(Lang.gui("models.animations"));
        form.full(new UiButton(Lang.gui("models.configure"),()->Minecraft.getInstance().setScreen(new ModelAnimationScreen(editor))),Theme.CONTROL_HEIGHT)
                .setEnabled(data.model==AppearanceData.Model.ENTITY||source!=null&&!source.model().animations.isEmpty());
        form.full(new UiButton(Lang.gui("models.copy_defaults"),()->{if(data.model==AppearanceData.Model.IMPORTED)copyImported(editor,data);else copySource(editor,data);editor.rebuildTab();}),Theme.CONTROL_HEIGHT);
        UiForm physical=new UiForm(content,"models",form.x(),form.y(),form.width()).onChange(()->{editor.markDirty(NpcSections.APPEARANCE);});
        if (data.model == AppearanceData.Model.ENTITY && source != null) {
            physical.button("attack_list", () -> Minecraft.getInstance().setScreen(
                    new com.ksorgh.yblknpc.client.gui.screen.AttackAnimationsScreen(editor,editor,data,source.model())));
            AnimationMappingFields.add(physical, data, source.model(), ModelAnimationData.PRIMARY_STATES, state -> { });
            var diagnostics = new UiForm(content, "models", physical.x(), physical.y(), physical.width());
            diagnostics.toggle("animation_debug", () -> com.ksorgh.yblknpc.client.debug.GeoAnimationHud.enabled,
                    enabled -> com.ksorgh.yblknpc.client.debug.GeoAnimationHud.enabled = enabled);
            physical.gap(diagnostics.y() - physical.y());
        }
        physical.toggle("physical",()->data.mob.enabled,value->{data.mob.enabled=value;editor.rebuildTab();});
        if(data.mob.enabled){
            physical.number("width",.05,32,.05,()->data.mob.width,value->data.mob.width=(float)value);
            physical.number("height",.05,32,.05,()->data.mob.height,value->data.mob.height=(float)value);
            physical.number("eye",.01,32,.05,()->data.mob.eyeHeight,value->data.mob.eyeHeight=(float)value);
            physical.number("speed",0,4,.01,()->data.mob.speed,value->{data.mob.speed=value;copySpeed(editor,data);});
            physical.number("reach",.1,64,.1,()->data.mob.reach,value->data.mob.reach=value);
            physical.integer("cooldown",1,1200,()->data.mob.cooldown,value->data.mob.cooldown=value);
            physical.toggle("flying",()->data.mob.flying,value->data.mob.flying=value);
            physical.toggle("swimming",()->data.mob.swimming,value->{data.mob.swimming=value;copySpeed(editor,data);});
            physical.toggle("aquatic",()->data.mob.aquatic,value->data.mob.aquatic=value);
        }
        form.gap(physical.y()-form.y());
    }
}
