package com.ksorgh.yblknpc.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Opens wooden doors and fence gates on the NPC's path as it reaches them and closes them again once it has
 * passed. Uses no goal flags, so it runs next to whatever goal is moving the NPC.
 */
public class NpcDoorGoal extends Goal {
    private static final double REACH_SQR = 2.4 * 2.4;

    private final NpcEntity npc;
    private final Set<BlockPos> opened = new HashSet<>();

    public NpcDoorGoal(NpcEntity npc) {
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        return npc.behavior().openDoors && (!opened.isEmpty() || npc.getNavigation().isInProgress());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Path path = npc.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            int from = Math.max(0, path.getNextNodeIndex() - 1);
            int to = Math.min(path.getNodeCount() - 1, path.getNextNodeIndex() + 1);
            for (int i = from; i <= to; i++) {
                tryOpen(path.getNodePos(i));
            }
        }
        if (npc.behavior().closeDoors) {
            closePassed(false);
        }
    }

    @Override
    public void stop() {
        if (npc.behavior().closeDoors) {
            closePassed(true);
        }
    }

    private void tryOpen(BlockPos pos) {
        if (npc.distanceToSqr(Vec3.atCenterOf(pos)) > REACH_SQR) {
            return;
        }
        Level level = npc.level();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock door && DoorBlock.isWoodenDoor(state) && !door.isOpen(state)) {
            door.setOpen(npc, level, state, pos, true);
            opened.add(pos.immutable());
        } else if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
            Direction facing = npc.getDirection();
            BlockState open = state.setValue(FenceGateBlock.OPEN, true);
            if (state.getValue(FenceGateBlock.FACING) == facing.getOpposite()) {
                open = open.setValue(FenceGateBlock.FACING, facing);
            }
            level.setBlock(pos, open, 10);
            level.playSound(null, pos, SoundEvents.FENCE_GATE_OPEN, SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.1F);
            level.gameEvent(npc, GameEvent.BLOCK_OPEN, pos);
            opened.add(pos.immutable());
        }
    }

    /** Closes doors the NPC is no longer near, unless something is standing in the doorway. */
    private void closePassed(boolean all) {
        Level level = npc.level();
        Iterator<BlockPos> it = opened.iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            if (!all && npc.distanceToSqr(Vec3.atCenterOf(pos)) < 2.5 * 2.5) {
                continue;
            }
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.1)).isEmpty()) {
                if (all) {
                    it.remove();
                }
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door && door.isOpen(state)) {
                door.setOpen(npc, level, state, pos, false);
            } else if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN)) {
                level.setBlock(pos, state.setValue(FenceGateBlock.OPEN, false), 10);
                level.playSound(null, pos, SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.1F);
                level.gameEvent(npc, GameEvent.BLOCK_CLOSE, pos);
            }
            it.remove();
        }
    }
}
