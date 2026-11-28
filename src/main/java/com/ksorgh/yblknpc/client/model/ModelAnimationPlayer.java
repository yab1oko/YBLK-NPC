package com.ksorgh.yblknpc.client.model;

import com.ksorgh.yblknpc.data.ModelAnimationData;
import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import com.ksorgh.yblknpc.data.ModelAnimationProfile;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelDefinition;
import java.util.*;

/** One state/timeline for both GeckoLib and the built-in renderer, driven by authoritative NPC signals. */
public final class ModelAnimationPlayer {
    public record Selection(State state,String name,double seconds,boolean loop,double speed,int serial) { }
    private static final Map<NpcEntity,Hurt> HURT=new WeakHashMap<>();
    private static final Map<NpcEntity,Stride> STRIDES=new WeakHashMap<>();
    private static final class Stride {
        double lastTick;
        double seconds;

        Stride(double tick) { lastTick = tick; }

        double advance(double tick, double rate) {
            if (tick > lastTick) {
                // Do not jump in the cycle when a previously unrendered NPC re-enters the frustum.
                seconds += Math.min(1, tick - lastTick) * rate / 20.0;
                lastTick = tick;
            }
            return seconds;
        }
    }
    private record Preview(State state,int start,int serial) { }
    private static final Map<NpcEntity,Preview> PREVIEWS=new WeakHashMap<>();
    public static void preview(NpcEntity npc,State state){if(npc!=null){var previous=PREVIEWS.get(npc);PREVIEWS.put(npc,new Preview(state,npc.tickCount,previous==null?1:previous.serial+1));}}
    public static void clearPreview(NpcEntity npc){PREVIEWS.remove(npc);}
    private static final class Hurt {int last;long start;}
    private ModelAnimationPlayer(){ }

    public static double horizontalSpeed(NpcEntity npc) {
        double displacement = Math.hypot(npc.getX() - npc.xo, npc.getZ() - npc.zo);
        return Math.max(Math.max(npc.getDeltaMovement().horizontalDistance(), displacement), npc.walkAnimation.speed() / 4.0);
    }

    public static Selection select(NpcEntity npc,ModelDefinition model,float partial) {
        return select(npc, model, npc.appearance().profile, partial);
    }

    public static Selection select(NpcEntity npc, ModelDefinition model, ModelAnimationProfile profile, float partial) {
        var data=npc.appearance().animations;var signal=npc.mobAttackState();long time=npc.level().getGameTime();
        Hurt hurt=HURT.computeIfAbsent(npc,n->new Hurt());if(npc.hurtTime>hurt.last)hurt.start=time;hurt.last=npc.hurtTime;
        double velocity=horizontalSpeed(npc);
        State state;double elapsed;int serial=signal.getInt("Serial");
        long attackAge=time-signal.getLong("Start");
        boolean attackActive = !signal.isEmpty() && attackAge >= 0 && attackAge < signal.getInt("Duration");
        boolean hurtActive = npc.hurtTime > 0 && !effective(data,model,profile,State.HURT).isEmpty();
        var preview=PREVIEWS.get(npc);
        if(preview!=null){state=preview.state;elapsed=(npc.tickCount-preview.start+partial)/20.0;serial=preview.serial;velocity=state==State.RUN?npc.appearance().mob.speed*1.5:state==State.IDLE?0:npc.appearance().mob.speed;}
        else if(npc.getHealth()<=0){state=State.DEATH;elapsed=(npc.deathTime+partial)/20.0;}
        else if(hurtActive && !(model.sourceEntity && attackActive)){state=State.HURT;elapsed=(time-hurt.start+partial)/20.0;serial=(int)hurt.start;}
        else if(attackActive){state=signal.getBoolean("Ranged")?State.RANGED:State.ATTACK;elapsed=(attackAge+partial)/20.0;}
        else if(npc.isInWater()&&velocity>0.005){state=State.SWIM;elapsed=(npc.tickCount+partial)/20.0;}
        else if(npc.appearance().mob.flying&&!npc.onGround()){state=State.FLY;elapsed=(npc.tickCount+partial)/20.0;}
        else if(velocity>0.005){state=npc.isSprinting()||velocity>npc.appearance().mob.speed*1.25?State.RUN:State.WALK;elapsed=(npc.tickCount+partial)/20.0;}
        else {state=State.IDLE;elapsed=(npc.tickCount+partial)/20.0;}
        String name=effective(data,model,profile,state);
        if (preview == null && attackActive && (state == State.ATTACK || state == State.RANGED)
                && signal.getBoolean("SelectedClip") && model.animations.containsKey(signal.getString("Animation"))) {
            name = signal.getString("Animation");
        }
        if(state==State.IDLE&&!npc.activityAnimation().isEmpty()&&model.animations.containsKey(npc.activityAnimation()))name=npc.activityAnimation();
        if(name.isEmpty()&&state!=State.DEATH&&!"-".equals(data.mappings.get(state)))name=effective(data,model,profile,State.IDLE);
        boolean loop=state==State.IDLE||state==State.WALK||state==State.RUN||state==State.SWIM||state==State.FLY;
        double rate=(state==State.WALK||state==State.RUN||state==State.SWIM||state==State.FLY)
                ?Math.max(0.05,Math.min(5,velocity/Math.max(0.01,npc.appearance().mob.speed)))*data.walkRate:1;
        var animation=model.animations.get(name);
        if(animation!=null&&(state==State.ATTACK||state==State.RANGED)&&preview==null&&signal.getInt("Duration")>0)rate=animation.seconds()*20/signal.getInt("Duration");
        if(animation!=null&&preview==null&&state==State.DEATH)rate=animation.seconds();
        if(animation!=null&&preview==null&&state==State.HURT)rate=animation.seconds()*20/Math.max(1,npc.hurtDuration);
        double seconds=elapsed*rate;
        if (preview == null && npc.appearance().model == com.ksorgh.yblknpc.data.AppearanceData.Model.ENTITY
                && (state == State.WALK || state == State.RUN)) {
            double currentTick = npc.tickCount + (double)partial;
            seconds = STRIDES.computeIfAbsent(npc, ignored -> new Stride(currentTick)).advance(currentTick, rate);
        }
        if(animation!=null)seconds=loop?seconds%animation.seconds():Math.min(seconds,animation.seconds());
        return new Selection(state,name,seconds,loop,rate,serial);
    }

    public static String mapped(ModelAnimationData data,ModelDefinition model,State state) {
        return effective(data, model, null, state);
    }

    public static String auto(ModelDefinition model, ModelAnimationProfile profile, State state) {
        if (model.sourceEntity && state == State.ATTACK && profile != null && !profile.attacks.isEmpty()) {
            String registered = profile.attacks.get(0).animation();
            if (model.animations.containsKey(registered)) return registered;
        }
        return model.guess(state);
    }

    public static boolean hasOverride(ModelAnimationData data, ModelDefinition model, State state) {
        String name = data.mappings.get(state);
        return name != null && (!model.sourceEntity || name.equals("-") || data.overrides.contains(state) || data.mode == ModelAnimationData.Mode.MAPPED)
                && (name.equals("-") || model.animations.containsKey(name));
    }

    public static String effective(ModelAnimationData data, ModelDefinition model, ModelAnimationProfile profile, State state) {
        if (!model.sourceEntity && data.mappings.containsKey(state)) {
            String saved = data.mappings.get(state);
            return model.animations.containsKey(saved) ? saved : "";
        }
        if (hasOverride(data, model, state)) {
            String selected = data.mappings.get(state);
            return selected.equals("-") ? "" : selected;
        }
        return auto(model, profile, state);
    }
}
