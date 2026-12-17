package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.config.ServerConfig;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/** Raises only the vanilla max-health ceiling; never lowers a ceiling installed by another mod. */
public final class NpcHealth {
    public static final double DEFAULT_LIMIT = 1_000_000;
    private NpcHealth() { }

    public static double limit() {
        try { return ServerConfig.MAX_NPC_HEALTH.get(); }
        catch (IllegalStateException exception) { return DEFAULT_LIMIT; }
    }

    public static synchronized void ensureCapacity(double requested) {
        if (!(Attributes.MAX_HEALTH.value() instanceof RangedAttribute attribute) || attribute.getMaxValue() >= requested) return;
        ((com.ksorgh.yblknpc.fabric.mixin.HealthRangeAccessor)attribute).yblkNpcSetMax(requested);
    }
}
