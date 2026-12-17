package com.ksorgh.yblknpc.spawn;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Where, when and how often NPCs from templates appear by themselves ({@code data/yblk_npc_spawning.dat}). */
public final class SpawnRules extends SavedData {
    public static final String CHANNEL_GET = "spawn_rules_get";
    public static final String CHANNEL_RULES = "spawn_rules";
    public static final String CHANNEL_SAVE = "spawn_rules_save";
    public static final int MAX_RULES = 128;
    private static final String DATA_NAME = "yblk_npc_spawning";

    public enum Time { ANY, DAY, NIGHT }

    public static final class Rule {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public String name = "";
        public String template = "";
        public boolean enabled = true;
        /** Biome ids or {@code #tag} ids; empty = everywhere. */
        public final List<String> biomes = new ArrayList<>();
        /** Dimension ids; empty = every dimension. */
        public final List<String> dimensions = new ArrayList<>();
        public Time time = Time.ANY;
        /** Percent chance per spawn attempt near each player. */
        public double chance = 10;
        /** At most this many NPCs of the rule within 64 blocks of a new one. */
        public int maxNearby = 2;
        public int minDistance = 24;
        public int maxDistance = 48;
        /** Light level (0-15, sky and blocks) the spot needs. */
        public int minLight;
        public int maxLight = 15;

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            tag.putString("Name", name);
            tag.putString("Template", template);
            tag.putBoolean("Enabled", enabled);
            tag.put("Biomes", NbtUtil.strings(biomes));
            tag.put("Dimensions", NbtUtil.strings(dimensions));
            NbtUtil.putEnum(tag, "Time", time);
            tag.putDouble("Chance", chance);
            tag.putInt("MaxNearby", maxNearby);
            tag.putInt("MinDistance", minDistance);
            tag.putInt("MaxDistance", maxDistance);
            tag.putInt("MinLight", minLight);
            tag.putInt("MaxLight", maxLight);
            return tag;
        }

        public static Rule load(CompoundTag tag) {
            Rule rule = new Rule();
            String id = NbtUtil.getString(tag, "Id", "", 16);
            if (!id.isEmpty()) {
                rule.id = id;
            }
            rule.name = NbtUtil.getString(tag, "Name", "", 64);
            rule.template = NbtUtil.getString(tag, "Template", "", 64);
            rule.enabled = NbtUtil.getBool(tag, "Enabled", true);
            rule.biomes.addAll(NbtUtil.getStrings(tag, "Biomes", 64, 128));
            rule.dimensions.addAll(NbtUtil.getStrings(tag, "Dimensions", 16, 128));
            rule.time = NbtUtil.getEnum(tag, "Time", Time.ANY);
            rule.chance = NbtUtil.getDouble(tag, "Chance", 10, 0, 100);
            rule.maxNearby = NbtUtil.getInt(tag, "MaxNearby", 2, 1, 64);
            rule.minDistance = NbtUtil.getInt(tag, "MinDistance", 24, 0, 128);
            rule.maxDistance = Math.max(rule.minDistance + 1, NbtUtil.getInt(tag, "MaxDistance", 48, 1, 128));
            rule.minLight = NbtUtil.getInt(tag, "MinLight", 0, 0, 15);
            rule.maxLight = Math.max(rule.minLight, NbtUtil.getInt(tag, "MaxLight", 15, 0, 15));
            return rule;
        }
    }

    private final List<Rule> rules = new ArrayList<>();

    public static SpawnRules get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(SpawnRules::new, (tag, registries) -> SpawnRules.load(tag),null), DATA_NAME);
    }

    private static SpawnRules load(CompoundTag tag) {
        SpawnRules spawnRules = new SpawnRules();
        spawnRules.read(tag.getList("Rules", 10));
        return spawnRules;
    }

    private void read(ListTag list) {
        rules.clear();
        for (int i = 0; i < list.size() && i < MAX_RULES; i++) {
            rules.add(Rule.load(list.getCompound(i)));
        }
    }

    private ListTag write() {
        ListTag list = new ListTag();
        rules.forEach(rule -> list.add(rule.save()));
        return list;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        tag.put("Rules", write());
        return tag;
    }

    public List<Rule> rules() {
        return rules;
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_GET, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                CompoundTag response = new CompoundTag();
                response.put("Rules", get(player.server).write());
                response.put("Templates", NpcTemplates.indexList(player.server));
                NbtTransfer.sendToPlayer(player, CHANNEL_RULES, response);
            }
        });
        NbtTransfer.registerServer(CHANNEL_SAVE, (player, tag) -> {
            if (!NpcPermissions.canEdit(player)) {
                NpcEditing.denyPermission(player);
                return;
            }
            SpawnRules spawnRules = get(player.server);
            spawnRules.read(tag.getList("Rules", 10));
            spawnRules.setDirty();
        });
    }
}
