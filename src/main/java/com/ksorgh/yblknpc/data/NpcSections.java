package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import com.ksorgh.yblknpc.util.Lang;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Registry of editor sections. Each section knows how to create its data object (used by the client editor),
 * how to read it from an NPC and how to apply an edited copy to an NPC on the server.
 */
public final class NpcSections {
    public static final String APPEARANCE = "appearance";
    public static final String STATS = "stats";
    public static final String INVENTORY = "inventory";
    public static final String BEHAVIOR = "behavior";
    public static final String COMBAT = "combat";
    public static final String MAGIC = "magic";
    public static final String DROPS = "drops";
    public static final String TRADING = "trading";
    public static final String DIALOGS = "dialogs";
    public static final String QUESTS = "quests";
    public static final String ROLE = "role";
    public static final String FACTION = "faction";
    public static final String SCRIPTS = "scripts";
    public static final String SPAWN = "spawn";
    /** Edited on the Behavior tab. */
    public static final String EXTRAS = "extras";
    /** Edited on the Combat tab. */
    public static final String ABILITIES = "abilities";

    /** Applies edited data; the editing player is passed for permission-sensitive parts and logging. */
    public interface Applier<T extends SectionData> {
        void apply(NpcEntity npc, T data, ServerPlayer editor);
    }

    private record Section<T extends SectionData>(Supplier<T> factory, Function<NpcEntity, T> reader, Applier<T> applier) {
        CompoundTag write(NpcEntity npc) {
            return reader.apply(npc).toTag();
        }

        void apply(NpcEntity npc, CompoundTag tag, ServerPlayer editor) {
            T data = factory.get();
            data.load(tag);
            applier.apply(npc, data, editor);
        }
    }

    private static final Map<String, Section<?>> SECTIONS = new LinkedHashMap<>();
    /** Translation keys of sections added by addons (the admin panel lists them by name). */
    private static final Map<String, String> LABELS = new HashMap<>();

    static {
        register(APPEARANCE, AppearanceData::new, NpcEntity::appearance, (npc, data, editor) -> npc.setAppearance(data));
        register(STATS, StatsData::new, StatsData::capture, (npc, data, editor) -> {
            data.apply(npc);
            if (npc.appearance().mob.enabled) {
                var appearance = npc.appearance().copy(); appearance.mob.speed = data.movementSpeed; npc.setAppearance(appearance);
            }
        });
        register(BEHAVIOR, BehaviorData::new, NpcEntity::behavior, (npc, data, editor) -> npc.setBehavior(data));
        register(FACTION, FactionData::new, NpcEntity::factionData, (npc, data, editor) -> npc.setFactionData(data));
        register(COMBAT, CombatData::new, NpcEntity::combat, (npc, data, editor) -> npc.setCombat(data));
        register(MAGIC,MagicConfigData::new,NpcEntity::magic,(npc,data,editor)->npc.setMagic(data));
        register(INVENTORY, InventoryData::new, NpcEntity::inventorySettings, (npc, data, editor) -> npc.setInventorySettings(data));
        register(DROPS, DropsData::new, NpcEntity::drops, (npc, data, editor) -> npc.setDrops(data));
        register(TRADING, TradeData::new, NpcEntity::trades, (npc, data, editor) -> npc.setTrades(data));
        register(DIALOGS, DialogLinkData::new, NpcEntity::dialog, (npc, data, editor) -> npc.setDialog(data));
        register(SCRIPTS, ScriptData::new, NpcEntity::scripts, (npc, data, editor) -> npc.setScripts(data));
        register(QUESTS, QuestLinkData::new, NpcEntity::questLink, (npc, data, editor) -> npc.setQuestLink(data));
        register(ROLE, RoleData::new, NpcEntity::roleForEditor, (npc, data, editor) -> npc.setRole(data));
        register(EXTRAS, ExtrasData::new, NpcEntity::extras, (npc, data, editor) -> npc.setExtras(data));
        register(ABILITIES, AbilitiesData::new, NpcEntity::abilities, (npc, data, editor) -> npc.setAbilities(data));
        register(SPAWN, SpawnData::new, npc -> {
            SpawnData data = npc.spawnData().copy();
            data.spawner = npc.spawner();
            return data;
        }, (npc, data, editor) -> {
            npc.setSpawner(NpcRespawns.validSpawner(npc, data.spawner));
            data.spawner = null;
            npc.setSpawnData(data);
            NpcRespawns.syncNaturalRule(npc);
        });
    }

    private NpcSections() {
    }

    public static <T extends SectionData> void register(String id, Supplier<T> factory, Function<NpcEntity, T> reader,
                                                        Applier<T> applier) {
        SECTIONS.put(id, new Section<>(factory, reader, applier));
    }

    /** An addon's section: data of its own that the NPC editor loads and saves with the NPC's other settings. */
    public static synchronized <T extends SectionData> void registerAddon(String id, String labelKey, Supplier<T> factory,
                                                                          Function<NpcEntity, T> reader, Applier<T> applier) {
        if (SECTIONS.containsKey(id) || id.indexOf(':') < 0) {
            throw new IllegalArgumentException("Addon sections need a new namespaced id: " + id);
        }
        register(id, factory, reader, applier);
        LABELS.put(id, labelKey);
    }

    public static Set<String> ids() {
        return SECTIONS.keySet();
    }

    /** The section's name, as the admin panel shows it. */
    public static Component label(String id) {
        String key = LABELS.get(id);
        return key != null ? Component.translatable(key) : Lang.gui("editor.tab." + id);
    }

    @Nullable
    public static SectionData create(String id) {
        Section<?> section = SECTIONS.get(id);
        return section != null ? section.factory().get() : null;
    }

    public static CompoundTag writeAll(NpcEntity npc) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Section<?>> entry : SECTIONS.entrySet()) {
            tag.put(entry.getKey(), entry.getValue().write(npc));
        }
        return tag;
    }

    public static boolean apply(NpcEntity npc, String id, CompoundTag tag, ServerPlayer editor) {
        Section<?> section = SECTIONS.get(id);
        if (section == null) {
            return false;
        }
        CompoundTag before=section.write(npc);
        section.apply(npc, tag, editor);
        npc.boss().edited(id,before,section.write(npc));
        return true;
    }
}
