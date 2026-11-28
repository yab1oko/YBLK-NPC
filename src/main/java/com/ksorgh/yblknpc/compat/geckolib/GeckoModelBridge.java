package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.*;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.model.GeoModel;
import java.io.*;
import java.util.*;
import java.util.function.Supplier;

/** Original GeoModel/controller inspection plus a clock-synchronized fallback controller over source animations. */
public final class GeckoModelBridge {
    private static final DataTicket<Controls> CONTROLS = new DataTicket<>("yblk_npc_model_controls",Controls.class);
    private static final class Controls {
        final Map<String,AnimationController<GeoAnimatable>> original;
        SyncedController<GeoAnimatable> mapped;
        ModelAnimationPlayer.Selection selection;
        boolean usingMapping;
        String stateKey="";
        int idleProbe;
        int nativeSerial=Integer.MIN_VALUE;
        int fallbackSerial=Integer.MIN_VALUE;
        NativeClockController<GeoAnimatable> nativeController;
        java.util.List<GeckoProfileCapture.SavedSignal> savedSignals=java.util.List.of();
        Controls(AnimatableManager<GeoAnimatable> manager){original=new LinkedHashMap<>(manager.getAnimationControllers());}
    }
    private GeckoModelBridge(){ }

    @SuppressWarnings({"rawtypes","unchecked"})
    public static SourceModels.Source inspect(LivingEntity entity) {
        if(entity==null)return null;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if(!(renderer instanceof GeoRenderer geo))return null;
        GeoAnimatable animatable=entity instanceof GeoAnimatable a?a:(GeoAnimatable)geo.getAnimatable();
        if(animatable==null)return null;
        GeoModel model=geo.getGeoModel();
        ResourceLocation geometry=model.getModelResource(animatable,geo),texture=model.getTextureResource(animatable,geo),animations=model.getAnimationResource(animatable);
        var resources=Minecraft.getInstance().getResourceManager();
        try(var geoStream=resources.getResource(geometry).orElseThrow().open();var animStream=resources.getResource(animations).orElseThrow().open()) {
            ModelDefinition definition=ModelDefinition.source(entity.getType().toString(),ModelDefinition.json(geoStream.readAllBytes()),ModelDefinition.json(animStream.readAllBytes()));
            var manager=animatable.getAnimatableInstanceCache().getManagerForId(geo.getInstanceId(animatable));
            Controls controls=manager.getData(CONTROLS);
            return new SourceModels.Source(definition,List.copyOf(controls==null?manager.getAnimationControllers().keySet():controls.original.keySet()),geometry.toString(),texture.toString(),animations.toString());
        }catch(IOException exception){throw new IllegalArgumentException("models.error.animation_resource",exception);}
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    public static void prepare(NpcEntity npc,LivingEntity dummy,SourceModels.Source source,float partial) {
        if(!(dummy instanceof GeoAnimatable animatable)||source==null)return;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
        if(!(renderer instanceof GeoRenderer geo))return;
        AnimatableManager<GeoAnimatable> manager=animatable.getAnimatableInstanceCache().getManagerForId(geo.getInstanceId(animatable));
        Controls controls=manager.getData(CONTROLS);
        if(controls==null){controls=new Controls(manager);manager.setData(CONTROLS,controls);}
        var data = npc.appearance().animations;
        var stored = npc.appearance().profile;
        var profile = stored.matches(npc.appearance()) && stored.geometry.equals(source.geometry()) && stored.resource.equals(source.animations())
                ? stored : GeckoProfileCapture.capture(npc, npc.appearance(), source);
        controls.selection = ModelAnimationPlayer.select(npc, source.model(), profile, partial);
        var selection = controls.selection;
        var state = selection.state();
        var signal = npc.mobAttackState();
        int serial = signal.getInt("Serial");
        boolean manual = ModelAnimationPlayer.hasOverride(data, source.model(), state);
        boolean attack = !signal.isEmpty() && (state == ModelAnimationData.State.ATTACK || state == ModelAnimationData.State.RANGED);
        boolean chosen = attack && signal.getBoolean("SelectedClip");
        boolean adapter = com.ksorgh.yblknpc.api.MobMovesets.forNpc(npc) != null && signal.getString("Animation").isEmpty();
        boolean activity = !npc.activityAnimation().isEmpty() && npc.activityAnimation().equals(selection.name());
        boolean mapped = manual || activity || data.mode != ModelAnimationData.Mode.ORIGINAL && !selection.name().isEmpty();

        com.ksorgh.yblknpc.data.ModelAnimationProfile.Attack captured = null;
        if (attack && !adapter && (chosen || !manual) && data.mode != ModelAnimationData.Mode.MAPPED && profile != null
                && !profile.attacks.isEmpty() && (state == ModelAnimationData.State.ATTACK || signal.contains("Animation") && !signal.getString("Animation").isEmpty())) {
            String requested = signal.getString("Animation");
            captured = profile.attacks.stream().filter(a -> a.animation().equals(requested)).findFirst().orElse(chosen ? null : profile.attacks.get(0));
            if (chosen && !signal.getString("Trigger").isEmpty()) {
                captured = new com.ksorgh.yblknpc.data.ModelAnimationProfile.Attack(requested, signal.getString("Controller"),
                        signal.getString("Trigger"), "triggerAnim", signal.getInt("Duration"), signal.getInt("Hit"), List.of());
            } else if (chosen && captured != null && !signal.getString("Controller").equals(captured.controller())) {
                captured = null;
            }
            var clip = captured == null ? null : source.model().animations.get(captured.animation());
            if (clip != null) {
                double rate = clip.seconds() * 20 / Math.max(1, signal.getInt("Duration"));
                double age = Math.max(0, npc.level().getGameTime() - signal.getLong("Start") + partial);
                controls.selection = new ModelAnimationPlayer.Selection(state, captured.animation(), Math.min(clip.seconds(), age * rate / 20),
                        false, rate, serial);
            }
        }
        boolean useNative = captured != null && !captured.mechanism().startsWith("nameFallback")
                && controls.original.containsKey(captured.controller()) && controls.fallbackSerial != serial;
        if (useNative && controls.nativeSerial == serial && controls.nativeController != null
                && controls.nativeController.renderAttempts >= 2 && !controls.nativeController.plays(captured.animation())) {
            // A custom predicate may still veto an attack. Only evaluate this after real render passes,
            // never because an offscreen dummy spent two client ticks outside the renderer.
            controls.fallbackSerial = serial;
            useNative = false;
        }
        if (captured != null || chosen) mapped = !useNative;
        if (adapter && !manual && !activity) mapped = false;

        String key = state + ":" + selection.serial();
        if (!key.equals(controls.stateKey)) {
            controls.stateKey = key;
            controls.idleProbe = npc.tickCount;
        }
        if (data.mode == ModelAnimationData.Mode.AUTO && state == ModelAnimationData.State.IDLE && !activity && !manual) {
            boolean responding = controls.original.values().stream().anyMatch(controller -> controller.getCurrentAnimation() != null
                    && controller.getAnimationState() != AnimationController.State.STOPPED
                    && com.ksorgh.yblknpc.model.ModelClipNames.score(state, controller.getCurrentAnimation().animation().name())
                       < com.ksorgh.yblknpc.model.ModelClipNames.NO_MATCH);
            if (npc.tickCount <= controls.idleProbe + 1 || responding) mapped = false;
        }
        if (controls.nativeController != null && (!useNative || controls.nativeSerial != serial)) {
            controls.nativeController.endSwing();
            controls.nativeController = null;
            GeckoProfileCapture.restoreSignals(dummy, controls.savedSignals);
            controls.savedSignals = List.of();
        }
        if (mapped != controls.usingMapping) {
            for (String name : List.copyOf(manager.getAnimationControllers().keySet())) manager.removeController(name);
            if (mapped) {
                final Controls playback = controls;
                controls.mapped = new SyncedController<>(animatable, () -> playback.selection);
                manager.addController(controls.mapped);
            } else {
                controls.original.values().forEach(manager::addController);
            }
            controls.usingMapping = mapped;
        }
        if (mapped) controls.mapped.selectionChanged();
        if (useNative) {
            if (controls.nativeSerial != serial) {
                if (controls.nativeController != null) controls.nativeController.endSwing();
                GeckoProfileCapture.restoreSignals(dummy, controls.savedSignals);
                controls.savedSignals = GeckoProfileCapture.saveSignals(dummy, captured);
                controls.nativeSerial = serial;
                var controller = controls.original.get(captured.controller());
                if (controller instanceof NativeClockController<?> clock) {
                    controls.nativeController = (NativeClockController<GeoAnimatable>) clock;
                } else {
                    final Controls playback = controls;
                    controls.nativeController = new NativeClockController<>(animatable, controller, () -> playback.selection);
                    controls.original.put(captured.controller(), controls.nativeController);
                    manager.removeController(captured.controller());
                    manager.addController(controls.nativeController);
                }
                controls.nativeController.beginSwing();
                if (!captured.trigger().isEmpty()) controls.nativeController.tryTriggerAnimation(captured.trigger());
            }
            GeckoProfileCapture.signals(dummy, captured);
        } else if (adapter && attack && !mapped && controls.nativeSerial != serial) {
            controls.nativeSerial = serial;
            String trigger = signal.getString("Trigger");
            String controller = signal.getString("Controller");
            if (!trigger.isEmpty()) {
                if (controller.isEmpty()) manager.tryTriggerAnimation(trigger);
                else manager.tryTriggerAnimation(controller, trigger);
            }
        }
    }

    /** Keeps the registered source predicate/triggers/keyframe handlers, replacing only its attack clock. */
    private static final class NativeClockController<T extends GeoAnimatable> extends AnimationController<T> {
        private final Supplier<ModelAnimationPlayer.Selection> selection;
        private boolean synchronizedAttack;
        private int renderAttempts;
        private double lastSynchronizedTick=-1;
        @SuppressWarnings("unchecked")
        NativeClockController(T animatable,AnimationController<T> original,Supplier<ModelAnimationPlayer.Selection> selection){
            super(animatable,original.getName(),0,event->original.getStateHandler().handle(event));this.selection=selection;
            try{
                for(String name:List.of("soundKeyframeHandler","particleKeyframeHandler","customKeyframeHandler","animationSpeedModifier","overrideEasingTypeFunction","handlingTriggeredAnimations")){
                    var field=AnimationController.class.getDeclaredField(name);field.setAccessible(true);field.set(this,field.get(original));
                }
                var field=AnimationController.class.getDeclaredField("triggerableAnimations");field.setAccessible(true);
                ((Map<String,RawAnimation>)field.get(original)).forEach(this::triggerableAnim);
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Unsupported GeckoLib controller layout",failure);}
        }
        void beginSwing() {
            stopTriggeredAnimation();
            forceAnimationReset();
            synchronizedAttack = true;
            renderAttempts = 0;
        }

        void endSwing() {
            stopTriggeredAnimation();
            synchronizedAttack = false;
            shouldResetTick = true;
        }

        boolean plays(String name) {
            return getCurrentAnimation() != null && getAnimationState() != State.STOPPED
                    && getCurrentAnimation().animation().name().equals(name);
        }

        @Override protected PlayState handleAnimationState(AnimationState<T> state) {
            if (synchronizedAttack) renderAttempts++;
            return super.handleAnimationState(state);
        }

        @Override protected double adjustTick(double tick) {
            if (!synchronizedAttack || shouldResetTick) return super.adjustTick(tick);
            lastSynchronizedTick = selection.get().seconds() * 20;
            return lastSynchronizedTick;
        }
    }

    /** Uses the synchronized server attack timestamp instead of starting one-shot animations at arrival time. */
    public static final class SyncedController<T extends GeoAnimatable> extends AnimationController<T> {
        private final Supplier<ModelAnimationPlayer.Selection> selected;
        private String key="";
        public SyncedController(T animatable,Supplier<ModelAnimationPlayer.Selection> selected) {
            super(animatable,"yblk_state",0,event->{
                var selection=selected.get();
                if(selection==null||selection.name().isEmpty())return PlayState.STOP;
                var animation=RawAnimation.begin();
                if (selection.loop()) return event.setAndContinue(animation.thenLoop(selection.name()));
                if (selection.state() == ModelAnimationData.State.ATTACK || selection.state() == ModelAnimationData.State.RANGED)
                    return event.setAndContinue(animation.then(selection.name(), Animation.LoopType.PLAY_ONCE));
                return event.setAndContinue(animation.thenPlayAndHold(selection.name()));
            });
            this.selected=selected;
            setAnimationSpeedHandler(ignored->{var selection=selected.get();return selection==null?1:selection.speed();});
        }
        public void selectionChanged() {
            var selection=selected.get();if(selection==null)return;
            String next=selection.state()+":"+selection.name()+":"+(selection.loop()?0:selection.serial());
            if(!next.equals(key)){forceAnimationReset();key=next;}
        }
        @Override protected double adjustTick(double tick) {
            // Gecko only dequeues a fresh animation at transition time zero. This matters for a
            // moving NPC first drawn halfway through its cycle and a swing received mid-animation.
            if (shouldResetTick) return super.adjustTick(tick);
            var selection = selected.get();
            return selection == null ? 0 : selection.seconds() * 20;
        }
    }
}
