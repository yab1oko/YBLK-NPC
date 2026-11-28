package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.debug.NavDiagnostics;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

public final class NpcRainCoverGoal extends Goal {
    private final NpcEntity npc;
    private BlockPos shelter;
    private Path approach;
    private int cooldown;

    public NpcRainCoverGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override public boolean canUse() {
        if (!npc.behavior().personality.rainCover || npc.getTarget() != null || npc.hire() != null
                || npc.isFrozen() || !npc.level().isRainingAt(npc.blockPosition())) return false;
        if (cooldown-- > 0) return false;
        cooldown = 100;
        Set<BlockPos> candidates = new LinkedHashSet<>();
        var level = npc.level();
        for (int i = 0; i < 24; i++) {
            BlockPos point = npc.blockPosition().offset(npc.getRandom().nextInt(25) - 12, npc.getRandom().nextInt(7) - 3, npc.getRandom().nextInt(25) - 12);
            if (!level.isLoaded(point) || level.canSeeSky(point) || !level.getBlockState(point).getCollisionShape(level, point).isEmpty()) continue;
            if (npc.getNavigation() instanceof GroundPathNavigation) {
                // Multi-target creation does not perform GroundPathNavigation's single-block Y normalization.
                for (int down = 0; down < 6 && level.getBlockState(point.below()).isAir(); down++) point = point.below();
                if (!level.getBlockState(point.below()).isFaceSturdy(level, point.below(), Direction.UP)) continue;
            }
            candidates.add(point);
        }
        if (candidates.isEmpty()) return false;
        NavDiagnostics.request(npc, "rain_shelter", Vec3.atBottomCenterOf(candidates.iterator().next()), false);
        approach = npc.getNavigation().createPath(candidates, 0);
        if (approach == null || !approach.canReach()) return false;
        shelter = approach.getTarget();
        return true;
    }

    @Override public boolean canContinueToUse() {
        return shelter != null && npc.level().isLoaded(shelter) && !npc.level().canSeeSky(shelter)
                && npc.behavior().personality.rainCover && npc.level().isRaining()
                && npc.getTarget() == null && npc.hire() == null && !npc.isFrozen();
    }

    @Override public void start() {
        if (approach != null) npc.pathRequests().adopt(this, approach, NpcMovement.speed(npc));
        approach = null;
    }

    @Override public void tick() {
        if (NpcMovement.isAt(npc, shelter, 1) && !npc.level().canSeeSky(npc.blockPosition())) npc.getNavigation().stop();
        else npc.pathRequests().moveTo(this, shelter, 0, NpcMovement.speed(npc));
    }

    @Override public void stop() {
        npc.getNavigation().stop();
        shelter = null;
        approach = null;
    }
}
