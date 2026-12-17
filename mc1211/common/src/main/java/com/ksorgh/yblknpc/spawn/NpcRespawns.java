package com.ksorgh.yblknpc.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Dead and absent NPCs ({@code data/yblk_npc_respawns.dat}): a snapshot taken when they died (or left at the wrong
 * time of day), where and when they return, where they died and where their corpse lies. NPCs with respawn switched
 * on come back by themselves (entries wait while their spot is not loaded); the others stay listed until an operator
 * brings them back or forgets them with the debug wand. Also keeps the automatic spawn rule of NPCs with natural
 * spawning switched on.
 */
public final class NpcRespawns extends SavedData {
    private static final String DATA_NAME = "yblk_npc_respawns";
    private static final int MAX_ENTRIES = 4096;
    /** Dead NPCs that do not come back by themselves are kept up to this many (the oldest are forgotten first). */
    private static final int MAX_DEAD = 1024;
    /** Entity state that must not come back with the NPC. */
    private static final List<String> TRANSIENT_KEYS = List.of("Motion", "FallDistance", "Fire", "Air", "HurtTime",
            "HurtByTimestamp", "DeathTime", "Brain", "ActiveEffects", "AbsorptionAmount", "Passengers", "Leash");
    public static final String AUTO_PREFIX = "auto_";

    private static final class Entry {
        UUID npc;
        /** Where and how it comes back. */
        ResourceKey<Level> dimension;
        Vec3 pos;
        float yaw;
        /** Comes back by itself at {@link #due}; otherwise it waits for an operator. */
        boolean auto = true;
        long due;
        /** Waits for this time of day as well (an NPC that left at dawn comes back at night). */
        SpawnData.Time when = SpawnData.Time.ANY;
        /** Game time it died or left. */
        long gone;
        /** Where it died; null if it did not die but left. */
        @Nullable
        ResourceKey<Level> deathDimension;
        Vec3 deathPos = Vec3.ZERO;
        @Nullable
        UUID corpse;
        Vec3 corpsePos = Vec3.ZERO;
        CompoundTag data;

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Dimension", dimension.location().toString());
            tag.putDouble("X", pos.x);
            tag.putDouble("Y", pos.y);
            tag.putDouble("Z", pos.z);
            tag.putFloat("Yaw", yaw);
            tag.putBoolean("Auto", auto);
            tag.putLong("Due", due);
            NbtUtil.putEnum(tag, "When", when);
            tag.putLong("Gone", gone);
            if (deathDimension != null) {
                tag.putString("DeathDimension", deathDimension.location().toString());
                putVec(tag, "Death", deathPos);
            }
            if (corpse != null) {
                tag.putUUID("Corpse", corpse);
                putVec(tag, "CorpseAt", corpsePos);
            }
            tag.put("Data", data);
            return tag;
        }

        @Nullable
        static Entry load(CompoundTag tag) {
            ResourceKey<Level> dimension = dimension(tag.getString("Dimension"));
            CompoundTag data = tag.getCompound("Data");
            if (dimension == null || !data.hasUUID("UUID")) {
                return null;
            }
            Entry entry = new Entry();
            entry.npc = data.getUUID("UUID");
            entry.dimension = dimension;
            entry.pos = new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
            entry.yaw = tag.getFloat("Yaw");
            // Entries of version 1.0 all came back by themselves.
            entry.auto = !tag.contains("Auto") || tag.getBoolean("Auto");
            entry.due = tag.getLong("Due");
            entry.when = NbtUtil.getEnum(tag, "When", SpawnData.Time.ANY);
            entry.gone = tag.contains("Gone") ? tag.getLong("Gone") : entry.due;
            entry.deathDimension = dimension(tag.getString("DeathDimension"));
            entry.deathPos = getVec(tag, "Death");
            entry.corpse = tag.hasUUID("Corpse") ? tag.getUUID("Corpse") : null;
            entry.corpsePos = getVec(tag, "CorpseAt");
            entry.data = data;
            return entry;
        }

