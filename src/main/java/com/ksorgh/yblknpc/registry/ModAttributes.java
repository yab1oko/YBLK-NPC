package com.ksorgh.yblknpc.registry;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ksorgh.yblknpc.YblkNpc;

/**
 * NPC stats that have no vanilla attribute. Being real attributes, they persist in the entity's
 * "Attributes" tag, accept modifiers and work with the /attribute command like vanilla stats.
 */
public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, YblkNpc.MODID);

    /** Health restored per second. */
    public static final RegistryObject<Attribute> REGENERATION = ATTRIBUTES.register("regeneration",
            () -> new RangedAttribute("attribute.name.yblk_npc.regeneration", 0.0, 0.0, 1024.0));

    /** Aim precision of ranged attacks: 1.0 never misses, 0.0 means maximum spread. */
    public static final RegistryObject<Attribute> ACCURACY = ATTRIBUTES.register("accuracy",
            () -> new RangedAttribute("attribute.name.yblk_npc.accuracy", 0.8, 0.0, 1.0));

    private ModAttributes() {
    }
}
