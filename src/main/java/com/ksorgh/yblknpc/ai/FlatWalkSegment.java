package com.ksorgh.yblknpc.ai;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Conservative swept footprint on one flat floor. Stairs, jumps, doors and unusual terrain use vanilla nodes. */
final class FlatWalkSegment {
    private final Mob mob;
    private final Level level;
    private final int floorY;
    private final Long2BooleanOpenHashMap columns = new Long2BooleanOpenHashMap();

    FlatWalkSegment(Mob mob) {
        this.mob = mob;
        this.level = mob.level();
        this.floorY = Mth.floor(mob.getY() + 0.0635);
    }

    boolean allows(Vec3 end) {
        if (Math.abs(end.y - floorY) > 0.0635 || Math.abs(mob.getY() - floorY) > 0.0635) return false;
        double dx = end.x - mob.getX(), dz = end.z - mob.getZ();
        int steps = Math.max(1, Mth.ceil(Math.max(Math.abs(dx), Math.abs(dz)) * 2));
        double stepX = dx / steps, stepZ = dz / steps;
        double radius = mob.getBbWidth() * 0.5 - 0.00001;
        double x = mob.getX(), z = mob.getZ();
        for (int i = 0; i < steps; i++) {
            double nx = x + stepX, nz = z + stepZ;
            int x0 = Mth.floor(Math.min(x, nx) - radius), x1 = Mth.floor(Math.max(x, nx) + radius);
            int z0 = Mth.floor(Math.min(z, nz) - radius), z1 = Mth.floor(Math.max(z, nz) + radius);
            for (int bx = x0; bx <= x1; bx++) {
                for (int bz = z0; bz <= z1; bz++) {
                    long key = BlockPos.asLong(bx, floorY, bz);
                    if (!columns.containsKey(key)) columns.put(key, walkable(bx, bz));
                    if (!columns.get(key)) return false;
                }
            }
            x = nx;
            z = nz;
        }
        return true;
    }

    private boolean walkable(int x, int z) {
        BlockPos feet = new BlockPos(x, floorY, z);
        if (!level.hasChunksAt(feet.offset(-2, -1, -2), feet.offset(2, Mth.ceil(mob.getBbHeight()), 2))
                || !level.getWorldBorder().isWithinBounds(feet)) return false;
        BlockPos ground = feet.below();
        boolean pathSurface = level.getBlockState(ground).is(net.minecraft.world.level.block.Blocks.DIRT_PATH);
        if ((!pathSurface && !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP))
                || WalkNodeEvaluator.getBlockPathTypeStatic(level, feet.mutable()) != BlockPathTypes.WALKABLE) return false;
        AABB clearance = new AABB(x + 0.00001, floorY - (pathSurface ? 0.0625 : 0.0) + 0.00001, z + 0.00001,
                x + 0.99999, floorY + mob.getBbHeight(), z + 0.99999);
        return !level.getBlockCollisions(mob, clearance).iterator().hasNext() && !level.containsAnyLiquid(clearance);
    }
}
