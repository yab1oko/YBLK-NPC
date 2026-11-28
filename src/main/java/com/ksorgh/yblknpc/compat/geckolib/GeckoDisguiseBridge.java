package com.ksorgh.yblknpc.compat.geckolib;

import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;

/** Loaded exclusively after the geckolib ModList check. Keeps the original entity's controller registrar/cache. */
public final class GeckoDisguiseBridge {
    private GeckoDisguiseBridge() { }

    public static boolean isGeo(LivingEntity entity) {
        return entity instanceof GeoEntity || entity instanceof GeoAnimatable;
    }

    /**
     * The dummy is not a tracked world entity, so GeoEntity.triggerAnim's network packet would address the wrong
     * entity ID. YBLK synchronizes the trigger on the NPC and invokes the original manager on each client instead.
     * Controller/trigger names must come from a verified moveset adapter, never guessed from animation filenames.
     */
    public static void trigger(LivingEntity entity, String controller, String animation) {
        if (entity instanceof GeoAnimatable animatable && !animation.isEmpty()) {
            animatable.getAnimatableInstanceCache().getManagerForId(entity.getId())
                    .tryTriggerAnimation(controller.isEmpty() ? null : controller, animation);
        }
    }
}
