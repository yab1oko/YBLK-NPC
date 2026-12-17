package com.ksorgh.yblknpc.registry;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import com.ksorgh.yblknpc.YblkNpc;

/**
 * NPC stats that have no vanilla attribute. Being real attributes, they persist in the entity's
 * "Attributes" tag, accept modifiers and work with the /attribute command like vanilla stats.
 */
public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, YblkNpc.MODID);

    /** Health restored per second. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<Attribute, Attribute> REGENERATION = ATTRIBUTES.register("regeneration",
            () -> new RangedAttribute("attribute.name.yblk_npc.regeneration", 0.0, 0.0, 1024.0));

    /** Aim precision of ranged attacks: 1.0 never misses, 0.0 means maximum spread. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<Attribute, Attribute> ACCURACY = ATTRIBUTES.register("accuracy",
            () -> new RangedAttribute("attribute.name.yblk_npc.accuracy", 0.8, 0.0, 1.0));

    private ModAttributes() {
    }
}
