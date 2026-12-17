package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/**
 * Ranged combat with any registered weapon: closes in until the target is within range and in sight, keeps the
 * preferred distance, strafes, and backs off to cover while the weapon reloads.
 */
public class NpcRangedGoal extends Goal {
    private final NpcEntity npc;
    @Nullable
    private RangedWeapon weapon;
    private ItemStack weaponStack = ItemStack.EMPTY;
    private int seeTime;
    private int strafeTime = -1;
    private boolean clockwise;
    private boolean closingRange;
    private int coverRepath;

    public NpcRangedGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = npc.getTarget();
        if (!npc.combat().enabled || target == null || !target.isAlive() || npc.isRetreating() || !NpcCombat.wantsRanged(npc)
                || npc.itemUser().isConsuming()) {
            return false;
        }
        RangedWeapon found = RangedWeapons.find(npc.getMainHandItem());
        return found != null && found.isUsable(npc, npc.getMainHandItem());
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        closingRange = false;
        seeTime = 0;
        npc.setAggressive(true);
    }

    @Override
    public void stop() {
        if (weapon != null) {
            weapon.stop(npc, weaponStack, npc.rangedState());
        }
        weapon = null;
        npc.getMoveControl().strafe(0.0F, 0.0F);
        npc.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = npc.getTarget();
        if (target == null) {
            return;
        }
        ItemStack stack = npc.getMainHandItem();
        RangedWeapon current = RangedWeapons.find(stack);
        // The state belongs to the NPC: restarting this goal or rebuilding the goals never resets the shot delay.
        RangedState state = npc.rangedState();
        if (current != weapon || stack != weaponStack) {
            if (weapon != null) {
                weapon.stop(npc, weaponStack, state);
            }
            weapon = current;
            weaponStack = stack;
            if (weapon != null && !weapon.key(stack).equals(state.weaponKey)) {
                state.switchTo(weapon.key(stack));
                weapon.equip(npc, stack, state);
            }
        }
        if (weapon == null) {
            return;
        }
        double distance = npc.distanceTo(target);
        boolean canSee = npc.getSensing().hasLineOfSight(target);
        seeTime = canSee ? Math.max(0, seeTime) + 1 : Math.min(0, seeTime) - 1;
        float range = weapon.range(npc, stack);
        float preferred = Math.min(weapon.preferredRange(npc, stack), range * 0.9F);
        if(npc.combat().role.kind!=com.ksorgh.yblknpc.data.CombatRoleData.Kind.NONE)preferred=(float)Math.min(npc.combat().role.distance,range*.9);
        boolean reloading = weapon.isReloading(npc, stack, state);

        if (distance > range * 0.95 || seeTime < -20) closingRange = true;
        else if (distance <= range * 0.85 && canSee) closingRange = false;

        if (!npc.isImmovable()) {
            if (reloading && npc.combat().coverWhileReloading && canSee && distance < range) {
                takeCover(target);
            } else if (closingRange) {
                npc.pathRequests().moveTo(this, target, npc.combat().chaseSpeed);
                strafeTime = -1;
            } else {
                npc.getNavigation().stop();
                float forward = distance > preferred * 1.25 ? 0.5F : distance < preferred * 0.7 ? -0.5F : 0.0F;
                float sideways = 0.0F;
                if (npc.combat().strafe) {
                    if (++strafeTime >= 20) {
                        strafeTime = 0;
                        if (npc.getRandom().nextFloat() < 0.3F) {
                            clockwise = !clockwise;
                        }
                    }
                    sideways = clockwise ? 0.5F : -0.5F;
                }
                // Strafe input is relative to body yaw. While pathing, MoveControl alone owns body yaw.
                npc.lookAt(target, 15.0F, 15.0F);
                npc.getMoveControl().strafe(forward, sideways);
            }
        }
        npc.getLookControl().setLookAt(target, 20.0F, 20.0F);
        if (distance <= range) {
            long previousShot = state.nextShot;
            weapon.tick(npc, stack, target, state, canSee && seeTime > 5);
            if (state.nextShot > previousShot) npc.startRangedModelAnimation();
        } else {
            weapon.stop(npc, stack, state);
        }
    }

    /** Moves away from the target, preferring spots it cannot see. */
    private void takeCover(LivingEntity target) {
        if (--coverRepath > 0) {
            return;
        }
        coverRepath = 15;
        Vec3 away = DefaultRandomPos.getPosAway(npc, 10, 5, target.position());
        if (away != null) {
            npc.pathRequests().moveTo(this, away, npc.combat().chaseSpeed);
        }
    }
}
