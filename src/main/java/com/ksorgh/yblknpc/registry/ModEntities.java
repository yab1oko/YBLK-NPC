package com.ksorgh.yblknpc.registry;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.CorpseEntity;
import com.ksorgh.yblknpc.entity.NpcEntity;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, YblkNpc.MODID);

    // MISC keeps NPCs out of the natural mob caps, like villagers.
    public static final RegistryObject<EntityType<NpcEntity>> NPC = ENTITY_TYPES.register("npc",
            () -> EntityType.Builder.<NpcEntity>of((type,level)->net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")?com.ksorgh.yblknpc.compat.irons.IronsBridge.create(type,level):new NpcEntity(type,level), MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(YblkNpc.id("npc").toString()));
    public static final RegistryObject<EntityType<CorpseEntity>> CORPSE = ENTITY_TYPES.register("corpse",
            () -> EntityType.Builder.<CorpseEntity>of(CorpseEntity::new, MobCategory.MISC)
                    .sized(1.4F, 0.5F)
                    .clientTrackingRange(8)
                    .build(YblkNpc.id("corpse").toString()));

    private ModEntities() {
    }

    public static final RegistryObject<EntityType<com.ksorgh.yblknpc.ai.combat.NpcMagicBolt>> MAGIC_BOLT = ENTITY_TYPES.register("magic_bolt",
            () -> EntityType.Builder.<com.ksorgh.yblknpc.ai.combat.NpcMagicBolt>of(com.ksorgh.yblknpc.ai.combat.NpcMagicBolt::new,MobCategory.MISC).sized(.25F,.25F).clientTrackingRange(4).updateInterval(10).build("yblk_npc:magic_bolt"));
    public static final RegistryObject<EntityType<com.ksorgh.yblknpc.ai.combat.NpcHealingPotion>> HEALING_POTION = ENTITY_TYPES.register("healing_potion",
            () -> EntityType.Builder.<com.ksorgh.yblknpc.ai.combat.NpcHealingPotion>of(com.ksorgh.yblknpc.ai.combat.NpcHealingPotion::new,MobCategory.MISC).sized(.25F,.25F).clientTrackingRange(4).updateInterval(10).build("yblk_npc:healing_potion"));

    public static void onAttributeCreation(EntityAttributeCreationEvent event) {
        var builder=NpcEntity.createAttributes();
        if(net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks"))com.ksorgh.yblknpc.compat.irons.IronsBridge.attributes(builder);
        event.put(NPC.get(),builder.build());
    }
}
