package com.ksorgh.yblknpc.dialog;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.script.RoutinePlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** Keep a random glance from turning the speaker away in the middle of a line. */
public final class DialogLookGoal extends Goal {
    private final NpcEntity npc;
    private Player viewer;

    public DialogLookGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.LOOK));
    }

    @Override public boolean canUse() {
        var behavior = npc.behavior();
        if (!behavior.lookAtPlayers || behavior.aiDisabled || npc.getTarget() != null
                || RoutinePlayer.kind(npc.automaticMotion()) != RoutinePlayer.TALK) return false;
        viewer = DialogService.conversationPartner(npc);
        return viewer != null && npc.distanceToSqr(viewer) <= behavior.lookRange * behavior.lookRange;
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void tick() {
        if (viewer != null) npc.getLookControl().setLookAt(viewer, 12, 8);
    }

    @Override public void stop() { viewer = null; }
}
