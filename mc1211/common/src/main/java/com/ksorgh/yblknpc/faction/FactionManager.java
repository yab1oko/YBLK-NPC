package com.ksorgh.yblknpc.faction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.network.NbtTransfer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All factions of a world, stored in {@code <world>/data/yblk_npc_factions.dat} and mirrored to every client. */
public final class FactionManager extends SavedData {
    public static final String CHANNEL_SYNC = "factions";
    private static final String DATA_NAME = "yblk_npc_factions";

    private final Map<String, Faction> factions = new LinkedHashMap<>();
    private final ReputationRules rules = new ReputationRules();
    public ReputationRules rules() { return rules; }

    private final MobFactions mobs = new MobFactions();
    @Nullable
    private MinecraftServer server;

    private FactionManager() {
        addBuiltins();
    }

    public static FactionManager get(MinecraftServer server) {
        FactionManager manager = server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(FactionManager::new, (tag, registries) -> FactionManager.load(tag),null), DATA_NAME);
        manager.server = server;
        return manager;
    }

    private static FactionManager load(CompoundTag tag) {
        FactionManager manager = new FactionManager();
        manager.rules.load(tag.getCompound("ReputationRules"));
        manager.factions.clear();
        manager.readList(tag.getList("Factions", Tag.TAG_COMPOUND));
        manager.addBuiltins();
        manager.mobs.load(tag.getCompound("Mobs"));
        return manager;
    }

    private void readList(ListTag list) {
        for (int i = 0; i < list.size(); i++) {
            Faction faction = Faction.load(list.getCompound(i));
            if (faction != null) {
                factions.put(faction.id(), faction);
            }
        }
    }

    private void addBuiltins() {
        addBuiltin(Faction.NEUTRAL, 0xAAAAAA, 0, null);
        addBuiltin(Faction.HOSTILE, 0xE5534B, -1000, Faction.FRIENDLY);
        addBuiltin(Faction.FRIENDLY, 0x3FB950, 200, Faction.HOSTILE);
    }

    private void addBuiltin(String id, int color, int defaultReputation, @Nullable String enemy) {
        if (factions.containsKey(id)) {
            factions.get(id).builtin = true;
            return;
        }
        Faction faction = new Faction(id, Faction.defaultName(id), color);
        faction.builtin = true;
        faction.defaultReputation = defaultReputation;
        if (enemy != null) {
            faction.setRelation(enemy, Relation.ENEMY);
        }
        factions.put(id, faction);
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        tag.put("ReputationRules", rules.save());
        tag.put("Factions", list());
        tag.put("Mobs", mobs.save());
        return tag;
    }

    /** Factions of ordinary mobs. */
    public MobFactions mobs() {
        return mobs;
    }

    public void importBundle(CompoundTag tag){
        CompoundTag merged=mobs.save().merge(tag.getCompound("Mobs"));
        if(merged.getCompound("Types").size()>MobFactions.MAX_ENTRIES||merged.getCompound("Tags").size()>MobFactions.MAX_ENTRIES)throw new IllegalArgumentException("Entity assignment limit exceeded");
        if(tag.contains("ReputationRules",10))rules.load(tag.getCompound("ReputationRules"));
        readList(tag.getList("Factions",Tag.TAG_COMPOUND));addBuiltins();
        if(tag.contains("Mobs"))mobs.load(merged);
        mobs.types.entrySet().removeIf(e->!factions.containsKey(e.getValue()));mobs.tags.entrySet().removeIf(e->!factions.containsKey(e.getValue()));changed();
    }

    /** The faction of a mob (neither player nor NPC). */
    public String mobFaction(Entity entity) {
        return mobs.factionOf(entity, factions::containsKey);
    }

    /** Applies the mob faction settings edited in the faction manager screen. */
    public void updateMobs(CompoundTag edited) {
        mobs.load(edited);
        changed();
    }

    private ListTag list() {
        ListTag list = new ListTag();
        for (Faction faction : factions.values()) {
            list.add(faction.save());
        }
        return list;
    }

    @Nullable
    public Faction get(String id) {
        return factions.get(id);
    }

    public Faction getOrNeutral(String id) {
        Faction faction = factions.get(id);
        return faction != null ? faction : factions.get(Faction.NEUTRAL);
    }

    public Collection<Faction> all() {
        return Collections.unmodifiableCollection(factions.values());
    }

    public List<String> ids() {
        return new ArrayList<>(factions.keySet());
    }

    public Relation relation(String a, String b) {
        Faction faction = factions.get(a);
        return faction != null ? faction.relationTo(b) : (a.equals(b) ? Relation.ALLY : Relation.NEUTRAL);
    }

    /** Creates a faction; null if the name is empty or a faction with this id exists. */
    @Nullable
    public Faction create(String name, int color) {
        String id = Faction.idFromName(name);
        if (id.isEmpty() || factions.containsKey(id)) {
            return null;
        }
        Faction faction = new Faction(id, name.trim(), color);
        factions.put(id, faction);
        changed();
        return faction;
    }

    public boolean delete(String id) {
        Faction faction = factions.get(id);
        if (faction == null || faction.builtin) {
            return false;
        }
        factions.remove(id);
        for (Faction other : factions.values()) {
            other.removeRelation(id);
        }
        changed();
        return true;
    }

    /** Relations are kept symmetric: what A thinks of B, B thinks of A. */
    public void setRelation(String a, String b, Relation relation) {
        Faction first = factions.get(a);
        Faction second = factions.get(b);
        if (first == null || second == null || a.equals(b)) {
            return;
        }
        first.setRelation(b, relation);
        second.setRelation(a, relation);
        changed();
    }

    /** Applies an edited faction from the faction manager screen. */
    public void update(String id, CompoundTag edited) {
        Faction faction = factions.get(id);
        if (faction == null) {
            return;
        }
        faction.loadSettings(edited);
        // Keep relations symmetric after an edit of one side.
        for (Faction other : factions.values()) {
            if (!other.id().equals(id)) {
                Relation relation = faction.relationTo(other.id());
                other.setRelation(id, relation);
                faction.setRelation(other.id(), relation);
            }
        }
        changed();
    }

    public void changed() {
        setDirty();
        mobs.clearCache();
        if (server != null) {
            CompoundTag tag = syncTag();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, tag);
                ReputationBonuses.refresh(player);
            }
        }
    }

    public void sendTo(ServerPlayer player) {
        NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, syncTag());
    }

    private CompoundTag syncTag() {
        CompoundTag tag = new CompoundTag();
        tag.put("ReputationRules", rules.save());
        tag.put("Factions", list());
        tag.put("Mobs", mobs.save());
        return tag;
    }
}
