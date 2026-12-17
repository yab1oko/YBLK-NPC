package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.debug.NavDiagnostics;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Ground navigation that plans through closed fence gates the same way it plans through closed wooden doors;
 * {@link NpcDoorGoal} opens both when the NPC gets there.
 */
public class NpcNavigation extends GroundPathNavigation {
    private static final int LOOKAHEAD = 48;
    private Path inspected;
    private int inspectedIndex = -1;
    private int shortcutFrom = -1;
    private int shortcutTo = -1;
    private int nextInspection;

    public NpcNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new GateAwareEvaluator();
        nodeEvaluator.setCanPassDoors(true);
        return new NavDiagnostics.MeasuredFinder(nodeEvaluator, maxVisitedNodes);
    }

    @Override
    protected void followThePath() {
        if (path == null || path.isDone()) return;
        int index = path.getNextNodeIndex();
        if (inspected != path || index != shortcutTo) shortcutFrom = -1;
        if (!mob.onGround() || mob.isInWater() || mob.isInLava()) {
            super.followThePath();
            return;
        }
        if (shortcutFrom >= 0 && !upcomingFloorClear()) {
            // A block changed along the shortcut. Return to the remaining original route.
            int nearest = shortcutFrom;
            double distance = Double.MAX_VALUE;
            for (int i = shortcutFrom; i <= index; i++) {
                double d = path.getEntityPosAtNode(mob, i).distanceToSqr(mob.position());
                if (d < distance) {
                    nearest = i;
                    distance = d;
                }
            }
            path.setNextNodeIndex(nearest);
            index = nearest;
            shortcutFrom = -1;
            inspectedIndex = -1;
        }
        if (inspected != path || index != inspectedIndex || (shortcutFrom < 0 && tick >= nextInspection)) {
            chooseSteerNode(index);
        }

        Vec3 target = path.getNextEntityPos(mob);
        double dx = target.x - mob.getX(), dz = target.z - mob.getZ();
        double speed = Math.max(mob.getSpeed(), mob.getDeltaMovement().horizontalDistance());
        maxDistanceToWaypoint = (float) Mth.clamp(Math.max(0.22, speed * 1.1), 0.22, 0.48);
        if (Math.abs(target.y - mob.getY()) < 0.6 && (dx * dx + dz * dz <= maxDistanceToWaypoint * maxDistanceToWaypoint
                || passedStartCenter(target))) {
            path.advance();
            if (!path.isDone()) chooseSteerNode(path.getNextNodeIndex());
            doStuckDetection(getTempMobPos());
        } else if (shortcutFrom >= 0 || path.getNextNode().type == PathType.WALKABLE
                && Math.abs(target.y - mob.getY()) <= 0.0635) {
            // Test the same center that vanilla will pass to MoveControl, including for wide NPCs.
            doStuckDetection(getTempMobPos());
        } else {
            super.followThePath();
        }
    }

    // A rebuilt path starts in the occupied block. Its center can already be behind a moving NPC.
    private boolean passedStartCenter(Vec3 center) {
        if (path.getNextNodeIndex() != 0 || path.getNodeCount() < 2
                || !mob.blockPosition().equals(path.getNextNodePos())) return false;
        Vec3 next = path.getEntityPosAtNode(mob, 1);
        if (Math.abs(next.y - center.y) > 0.01) return false;
        double dx = next.x - center.x, dz = next.z - center.z;
        double px = mob.getX() - center.x, pz = mob.getZ() - center.z;
        return px * dx + pz * dz > 0 && Math.abs(px * dz - pz * dx) <= 0.45 * Math.hypot(dx, dz);
    }

    private void chooseSteerNode(int index) {
        inspected = path;
        inspectedIndex = index;
        shortcutFrom = -1;
        shortcutTo = -1;
        nextInspection = tick + 10;
        int y = path.getNode(index).y;
        int end = index;
        int last = Math.min(path.getNodeCount() - 1, index + LOOKAHEAD);
        for (int i = index; i <= last; i++) {
            var node = path.getNode(i);
            if (node.y != y || node.type != PathType.WALKABLE) break;
            end = i;
        }
        if (end == index) return;
        FlatWalkSegment corridor = new FlatWalkSegment(mob);
        for (int i = end; i > index; i--) {
            if (corridor.allows(path.getEntityPosAtNode(mob, i))) {
                shortcutFrom = index;
                shortcutTo = inspectedIndex = i;
                path.setNextNodeIndex(i);
                return;
            }
        }
    }

    private boolean upcomingFloorClear() {
        Vec3 target = path.getNextEntityPos(mob);
        Vec3 pos = mob.position();
        double distance = Math.hypot(target.x - pos.x, target.z - pos.z);
        double ahead = Math.max(1.0, mob.getDeltaMovement().horizontalDistance() * 3.0);
        double fraction = distance <= ahead ? 1.0 : ahead / distance;
        return new FlatWalkSegment(mob).allows(pos.lerp(target, fraction));
    }

    // Keep the vanilla evaluators and following logic for each movement medium.
    public static final class Flying extends FlyingPathNavigation {
        public Flying(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new FlyNodeEvaluator();
            nodeEvaluator.setCanPassDoors(true);
            return new NavDiagnostics.MeasuredFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    public static final class Swimming extends WaterBoundPathNavigation {
        public Swimming(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            // Vanilla initializes its private breaching flag along with the evaluator.
            super.createPathFinder(maxVisitedNodes);
            return new NavDiagnostics.MeasuredFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    private static final class GateAwareEvaluator extends WalkNodeEvaluator {
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        @Override
        public PathType getPathType(net.minecraft.world.level.pathfinder.PathfindingContext level, int x, int y, int z) {
            if (canOpenDoors()) {
                BlockState state = level.getBlockState(cursor.set(x, y, z));
                if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
                    return PathType.DOOR_WOOD_CLOSED;
                }
            }
            return super.getPathType(level, x, y, z);
        }
    }
}
