package com.ksorgh.yblknpc.compat.geckolib;

import net.minecraft.nbt.CompoundTag;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import java.lang.reflect.Field;
import java.util.Map;

/** GeckoLib 4.8.4 exposes trigger registration but no public enumeration method. */
final class GeckoTriggers {
    private static final Field REGISTERED = registeredField();

    private static Field registeredField() {
        try {
            Field field = AnimationController.class.getDeclaredField("triggerableAnimations");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot inspect GeckoLib trigger registrations", error);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, RawAnimation> registered(AnimationController<?> controller) {
        try {
            return (Map<String, RawAnimation>) REGISTERED.get(controller);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Cannot read GeckoLib trigger registrations", error);
        }
    }

    static CompoundTag describe(String controller, String trigger, RawAnimation.Stage stage) {
        var tag = new CompoundTag();
        tag.putString("Controller", controller);
        tag.putString("Trigger", trigger);
        tag.putString("Animation", stage.animationName());
        tag.putBoolean("PlayOnce", stage.loopType() == Animation.LoopType.PLAY_ONCE);
        return tag;
    }
}
