package com.ksorgh.yblknpc.navqa;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.script.api.ScriptApiImpl;

/** Issues two real script commands inside the default 20-tick interval. */
final class ScriptWalkCheck {
    private final NpcEntity npc;
    private final boolean retargetWhileMoving;
    private final double startX;
    private final double targetZ;
    private final double firstDistance;
    private int firstTick = -1;
    private int secondTick = -1;

    ScriptWalkCheck(NpcEntity npc, boolean retargetWhileMoving) {
        this.npc = npc;
        this.retargetWhileMoving = retargetWhileMoving;
        this.startX = npc.getX();
        this.targetZ = npc.getZ();
        this.firstDistance = retargetWhileMoving ? 6.0 : 2.0;
    }

    void tick(int tick) {
        if (tick < 6 || tick > 90) return;
        if (firstTick < 0 && npc.onGround()) {
            walk(firstDistance);
            if (npc.getNavigation().isDone()) throw new AssertionError("First script command failed");
            firstTick = tick;
        } else if (firstTick >= 0 && secondTick < 0 &&
                (retargetWhileMoving || npc.getNavigation().isDone())) {
            if (!npc.onGround() || npc.getNavigation().isInProgress() != retargetWhileMoving ||
                    tick - firstTick >= 20) {
                throw new AssertionError("Script retarget fixture preconditions failed");
            }
            walk(firstDistance + 1.8);
            secondTick = tick;
        }
        if (tick == 90) {
            double distance = npc.getX() - startX;
            // Vanilla accuracy is one block. The original command cannot reach this point.
            boolean reached = secondTick >= 0 && distance > firstDistance + 0.5;
            String message = (retargetWhileMoving ? "active" : "finished") + " script route: first=" +
                    firstTick + ", second=" + secondTick + ", travelled=" + distance;
            NavScene.append("script-walk.txt", (reached ? "PASS " : "FAIL ") + message);
            if (!reached) throw new AssertionError(message);
        }
    }

    private void walk(double distance) {
        new ScriptApiImpl.NpcImpl(npc).walkTo(startX + distance, npc.getY(), targetZ);
    }
}
