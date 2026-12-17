package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.config.ServerConfig;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/** Raises only the vanilla max-health ceiling; never lowers a ceiling installed by another mod. */
public final class NpcHealth {
    public static final double DEFAULT_LIMIT = 1_000_000;
    private NpcHealth() { }

    public static double limit() {
        try { return ServerConfig.MAX_NPC_HEALTH.get(); }
        catch (IllegalStateException exception) { return DEFAULT_LIMIT; }
    }

    public static void setup(FMLCommonSetupEvent event) { event.enqueueWork(() -> ensureCapacity(DEFAULT_LIMIT)); }
    public static void config(ModConfigEvent event) {
        if (event.getConfig().getSpec() == ServerConfig.SPEC) ensureCapacity(limit());
    }

    public static synchronized void ensureCapacity(double requested) {
        if (!(Attributes.MAX_HEALTH.value() instanceof RangedAttribute attribute) || attribute.getMaxValue() >= requested) return;
        ObfuscationReflectionHelper.setPrivateValue(RangedAttribute.class, attribute, requested, "maxValue");
        if (attribute.getMaxValue() < requested) throw new IllegalStateException("Could not raise Minecraft max-health ceiling");
    }
}
