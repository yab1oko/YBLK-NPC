package com.ksorgh.yblknpc.script;

import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.RoutineData;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Per-entity state. A single synced value carries the world tick and the
 * selected pose to every viewer, including clients that start tracking late. */
public final class RoutinePlayer {
    public static final int TALK = 1;
    public static final int QUIET_DIALOG = 2;
    private static final int IDLE_BASE = 3;
    private long nextIdle, ends, manualUntil;
    private String previous = "";
    private long state;

    public static int kind(long state) { return (int)(state & 255); }
    public static long start(long state) { return state >>> 8; }
    public static String idleId(long state) {
        int index = kind(state) - IDLE_BASE;
        return index >= 0 && index < RoutineData.GESTURES.size() ? RoutineData.GESTURES.get(index) : "";
    }

    public void interrupt(long until) {
        manualUntil = until;
        reset();
    }

    public void reset() {
        nextIdle = ends = state = 0;
    }

    public long tick(NpcEntity npc) {
        var appearance = npc.appearance();
        var config = appearance.routine;
        long now = npc.level().getGameTime();
        if ((!config.talking && !config.idleEnabled()) || now < manualUntil
                || (appearance.model != AppearanceData.Model.STEVE && appearance.model != AppearanceData.Model.ALEX)
                || appearance.customPose || appearance.pose != AppearanceData.Pose.STANDING
                || npc.isPassenger() || !npc.isAlive() || npc.isSleeping() || npc.isSwimming()
                || npc.isUsingItem() || npc.swinging || npc.getTarget() != null || npc.isAggressive()
                || npc.hurtTime > 0 || !npc.activityAnimation().isEmpty()) {
            return stop();
        }
        if (DialogService.conversationPartner(npc) != null) {
            nextIdle = 0;
            int id = config.talking ? TALK : QUIET_DIALOG;
            if (kind(state) != id) state = (now << 8) | id;
            return state;
        }
        if (!config.idleEnabled() || !npc.onGround() || !npc.getNavigation().isDone()
                || Math.hypot(npc.getX() - npc.xo, npc.getZ() - npc.zo) > .005) {
            return stop();
        }
        if (kind(state) >= IDLE_BASE && now < ends && config.idle.contains(previous)) return state;
        if (state != 0 || nextIdle == 0) {
            state = 0;
            nextIdle = now + config.pauseTicks(npc.getRandom());
        }
        if (now >= nextIdle) {
            previous = config.pick(npc.getRandom(), previous);
            ends = now + MotionClip.preset(previous).cycle();
            state = (now << 8) | (IDLE_BASE + RoutineData.GESTURES.indexOf(previous));
        }
        return state;
    }

    private long stop() {
        nextIdle = 0;
        return state = 0;
    }
}
