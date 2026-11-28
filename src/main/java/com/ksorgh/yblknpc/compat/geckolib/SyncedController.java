package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.client.model.ModelAnimationPlayer;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import java.util.function.Supplier;

final class SyncedController<T extends GeoAnimatable> extends AnimationController<T> {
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
