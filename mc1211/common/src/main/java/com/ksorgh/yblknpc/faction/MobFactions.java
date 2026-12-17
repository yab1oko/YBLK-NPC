package com.ksorgh.yblknpc.faction;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Which faction ordinary mobs (vanilla and modded) belong to, so NPCs treat them by faction relations. A mob's
 * faction is, in this order: the one set for its entity type, the first matching entity type tag (such as
 * {@code minecraft:raiders}), or the default for its kind - monsters are "hostile", everything else "neutral".
 */
public final class MobFactions {
    public static final String ENCOUNTER_FACTION = "yblk_npc:encounter_faction";
    public static final int MAX_ENTRIES = 512;

    /** Entity type id to faction id. */
    public final Map<String, String> types = new LinkedHashMap<>();
    /** Entity type tag id (without "#") to faction id, checked in order. */
    public final Map<String, String> tags = new LinkedHashMap<>();
    public String monsters = Faction.HOSTILE;
    public String others = Faction.NEUTRAL;
    /**
     * Hostile mobs go for NPCs that are not allied with them, as they go for players. Off unless switched on, so the
     * NPCs of existing worlds (traders, bankers...) are not hunted down after an update.
     */
    public boolean mobsAttackNpcs;
    /** Suppresses a source mob's own target goal when the selected NPC is allied. */
    public boolean protectAlliedNpcs;

    private final Map<EntityType<?>, String> cache = new HashMap<>();

    /** The faction of an entity that is neither a player nor an NPC. */
    public String factionOf(Entity entity, Predicate<String> exists) {
        String encounter=com.ksorgh.yblknpc.platform.EntityTags.get(entity).getString(ENCOUNTER_FACTION);
        if(!encounter.isEmpty()&&exists.test(encounter))return encounter;
        String faction = factionOf(entity.getType());
        if (!exists.test(faction)) {
            return entity instanceof Enemy ? fallback(monsters, Faction.HOSTILE, exists) : fallback(others, Faction.NEUTRAL, exists);
        }
        return faction;
    }

    public String factionOf(EntityType<?> type) {
        return cache.computeIfAbsent(type, this::resolve);
    }

    /** Whether the faction of this type was set by type or tag (not a default). */
    public boolean isMapped(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id != null && types.containsKey(id.toString())) {
            return true;
        }
        for (String tag : tags.keySet()) {
            ResourceLocation tagId = ResourceLocation.tryParse(tag);
            if (tagId != null && type.is(TagKey.create(Registries.ENTITY_TYPE, tagId))) {
                return true;
            }
        }
        return false;
    }

    private String resolve(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id != null) {
            String faction = types.get(id.toString());
            if (faction != null) {
                return faction;
            }
        }
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            ResourceLocation tagId = ResourceLocation.tryParse(entry.getKey());
            if (tagId != null && type.is(TagKey.create(Registries.ENTITY_TYPE, tagId))) {
                return entry.getValue();
            }
        }
        return type.getCategory() == MobCategory.MONSTER ? monsters : others;
    }

    private static String fallback(String wanted, String builtin, Predicate<String> exists) {
        return exists.test(wanted) ? wanted : builtin;
    }

    /** Tags changed (datapack reload) or the settings did. */
    public void clearCache() {
        cache.clear();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag typeTag = new CompoundTag();
        types.forEach(typeTag::putString);
        tag.put("Types", typeTag);
        CompoundTag tagTag = new CompoundTag();
        tags.forEach(tagTag::putString);
        tag.put("Tags", tagTag);
        tag.putString("Monsters", monsters);
        tag.putString("Others", others);
        tag.putBoolean("MobsAttackNpcs", mobsAttackNpcs);
        tag.putBoolean("ProtectAlliedNpcs", protectAlliedNpcs);
        return tag;
    }

    public void load(CompoundTag tag) {
        types.clear();
        CompoundTag typeTag = tag.getCompound("Types");
        for (String key : typeTag.getAllKeys()) {
            if (types.size() < MAX_ENTRIES && ResourceLocation.tryParse(key) != null) {
                types.put(key, NbtUtil.getString(typeTag, key, Faction.NEUTRAL, 32));
            }
        }
        tags.clear();
        CompoundTag tagTag = tag.getCompound("Tags");
        for (String key : tagTag.getAllKeys()) {
            if (tags.size() < MAX_ENTRIES && ResourceLocation.tryParse(key) != null) {
                tags.put(key, NbtUtil.getString(tagTag, key, Faction.NEUTRAL, 32));
            }
        }
        monsters = NbtUtil.getString(tag, "Monsters", Faction.HOSTILE, 32);
        others = NbtUtil.getString(tag, "Others", Faction.NEUTRAL, 32);
        mobsAttackNpcs = tag.getBoolean("MobsAttackNpcs");
        protectAlliedNpcs = tag.getBoolean("ProtectAlliedNpcs");
        clearCache();
    }
}
