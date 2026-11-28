package com.ksorgh.yblknpc.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Periodically tries every spawn rule around every player. Naturally spawned NPCs vanish when nobody is near. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NaturalSpawner {
    private static int ticks;

    private NaturalSpawner() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ServerConfig.NATURAL_SPAWNING.get()
                || ++ticks < ServerConfig.NATURAL_SPAWN_INTERVAL.get() * 20) {
            return;
        }
        ticks = 0;
        MinecraftServer server = event.getServer();
        SpawnRules rules = SpawnRules.get(server);
        if (rules.rules().isEmpty()) {
            return;
        }
        NpcTemplates templates = NpcTemplates.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }
            for (SpawnRules.Rule rule : rules.rules()) {
                NpcTemplates.Template template = templates.template(rule.template);
                if (rule.enabled && template != null && player.getRandom().nextDouble() * 100.0 < rule.chance) {
                    tryRule(player, rule, template);
                }
            }
        }
    }

    private static void tryRule(ServerPlayer player, SpawnRules.Rule rule, NpcTemplates.Template template) {
        ServerLevel level = player.serverLevel();
        String dimension = level.dimension().location().toString();
        if (!rule.dimensions.isEmpty() && !rule.dimensions.contains(dimension)) {
            return;
        }
        boolean day = level.isDay();
        if (rule.time == SpawnRules.Time.DAY && !day || rule.time == SpawnRules.Time.NIGHT && day) {
            return;
        }
        double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
        double distance = Mth.nextDouble(player.getRandom(), rule.minDistance, rule.maxDistance);
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (!isFree(level, pos) || !biomeMatches(level.getBiome(pos), rule)) {
            return;
        }
        int light = level.getMaxLocalRawBrightness(pos);
        if (light < rule.minLight || light > rule.maxLight) {
            return;
        }
        for (ServerPlayer other : level.players()) {
            if (other.distanceToSqr(Vec3.atCenterOf(pos)) < rule.minDistance * rule.minDistance) {
                return;
            }
        }
        int nearby = level.getEntitiesOfClass(NpcEntity.class, new AABB(pos).inflate(64.0), npc -> rule.id.equals(npc.spawnRule())).size();
        if (nearby >= rule.maxNearby) {
            return;
        }
        NpcEntity npc = NpcTemplates.spawn(level, template, Vec3.atBottomCenterOf(pos), level.random.nextFloat() * 360.0F);
        if (npc != null) {
            npc.setSpawnRule(rule.id);
        }
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty() && level.getFluidState(below).isEmpty();
    }

    private static boolean biomeMatches(Holder<Biome> biome, SpawnRules.Rule rule) {
        if (rule.biomes.isEmpty()) {
            return true;
        }
        for (String entry : rule.biomes) {
            boolean tag = entry.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? entry.substring(1) : entry);
            if (id != null && (tag ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id))) {
                return true;
            }
        }
        return false;
    }
}