        boolean dead() {
            return deathDimension != null;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public static NpcRespawns get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(NpcRespawns::new, (tag, registries) -> NpcRespawns.load(tag),null), DATA_NAME);
    }

    private static NpcRespawns load(CompoundTag tag) {
        NpcRespawns respawns = new NpcRespawns();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Entries", MAX_ENTRIES)) {
            Entry loaded = Entry.load(entry);
            if (loaded != null) {
                respawns.entries.add(loaded);
            }
        }
        return respawns;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach(entry -> list.add(entry.save()));
        tag.put("Entries", list);
        return tag;
    }

    public int pending() {
        return entries.size();
    }

    // ---- scheduling --------------------------------------------------------------------------------------------

    /** The NPC as it should come back: same identity and setup, without momentary state. */
    public static CompoundTag snapshot(NpcEntity npc) {
        CompoundTag tag = npc.saveWithoutId(new CompoundTag());
        TRANSIENT_KEYS.forEach(tag::remove);
        tag.getCompound(NpcEntity.TAG_NPC).remove("PathState");
        tag.getCompound(NpcEntity.TAG_NPC).remove("Ranged");
        // This is a private respawn snapshot, not template or permanent NPC state.
        if (npc.spawnData().respawnAt == SpawnData.RespawnAt.DEATH_POINT
                && com.ksorgh.yblknpc.role.ShipOrders.aboard(npc)) {
            var ship=npc.getVehicle();
            tag.putUUID("RespawnShip",ship.getUUID());
            tag.putBoolean("RespawnHelm",ship.getControllingPassenger()==npc);
        }
        npc.boss().resetSnapshot(tag);
        return tag;
    }

    /**
     * Called when a dead NPC is removed from the world, with the snapshot taken as it died. It comes back by itself if
     * respawn is on (and its limit not used up); otherwise it is only listed for the debug wand.
     */
    public static void onDied(NpcEntity npc, CompoundTag snapshot, Vec3 deathPos, @Nullable UUID corpse, Vec3 corpsePos) {
        SpawnData spawn = npc.spawnData();
        // Spawner blocks and natural spawning replace their own NPCs.
        if (npc.spawner() != null || !npc.spawnRule().isEmpty() || !(npc.level() instanceof ServerLevel level)) {
            return;
        }
        boolean auto = spawn.respawn && (spawn.respawnLimit <= 0 || npc.respawnsUsed() < spawn.respawnLimit);
        if (auto) {
            snapshot.getCompound(NpcEntity.TAG_NPC).putInt(NpcEntity.TAG_RESPAWNS_USED, npc.respawnsUsed() + 1);
        }
        Vec3 pos = deathPos;
        float yaw = npc.getYRot();
        if (spawn.respawnAt == SpawnData.RespawnAt.SPAWN_POINT) {
            BlockPos point = spawn.spawnPoint != null ? spawn.spawnPoint : npc.behavior().home;
            if (point != null) {
                pos = Vec3.atBottomCenterOf(point);
                yaw = spawn.spawnPoint != null ? spawn.spawnYaw : npc.behavior().homeYaw;
            }
        }
        // At least a few seconds, so the dying entity (same UUID) is gone before the new one appears.
        Entry entry = schedule(level, snapshot, pos, yaw, Math.max(3, spawn.respawnDelay) * 20L, SpawnData.Time.ANY, auto);
        if (entry != null) {
            entry.deathDimension = level.dimension();
            entry.deathPos = deathPos;
            entry.corpse = corpse;
            entry.corpsePos = corpsePos;
        }
    }

    /** An NPC that left because of the time of day comes back when the time is right again. */
    public static void onLeftForTime(NpcEntity npc, SpawnData.Time when) {
        if (npc.level() instanceof ServerLevel level && npc.spawnData().respawn) {
            schedule(level, snapshot(npc), npc.position(), npc.getYRot(), 60L, when, true);
        }
    }

    /** The corpse of a listed NPC is gone (looted, despawned or removed). */
    public static void onCorpseGone(MinecraftServer server, UUID npc, UUID corpse) {
        NpcRespawns respawns = get(server);
        for (Entry entry : respawns.entries) {
            if (entry.npc.equals(npc) && corpse.equals(entry.corpse)) {
                entry.corpse = null;
                respawns.setDirty();
            }
        }
    }

    @Nullable
    private static Entry schedule(ServerLevel level, CompoundTag data, Vec3 pos, float yaw, long delayTicks, SpawnData.Time when,
                                  boolean auto) {
        if (!data.hasUUID("UUID")) {
            return null;
        }
        NpcRespawns respawns = get(level.getServer());
        UUID id = data.getUUID("UUID");
        respawns.entries.removeIf(entry -> entry.npc.equals(id));
        if (!auto && respawns.entries.stream().filter(entry -> !entry.auto).count() >= MAX_DEAD) {
            respawns.removeOldestWaiting();
        }
        if (respawns.entries.size() >= MAX_ENTRIES && !respawns.removeOldestWaiting()) {
            return null;
        }
        long now = level.getServer().overworld().getGameTime();
        Entry entry = new Entry();
        entry.npc = id;
        entry.dimension = level.dimension();
        entry.pos = pos;
        entry.yaw = yaw;
        entry.auto = auto;
        entry.due = now + delayTicks;
        entry.when = when;
        entry.gone = now;
        entry.data = data;
        respawns.entries.add(entry);
        respawns.setDirty();
        return entry;
    }

    /** Forgets the dead NPC that has waited longest for an operator; false if there is none. */
    private boolean removeOldestWaiting() {
        Entry oldest = null;
        for (Entry entry : entries) {
            if (!entry.auto && (oldest == null || entry.gone < oldest.gone)) {
                oldest = entry;
            }
        }
        return oldest != null && entries.remove(oldest);
    }

    public static void onServerTick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 20L != 0L) {
            return;
        }
        NpcRespawns respawns = get(server);
        boolean changed = false;
        for (Iterator<Entry> it = respawns.entries.iterator(); it.hasNext(); ) {
            Entry entry = it.next();
            if (!entry.auto || entry.due > now) {
                continue;
            }
            ServerLevel level = server.getLevel(entry.dimension);
            if (level == null) {
                // The dimension is gone for good (a removed mod or datapack).
                it.remove();
                changed = true;
                continue;
            }
            if ((ship(level,entry)==null && !level.isLoaded(BlockPos.containing(entry.pos))) || !timeFits(level, entry.when)) {
                continue;
            }
            Result result = spawn(level, entry);
            if (result != Result.WAIT) {
                it.remove();
                changed = true;
            }
        }
        if (changed) {
            respawns.setDirty();
        }
    }

    /** WAIT keeps the entry for later; ALIVE means the NPC is already back. */
    private enum Result { SPAWNED, ALIVE, FAILED, WAIT }

    private static Entity ship(ServerLevel level, Entry entry) {
        if(!entry.data.hasUUID("RespawnShip"))return null;
        Entity hull=level.getEntity(entry.data.getUUID("RespawnShip"));
        return hull!=null && hull.isAlive()?hull:null;
    }

    private static Result spawn(ServerLevel level, Entry entry) {
        Entity existing = level.getEntity(entry.npc);
        if (existing != null) {
            // Its dying body (same UUID) may still be there.
            return existing.isAlive() ? Result.ALIVE : Result.WAIT;
        }
        NpcEntity npc = ModEntities.NPC.get().create(level);
        if (npc == null) {
            return Result.FAILED;
        }
        npc.load(entry.data);
        npc.moveTo(entry.pos.x, entry.pos.y, entry.pos.z, entry.yaw, 0.0F);
        npc.setYHeadRot(entry.yaw);
        npc.setYBodyRot(entry.yaw);
        npc.setHealth(npc.getMaxHealth());
        npc.resetLifetime();
        Entity hull=ship(level,entry);
        if(hull!=null)npc.moveTo(hull.getX(),hull.getY()+1,hull.getZ(),hull.getYRot(),0);
        if(!level.addFreshEntity(npc))return Result.WAIT;
        if(hull!=null && !com.ksorgh.yblknpc.role.ShipOrders.restoreSeat(npc,hull,entry.data.getBoolean("RespawnHelm"))) {
            npc.discard();
            return Result.WAIT;
        }
        return Result.SPAWNED;
    }

    private static boolean timeFits(ServerLevel level, SpawnData.Time when) {
        return when == SpawnData.Time.ANY || (when == SpawnData.Time.DAY) == level.isDay();
    }

    // ---- the debug wand ----------------------------------------------------------------------------------------

    /** The listed NPCs for the debug wand, at most {@code limit}. */
    public static ListTag describe(MinecraftServer server, int limit) {
        NpcRespawns respawns = get(server);
        long now = server.overworld().getGameTime();
        ListTag list = new ListTag();
        for (Entry entry : respawns.entries) {
            if (list.size() >= limit) {
                break;
            }
            CompoundTag npc = entry.data.getCompound(NpcEntity.TAG_NPC);
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Uuid", entry.npc);
            tag.putString("Name", name(entry.data));
            tag.putString("Faction", npc.getCompound("Faction").getString("Faction"));
            tag.putString("Role", npc.getCompound("Role").getString("Type"));
            tag.putString("Template", npc.getString("Template"));
            tag.putString("Dimension", entry.dimension.location().toString());
            putVec(tag, "", entry.pos);
            tag.putLong("RespawnIn", entry.auto ? Math.max(0L, entry.due - now) : -1L);
            tag.putString("When", entry.when == SpawnData.Time.ANY ? "" : entry.when.name().toLowerCase(java.util.Locale.ROOT));
            tag.putLong("GoneFor", Math.max(0L, now - entry.gone));
            if (entry.deathDimension != null) {
                tag.putString("DeathDimension", entry.deathDimension.location().toString());
                putVec(tag, "Death", entry.deathPos);
            }
            Location corpse = corpseLocation(server, entry);
            if (corpse != null) {
                tag.putString("CorpseDimension", corpse.level().dimension().location().toString());
                putVec(tag, "Corpse", corpse.pos());
            }
            list.add(tag);
        }
        return list;
    }

    public record Location(ServerLevel level, Vec3 pos) {
    }

    @Nullable
    public static Location corpseLocation(MinecraftServer server, UUID npc) {
        Entry entry = get(server).find(npc);
        return entry != null ? corpseLocation(server, entry) : null;
    }

    /** Where the corpse is now if it is loaded, else where it fell. */
    @Nullable
    private static Location corpseLocation(MinecraftServer server, Entry entry) {
        ServerLevel level = entry.corpse != null && entry.deathDimension != null ? server.getLevel(entry.deathDimension) : null;
        if (level == null) {
            return null;
        }
        Entity corpse = level.getEntity(entry.corpse);
        return new Location(level, corpse != null ? corpse.position() : entry.corpsePos);
    }

    @Nullable
    public static Location deathLocation(MinecraftServer server, UUID npc) {
        Entry entry = get(server).find(npc);
        if (entry == null) {
            return null;
        }
        ServerLevel level = server.getLevel(entry.dead() ? entry.deathDimension : entry.dimension);
        return level != null ? new Location(level, entry.dead() ? entry.deathPos : entry.pos) : null;
    }

    /** Brings the listed NPCs back right away (loading their spot if needed); returns how many came back. */
    public static int respawnNow(MinecraftServer server, Collection<UUID> ids) {
        NpcRespawns respawns = get(server);
        int count = 0;
        for (UUID id : ids) {
            Entry entry = respawns.find(id);
            ServerLevel level = entry != null ? server.getLevel(entry.dimension) : null;
            if (level == null) {
                continue;
            }
            level.getChunkAt(BlockPos.containing(entry.pos));
            Result result = spawn(level, entry);
            if (result != Result.WAIT) {
                respawns.entries.remove(entry);
                respawns.setDirty();
            }
            if (result == Result.SPAWNED) {
                count++;
            }
        }
        return count;
    }

    /** Removes the listed NPCs for good; returns how many there were. */
    public static int forget(MinecraftServer server, Collection<UUID> ids) {
        NpcRespawns respawns = get(server);
        int before = respawns.entries.size();
        respawns.entries.removeIf(entry -> ids.contains(entry.npc));
        if (respawns.entries.size() != before) {
            respawns.setDirty();
        }
        return before - respawns.entries.size();
    }

    @Nullable
    private Entry find(UUID npc) {
        for (Entry entry : entries) {
            if (entry.npc.equals(npc)) {
                return entry;
            }
        }
        return null;
    }

    private static String name(CompoundTag data) {
        String json = data.getString("CustomName");
        if (!json.isEmpty()) {
            try {
                Component name = Component.Serializer.fromJson(json, com.ksorgh.yblknpc.platform.RegistryLookup.provider());
                if (name != null) {
                    return name.getString();
                }
            } catch (RuntimeException ignored) {
                // A broken name shows as the entity type below.
            }
        }
        return ModEntities.NPC.get().getDescription().getString();
    }

    @Nullable
    private static ResourceKey<Level> dimension(String id) {
        ResourceLocation location = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return location != null ? ResourceKey.create(Registries.DIMENSION, location) : null;
    }

    private static void putVec(CompoundTag tag, String prefix, Vec3 pos) {
        tag.putDouble(prefix + "X", pos.x);
        tag.putDouble(prefix + "Y", pos.y);
        tag.putDouble(prefix + "Z", pos.z);
    }

    private static Vec3 getVec(CompoundTag tag, String prefix) {
        return new Vec3(tag.getDouble(prefix + "X"), tag.getDouble(prefix + "Y"), tag.getDouble(prefix + "Z"));
    }

    // ---- natural spawning of one NPC ---------------------------------------------------------------------------

    public static String autoId(NpcEntity npc) {
        return AUTO_PREFIX + npc.getUUID().toString().substring(0, 8);
    }

    /**
     * Keeps the NPC's automatic spawn rule in step with its "natural spawning" settings: a template made from the
     * NPC (without natural spawning of its own, so copies don't multiply the rule) and a rule using it.
     */
    public static void syncNaturalRule(NpcEntity npc) {
        MinecraftServer server = npc.getServer();
        if (server == null) {
            return;
        }
        String id = autoId(npc);
        SpawnRules rules = SpawnRules.get(server);
        NpcTemplates templates = NpcTemplates.get(server);
        SpawnData spawn = npc.spawnData();
        rules.rules().removeIf(rule -> rule.id.equals(id));
        if (!spawn.natural || npc.isTransient()) {
            templates.remove(id);
            rules.setDirty();
            return;
        }
        CompoundTag data = NpcTemplates.capture(npc);
        CompoundTag npcData = data.getCompound(NpcEntity.TAG_NPC);
        CompoundTag spawnTag = npcData.getCompound(NpcEntity.TAG_SPAWN);
        spawnTag.putBoolean("Natural", false);
        spawnTag.putBoolean("Respawn", false);
        npcData.put(NpcEntity.TAG_SPAWN, spawnTag);
        String name = npc.getName().getString();
        templates.put(id, name, "auto", npc.blockPosition(), data);

        SpawnRules.Rule rule = new SpawnRules.Rule();
        rule.id = id;
        rule.name = name;
        rule.template = id;
        rule.biomes.addAll(spawn.biomes);
        rule.dimensions.addAll(spawn.dimensions);
        rule.time = switch (spawn.time) {
            case ANY -> SpawnRules.Time.ANY;
            case DAY -> SpawnRules.Time.DAY;
            case NIGHT -> SpawnRules.Time.NIGHT;
        };
        rule.minLight = spawn.minLight;
        rule.maxLight = spawn.maxLight;
        rule.chance = spawn.chance;
        rule.maxNearby = spawn.maxCount;
        rule.minDistance = spawn.minDistance;
        rule.maxDistance = spawn.maxDistance;
        if (rules.rules().size() < SpawnRules.MAX_RULES) {
            rules.rules().add(rule);
        }
        rules.setDirty();
    }

    /** A spawner position the NPC may be linked to: a spawner block must be there. */
    @Nullable
    public static BlockPos validSpawner(NpcEntity npc, @Nullable BlockPos pos) {
        if (pos == null || !npc.level().isLoaded(pos)) {
            return pos != null && pos.equals(npc.spawner()) ? pos : null;
        }
        return npc.level().getBlockEntity(pos) instanceof NpcSpawnerBlockEntity ? pos : null;
    }
}
