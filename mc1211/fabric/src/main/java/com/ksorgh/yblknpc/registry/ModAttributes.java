package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.core.Holder;

public final class ModAttributes {
    public static final Holder<Attribute> REGENERATION = register("regeneration", new RangedAttribute("attribute.name.yblk_npc.regeneration", 0.0, 0.0, 1024.0));
    public static final Holder<Attribute> ACCURACY = register("accuracy", new RangedAttribute("attribute.name.yblk_npc.accuracy", 0.8, 0.0, 1.0));

    private static Holder<Attribute> register(String path, Attribute attribute) {
        return Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, YblkNpc.id(path), attribute);
    }
}
