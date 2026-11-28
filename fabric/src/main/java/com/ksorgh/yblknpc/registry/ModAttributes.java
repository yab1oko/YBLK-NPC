package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import java.util.function.Supplier;

public final class ModAttributes {
    public static final Supplier<Attribute> REGENERATION = register("regeneration", new RangedAttribute("attribute.name.yblk_npc.regeneration", 0.0, 0.0, 1024.0));
    public static final Supplier<Attribute> ACCURACY = register("accuracy", new RangedAttribute("attribute.name.yblk_npc.accuracy", 0.8, 0.0, 1.0));

    private static Supplier<Attribute> register(String path, Attribute attribute) {
        Registry.register(BuiltInRegistries.ATTRIBUTE, YblkNpc.id(path), attribute);
        return () -> attribute;
    }
}
