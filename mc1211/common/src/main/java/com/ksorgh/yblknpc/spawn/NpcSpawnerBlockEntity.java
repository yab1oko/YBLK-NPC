package com.ksorgh.yblknpc.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModBlockEntities;

import java.util.List;

/** Keeps up to a number of NPCs from a template alive around it, respawning them after a delay. */
public class NpcSpawnerBlockEntity extends BlockEntity {
    public String template = "";
    public int maxAlive = 1;
    public int radius = 4;
    /** Seconds between two spawns. */
    public int delay = 30;
    /** Spawns only while a player is this close (0 = always). */
    public int activationRange = 32;
    private int cooldown;

    public NpcSpawnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NPC_SPAWNER.get(), pos, state);
    }

    public CompoundTag config() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Template", template);
        tag.putInt("MaxAlive", maxAlive);
        tag.putInt("Radius", radius);
        tag.putInt("Delay", delay);
        tag.putInt("ActivationRange", activationRange);
        return tag;
    }

    public void applyConfig(CompoundTag tag) {
        template = NbtUtil.getString(tag, "Template", "", 64);
        maxAlive = NbtUtil.getInt(tag, "MaxAlive", 1, 1, 32);
        radius = NbtUtil.getInt(tag, "Radius", 4, 0, 32);
        delay = NbtUtil.getInt(tag, "Delay", 30, 1, 86400);
        activationRange = NbtUtil.getInt(tag, "ActivationRange", 32, 0, 256);
        cooldown = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.merge(config());
        tag.putInt("Cooldown", cooldown);
    }

    @Override
    public void loadAdditional(CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        applyConfig(tag);
        cooldown = Math.max(0, tag.getInt("Cooldown"));
    }

    /** NPCs this spawner made that are still around. */
    public List<NpcEntity> spawned() {
        if (level == null) {
            return List.of();
        }
        AABB area = new AABB(worldPosition).inflate(radius + 48.0);
        return level.getEntitiesOfClass(NpcEntity.class, area, npc -> npc.isAlive() && worldPosition.equals(npc.spawner()));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NpcSpawnerBlockEntity spawner) {
        if (level.getGameTime() % 20L != 0L || !(level instanceof ServerLevel serverLevel) || spawner.template.isEmpty()) {
            return;
        }
        if (spawner.cooldown > 0) {
            spawner.cooldown--;
            spawner.setChanged();
            return;
        }
        if (spawner.activationRange > 0 && !level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                spawner.activationRange)) {
            return;
        }
        if (spawner.spawned().size() >= spawner.maxAlive) {
            return;
        }
        NpcTemplates.Template template = NpcTemplates.get(serverLevel.getServer()).template(spawner.template);
        Vec3 spot = template != null ? spawner.findSpot(serverLevel) : null;
        if (spot == null) {
            return;
        }
        NpcEntity npc = NpcTemplates.spawn(serverLevel, template, spot, serverLevel.random.nextFloat() * 360.0F);
        if (npc != null) {
            npc.setSpawner(pos);
            com.ksorgh.yblknpc.script.ScriptEvents.fire(com.ksorgh.yblknpc.script.ScriptEventType.SPAWN_POINT,
                com.ksorgh.yblknpc.action.ActionContext.of(npc,null).with("template",spawner.template)
                    .with("x",pos.getX()).with("y",pos.getY()).with("z",pos.getZ()));
        }
        spawner.cooldown = spawner.delay;
        spawner.setChanged();
    }

    /** A free spot on solid ground within the radius, or on top of the spawner for radius 0. */
    @Nullable
    private Vec3 findSpot(ServerLevel level) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int dx = radius == 0 ? 0 : Mth.randomBetweenInclusive(level.random, -radius, radius);
            int dz = radius == 0 ? 0 : Mth.randomBetweenInclusive(level.random, -radius, radius);
            for (int dy = radius + 1; dy >= -radius - 1; dy--) {
                BlockPos candidate = worldPosition.offset(dx, dy, dz);
                if (level.isLoaded(candidate) && isFree(level, candidate)) {
                    return Vec3.atBottomCenterOf(candidate);
                }
            }
        }
        return null;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    /** Whether the player may reach the spawner to configure it. */
    public boolean canReach(Player player) {
        return player.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 16.0 * 16.0;
    }
}
