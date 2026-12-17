package com.ksorgh.yblknpc.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Spawn &amp; Respawn" tab: what happens when the NPC dies (respawn after a delay, where, how often), when it
 * leaves the world by itself, where its spawn point is, natural spawning of copies of it, the spawner block it
 * belongs to, and the lootable corpse it leaves.
 */
public final class SpawnData implements SectionData {
    public enum RespawnAt { SPAWN_POINT, DEATH_POINT }

    public enum Despawn { NEVER, NO_PLAYERS, LIFETIME, DAY, NIGHT }

    public enum Time { ANY, DAY, NIGHT }

    /** Who may open the corpse: whoever killed the NPC, anyone, or players friendly with the NPC's faction. */
    public enum CorpseAccess { KILLER, ANYONE, FACTION }

    /** Whether the drops go into the corpse or fall on the ground beside it as usual. */
    public enum CorpseItems { CORPSE, GROUND }

    /** What becomes of the corpse's contents when its time is up. */
    public enum CorpseLeftovers { DROP, DELETE }

    public boolean respawn = true;
    /** Seconds after death. */
    public int respawnDelay = 60;
    public RespawnAt respawnAt = RespawnAt.SPAWN_POINT;
    /** How many times the NPC comes back; 0 = always. */
    public int respawnLimit;

    public Despawn despawn = Despawn.NEVER;
    /** Blocks: no player this close for a while removes the NPC (NO_PLAYERS). */
    public int despawnRange = 128;
    /** Seconds the NPC exists (LIFETIME). */
    public int lifetime = 600;

    /** Where the NPC respawns; null uses its home. */
    @Nullable
    public BlockPos spawnPoint;
    public float spawnYaw;

    /** Copies of this NPC appear by themselves under these conditions. */
    public boolean natural;
    public final List<String> biomes = new ArrayList<>();
    public final List<String> dimensions = new ArrayList<>();
    public Time time = Time.ANY;
    public int minLight;
    public int maxLight = 15;
    public int maxCount = 2;
    public double chance = 10;
    public int minDistance = 24;
    public int maxDistance = 48;

    /** A lootable corpse stays where the NPC died. */
    public boolean corpse;
    /** Seconds the corpse stays; 0 = until it is emptied. */
    public int corpseDespawn = 300;
    public CorpseAccess corpseAccess = CorpseAccess.ANYONE;
    public CorpseItems corpseItems = CorpseItems.CORPSE;
    public CorpseLeftovers corpseLeftovers = CorpseLeftovers.DROP;
    /** An emptied corpse disappears once it is closed. */
    public boolean corpseRemoveEmpty = true;

    /** The spawner block this NPC counts for; it replaces the NPC when it is gone. */
    @Nullable
    public BlockPos spawner;

    public SpawnData copy() {
        SpawnData copy = new SpawnData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putBoolean("Respawn", respawn);
        tag.putInt("RespawnDelay", respawnDelay);
        NbtUtil.putEnum(tag, "RespawnAt", respawnAt);
        tag.putInt("RespawnLimit", respawnLimit);
        NbtUtil.putEnum(tag, "Despawn", despawn);
        tag.putInt("DespawnRange", despawnRange);
        tag.putInt("Lifetime", lifetime);
        NbtUtil.putPos(tag, "SpawnPoint", spawnPoint);
        tag.putFloat("SpawnYaw", spawnYaw);
        tag.putBoolean("Natural", natural);
        tag.put("Biomes", NbtUtil.strings(biomes));
        tag.put("Dimensions", NbtUtil.strings(dimensions));
        NbtUtil.putEnum(tag, "Time", time);
        tag.putInt("MinLight", minLight);
        tag.putInt("MaxLight", maxLight);
        tag.putInt("MaxCount", maxCount);
        tag.putDouble("Chance", chance);
        tag.putInt("MinDistance", minDistance);
        tag.putInt("MaxDistance", maxDistance);
        NbtUtil.putPos(tag, "Spawner", spawner);
        tag.putBoolean("Corpse", corpse);
        tag.putInt("CorpseDespawn", corpseDespawn);
        NbtUtil.putEnum(tag, "CorpseAccess", corpseAccess);
        NbtUtil.putEnum(tag, "CorpseItems", corpseItems);
        NbtUtil.putEnum(tag, "CorpseLeftovers", corpseLeftovers);
        tag.putBoolean("CorpseRemoveEmpty", corpseRemoveEmpty);
    }

    @Override
    public void load(CompoundTag tag) {
        respawn = tag.getBoolean("Respawn");
        respawnDelay = NbtUtil.getInt(tag, "RespawnDelay", 60, 1, 86400);
        respawnAt = NbtUtil.getEnum(tag, "RespawnAt", RespawnAt.SPAWN_POINT);
        respawnLimit = NbtUtil.getInt(tag, "RespawnLimit", 0, 0, 10000);
        despawn = NbtUtil.getEnum(tag, "Despawn", Despawn.NEVER);
        despawnRange = NbtUtil.getInt(tag, "DespawnRange", 128, 8, 512);
        lifetime = NbtUtil.getInt(tag, "Lifetime", 600, 5, 864000);
        spawnPoint = NbtUtil.getPos(tag, "SpawnPoint");
        spawnYaw = tag.getFloat("SpawnYaw");
        natural = tag.getBoolean("Natural");
        biomes.clear();
        biomes.addAll(NbtUtil.getStrings(tag, "Biomes", 64, 128));
        dimensions.clear();
        dimensions.addAll(NbtUtil.getStrings(tag, "Dimensions", 16, 128));
        time = NbtUtil.getEnum(tag, "Time", Time.ANY);
        minLight = NbtUtil.getInt(tag, "MinLight", 0, 0, 15);
        maxLight = Math.max(minLight, NbtUtil.getInt(tag, "MaxLight", 15, 0, 15));
        maxCount = NbtUtil.getInt(tag, "MaxCount", 2, 1, 64);
        chance = NbtUtil.getDouble(tag, "Chance", 10, 0, 100);
        minDistance = NbtUtil.getInt(tag, "MinDistance", 24, 0, 128);
        maxDistance = Math.max(minDistance + 1, NbtUtil.getInt(tag, "MaxDistance", 48, 1, 128));
        spawner = NbtUtil.getPos(tag, "Spawner");
        loadCorpse(tag);
    }

    /**
     * The corpse settings; NPCs saved before they moved here (format version 1) kept them with the drops, in the same
     * keys, so the drops compound is read the same way for them.
     */
    public void loadCorpse(CompoundTag tag) {
        corpse = tag.getBoolean("Corpse");
        corpseDespawn = NbtUtil.getInt(tag, "CorpseDespawn", 300, 0, 86400);
        corpseAccess = NbtUtil.getEnum(tag, "CorpseAccess", CorpseAccess.ANYONE);
        corpseItems = NbtUtil.getEnum(tag, "CorpseItems", CorpseItems.CORPSE);
        corpseLeftovers = NbtUtil.getEnum(tag, "CorpseLeftovers", CorpseLeftovers.DROP);
        corpseRemoveEmpty = !tag.contains("CorpseRemoveEmpty") || tag.getBoolean("CorpseRemoveEmpty");
    }
}
