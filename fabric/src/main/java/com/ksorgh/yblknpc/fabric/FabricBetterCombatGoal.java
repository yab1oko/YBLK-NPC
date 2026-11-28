package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.compat.bettercombat.BetterCombatBridge;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import java.util.EnumSet;

public final class FabricBetterCombatGoal extends Goal {
    private final NpcEntity npc;
    private int combo;
    private long hitAt, nextAttack, resetAt;
    private Item weapon;
    private LivingEntity victim;
    private BetterCombatBridge.Swing swing;

    public FabricBetterCombatGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        return npc.combat().enabled && npc.combat().useBetterCombat && npc.getTarget() != null
                && npc.getTarget().isAlive() && BetterCombatBridge.handles(npc);
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void stop() {
        npc.getNavigation().stop();
        swing = null;
        victim = null;
        combo = 0;
    }

    @Override public void tick() {
        var target = npc.getTarget();
        if (target == null) return;
        long now = npc.level().getGameTime();
        var held = npc.getMainHandItem().getItem();
        if (held != weapon || now > resetAt) {
            combo = 0;
            if (held != weapon) swing = null;
            weapon = held;
        }
        npc.getLookControl().setLookAt(target, 30, 30);
        double range = BetterCombatBridge.attackRange(npc);
        boolean inReach = npc.distanceTo(target) <= range + target.getBbWidth() / 2 && npc.hasLineOfSight(target);
        if (!inReach) npc.getNavigation().moveTo(target, npc.combat().chaseSpeed);
        else npc.getNavigation().stop();
        if (swing != null && now >= hitAt) {
            if (now == hitAt && target == victim && inReach) BetterCombatBridge.hit(npc, swing, target);
            swing = null;
        }
        if (!inReach || now < nextAttack || swing != null) return;
        swing = BetterCombatBridge.start(npc, combo);
        if (swing == null) return;
        npc.startAttackAnimation(Math.max(1, Math.round(swing.length())));
        combo++;
        victim = target;
        hitAt = now + swing.upswingTicks();
        nextAttack = now + Math.max(1, Math.round(swing.length()));
        resetAt = now + BetterCombatBridge.comboReset(swing.length());
    }
}
