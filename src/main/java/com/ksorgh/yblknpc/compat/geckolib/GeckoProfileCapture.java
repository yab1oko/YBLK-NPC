package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.*;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import java.lang.reflect.*;
import java.util.*;

/** Bounded visual probing of a fresh, untracked CLIENT entity. Never executes foreign server AI. */
public final class GeckoProfileCapture {
    private static final Map<String,ModelAnimationProfile> CACHE=new HashMap<>();
    private static final Set<String> FAILED=new HashSet<>();
    private static final Field MODEL=field("lastModel"), RAW=field("currentRawAnimation");
    private record Slot(String owner,String name,EntityDataAccessor<Object> key,Object original) { }
    public record SavedSignal(EntityDataAccessor<Object> key,Object value) { }
    private GeckoProfileCapture(){ }
    private static Field field(String name){try{var f=AnimationController.class.getDeclaredField(name);f.setAccessible(true);return f;}catch(ReflectiveOperationException failure){throw new IllegalStateException("Unsupported GeckoLib controller layout: "+name,failure);}}
    public static void clear(){CACHE.clear();FAILED.clear();}

    @SuppressWarnings({"rawtypes","unchecked"})
    public static ModelAnimationProfile capture(NpcEntity npc,AppearanceData appearance,SourceModels.Source source){
        String key=appearance.entityType+"|"+appearance.entityNbt+"|"+source.geometry()+"|"+source.animations();
        if(CACHE.containsKey(key))return CACHE.get(key);if(FAILED.contains(key))return null;
        var type=appearance.disguiseType();if(type==null)return null;
        LivingEntity probe=null;
        try{
            if(!(type.create(npc.level()) instanceof LivingEntity created)||!(created instanceof GeoAnimatable animatable))return null;
            probe=created;
            if(!appearance.entityNbt.isBlank()){var tag=probe.saveWithoutId(new CompoundTag());tag.merge(TagParser.parseTag(appearance.entityNbt));probe.load(tag);}
            probe.setOnGround(true);probe.setHealth(probe.getMaxHealth());probe.tickCount=200;
            settle(probe);
            if(probe instanceof Mob mob){mob.setNoAi(false);mob.setAggressive(true);mob.setTarget(npc.visualCombatTarget());}
            var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(probe);if(!(renderer instanceof GeoRenderer geo))return null;
            GeoModel model=geo.getGeoModel();model.getBakedModel(net.minecraft.resources.ResourceLocation.tryParse(source.geometry()));
            AnimatableManager<GeoAnimatable> manager=animatable.getAnimatableInstanceCache().getManagerForId(geo.getInstanceId(animatable));
            var result=new ModelAnimationProfile();result.type=appearance.entityType;result.variant=appearance.entityNbt;result.geometry=source.geometry();result.texture=source.texture();result.resource=source.animations();
            result.controllers.addAll(manager.getAnimationControllers().keySet());result.animations.addAll(source.model().animations.keySet());result.physical=GeckoSourcePhysics.capture(probe).toTag();
            var slots=slots(probe);
            var controllers=manager.getAnimationControllers();
            for(var controller:controllers.values()){
                MODEL.set(controller,model);
                var triggers=GeckoTriggers.registered(controller);
                for(var trigger:triggers.entrySet())for(var stage:trigger.getValue().getAnimationStages()){
                    if(result.triggers.size()<128)result.triggers.add(GeckoTriggers.describe(controller.getName(),trigger.getKey(),stage));
                    if(attackName(stage.animationName()))add(result,source,stage.animationName(),controller.getName(),trigger.getKey(),"triggerAnim",List.of(),probe);
                }
            }
            // Real original predicates: ordinary swing first, then source-specific synced attack state.
            probe.swinging=true;probe.attackAnim=.5F;probe.oAttackAnim=.4F;probe.swingTime=2;
            discover(probe,animatable,controllers,slots,List.of(),result,source,"swing");
            probe.swinging=false;probe.attackAnim=0;probe.oAttackAnim=0;probe.swingTime=0;
            var relevant=slots.stream().filter(s->s.name.toLowerCase(Locale.ROOT).matches(".*(attack|anim|swing|combat).*")).limit(8).toList();
            int budget=4096;
            for(int i=0;i<relevant.size()&&budget>0;i++){
                var first=relevant.get(i);for(Object a:values(first,source)){
                    restore(probe,slots);probe.getEntityData().set(first.key,a);budget--;
                    discover(probe,animatable,controllers,slots,List.of(first),result,source,"syncedData");
                }
            }
            // Two-field guards are common (animation enum + countdown). Search only if single-field probes failed.
            if(result.attacks.isEmpty())outer:for(int i=0;i<relevant.size();i++)for(int j=i+1;j<relevant.size();j++){
                var first=relevant.get(i);var second=relevant.get(j);
                for(Object a:values(first,source))for(Object b:values(second,source)){
                    if(--budget<0)break outer;restore(probe,slots);probe.getEntityData().set(first.key,a);probe.getEntityData().set(second.key,b);
                    discover(probe,animatable,controllers,slots,List.of(first,second),result,source,"syncedData");
                    if(!result.attacks.isEmpty())break outer;
                }
            }
            restore(probe,slots);
            for(String animation:source.model().animations.keySet())if(attackName(animation))add(result,source,animation,"","","nameFallback",List.of(),probe);
            result.orderAttacks();
            GeckoAnimationDiagnostics.profile(probe, result);
            CACHE.put(key,result);return result;
        }catch(Exception failure){FAILED.add(key);LogUtils.getLogger().warn("Cannot capture original Geo animation profile for {}",appearance.entityType,failure);return null;}
        finally{if(probe!=null)probe.discard();}
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static void discover(LivingEntity probe,GeoAnimatable animatable,Map<String,AnimationController<GeoAnimatable>> controllers,List<Slot> all,List<Slot> changed,ModelAnimationProfile result,SourceModels.Source source,String mechanism) throws IllegalAccessException {
        List<ModelAnimationProfile.Signal> signals=new ArrayList<>();
        for(var slot:changed)signals.add(new ModelAnimationProfile.Signal(slot.owner,slot.name,tag(probe.getEntityData().get(slot.key))));
        for(var controller:controllers.values()){
            RAW.set(controller,null);controller.forceAnimationReset();
            var state=new software.bernie.geckolib.core.animation.AnimationState(animatable,0,0,0,false).withController(controller);
            state.setData(software.bernie.geckolib.constant.DataTickets.ENTITY,probe);
            state.setData(software.bernie.geckolib.constant.DataTickets.ENTITY_MODEL_DATA,new software.bernie.geckolib.model.data.EntityModelData(false,false,0,0));
            try{
                var play=controller.getStateHandler().handle(state);
                if(play==PlayState.CONTINUE&&controller.getCurrentRawAnimation()!=null)for(var stage:controller.getCurrentRawAnimation().getAnimationStages())if(attackName(stage.animationName()))add(result,source,stage.animationName(),controller.getName(),"",mechanism,signals,probe);
            }catch(RuntimeException failure){
                // Some predicates require additional renderer data. Their resource names remain eligible for fallback.
                if(Boolean.getBoolean("yblk_npc.animationDiagnostics"))LogUtils.getLogger().debug("Geo predicate probe {} needs renderer context: {}",controller.getName(),failure.toString());
            }
        }
        // Predicates may consume countdown values. Each next probe starts from the original snapshot.
        restore(probe,all);
    }

    private static void add(ModelAnimationProfile result,SourceModels.Source source,String animation,String controller,String trigger,String mechanism,List<ModelAnimationProfile.Signal> signals,LivingEntity probe){
        var definition=source.model().animations.get(animation);if(definition==null||result.attacks.size()>=512||result.attacks.stream().anyMatch(a->a.animation().equals(animation)))return;
        int duration=Math.max(1,Math.min(1200,(int)Math.ceil(definition.seconds()*20)));
        var timing=GeckoSourceTiming.inspect(probe,duration);
        int hit=timing.hit()>=0?timing.hit():Math.max(0,Math.min(duration-1,(int)Math.round(definition.hitSeconds()*20)));
        if(timing.duration()>0)duration=timing.duration();
        hit=Math.min(duration-1,hit);
        result.attacks.add(new ModelAnimationProfile.Attack(animation,controller,trigger,mechanism+"/"+timing.evidence(),duration,hit,signals));
    }
    public static boolean attackName(String name){return GeckoProfileNames.attack(name);}

    /** Server-only spawn countdowns otherwise never finish on an untracked client disguise. */
    public static void settle(LivingEntity entity){try{for(var slot:slots(entity))if(slot.name.toLowerCase(Locale.ROOT).matches(".*spawn.*(timer|tick|time).*")){if(slot.original instanceof Integer)entity.getEntityData().set(slot.key,0);else if(slot.original instanceof Byte)entity.getEntityData().set(slot.key,(byte)0);}}catch(IllegalAccessException failure){LogUtils.getLogger().debug("Cannot settle source spawn state: {}",failure.toString());}}

    @SuppressWarnings("unchecked")
    private static List<Slot> slots(LivingEntity entity) throws IllegalAccessException {
        List<Slot> result=new ArrayList<>();
        for(Class<?> c=entity.getClass();c!=null&&!c.getName().startsWith("net.minecraft.");c=c.getSuperclass())for(Field f:c.getDeclaredFields())if(Modifier.isStatic(f.getModifiers())&&EntityDataAccessor.class.isAssignableFrom(f.getType())){
            f.setAccessible(true);var key=(EntityDataAccessor<Object>)f.get(null);Object value=entity.getEntityData().get(key);if(value instanceof Boolean||value instanceof Integer||value instanceof Byte||value instanceof String)result.add(new Slot(c.getName(),f.getName(),key,value));
        }
        return result;
    }
    private static List<Object> values(Slot slot,SourceModels.Source source){
        List<Object> values=new ArrayList<>();if(slot.original instanceof Boolean)values.add(true);
        else if(slot.original instanceof Integer)for(int i=0;i<=40;i++)values.add(i);
        else if(slot.original instanceof Byte)for(int i=0;i<=16;i++)values.add((byte)i);
        else if(slot.original instanceof String){values.addAll(source.model().animations.keySet());values.add("attack");}
        return values;
    }
    private static Tag tag(Object value){if(value instanceof Boolean b)return ByteTag.valueOf(b);if(value instanceof Byte b)return ByteTag.valueOf(b);if(value instanceof Integer i)return IntTag.valueOf(i);return StringTag.valueOf(value.toString());}
    private static void restore(LivingEntity entity,List<Slot> slots){for(var slot:slots)entity.getEntityData().set(slot.key,slot.original);}

    /** Replays only accessors actually declared by this dummy, with the same serializer/value type. */
    @SuppressWarnings("unchecked")
    public static List<SavedSignal> saveSignals(LivingEntity dummy,ModelAnimationProfile.Attack attack){
        List<SavedSignal> result=new ArrayList<>();
        try{for(var slot:slots(dummy))if(attack.signals().stream().anyMatch(s->s.owner().equals(slot.owner)&&s.field().equals(slot.name)))result.add(new SavedSignal(slot.key,dummy.getEntityData().get(slot.key)));}
        catch(IllegalAccessException failure){LogUtils.getLogger().debug("Cannot snapshot source visual state: {}",failure.toString());}
        return result;
    }
    public static void restoreSignals(LivingEntity dummy,List<SavedSignal> saved){for(var signal:saved)dummy.getEntityData().set(signal.key,signal.value);}

    /** Replays only accessors actually declared by this dummy, with the same serializer/value type. */
    @SuppressWarnings("unchecked")
    public static void signals(LivingEntity dummy,ModelAnimationProfile.Attack attack){
        for(var signal:attack.signals())try{
            for(Class<?> c=dummy.getClass();c!=null&&!c.getName().startsWith("net.minecraft.");c=c.getSuperclass())if(c.getName().equals(signal.owner())){
                var f=c.getDeclaredField(signal.field());if(!Modifier.isStatic(f.getModifiers())||!EntityDataAccessor.class.isAssignableFrom(f.getType()))continue;f.setAccessible(true);var key=(EntityDataAccessor<Object>)f.get(null);var old=dummy.getEntityData().get(key);Object value=null;
                if(old instanceof Boolean&&signal.value() instanceof NumericTag n)value=n.getAsByte()!=0;
                else if(old instanceof Integer&&signal.value() instanceof NumericTag n)value=n.getAsInt();
                else if(old instanceof Byte&&signal.value() instanceof NumericTag n)value=n.getAsByte();
                else if(old instanceof String&&signal.value() instanceof StringTag s)value=s.getAsString();
                if(value!=null)dummy.getEntityData().set(key,value);
            }
        }catch(ReflectiveOperationException failure){LogUtils.getLogger().debug("Source animation signal unavailable after mod update: {}.{}",signal.owner(),signal.field());}
    }
}
