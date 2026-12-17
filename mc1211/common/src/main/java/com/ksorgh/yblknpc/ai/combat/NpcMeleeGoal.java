package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.api.MobMovesets;
import com.ksorgh.yblknpc.data.AppearanceData;

import java.util.EnumSet;

/**
 * Chases the target and attacks it. With a Better Combat weapon the attack is Better Combat's: its combo, its
 * animation (played on the watching clients), its hitbox, range and upswing timing. Otherwise it is the plain vanilla
 * swing; with Epic Fight active the swing is an Epic Fight attack animation.
 */
public class NpcMeleeGoal extends Goal {
    private static final int COMBO_RESET_TICKS = 50;

    private final NpcEntity npc;
    private int cooldown;
    private int windup = -1;
    private long modelHitAt = -1, modelEndsAt;
    /** The Better Combat attack in its upswing (kept untyped so this class never needs Better Combat). */
    @Nullable
    private Object betterCombatSwing;
    private boolean vanillaSwing;
    private boolean closingDistance;
    private int combo;
    private int comboReset = COMBO_RESET_TICKS;
    private int sinceAttack;
    @Nullable
    private Item lastWeapon;

    public NpcMeleeGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = npc.getTarget();
        // No attacks while eating or drinking.
        return npc.combat().enabled && target != null && target.isAlive() && NpcCombat.wantsMelee(npc) && !npc.isRetreating()
                && !npc.itemUser().isConsuming();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        closingDistance = false;
        npc.setAggressive(true);
    }

    @Override
    public void stop() {
        if (windup >= 0) npc.cancelModelAttack();
        npc.getNavigation().stop();
        windup = -1;
        modelHitAt = -1;
        betterCombatSwing = null;
        vanillaSwing = false;
        npc.setAggressive(false);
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
        npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
        Item weapon = npc.getMainHandItem().getItem();
        if (weapon != lastWeapon) {
            // As for players, another weapon starts a new combo.
            lastWeapon = weapon;
            combo = 0;
        }
        if (++sinceAttack > comboReset) {
            combo = 0;
        }
        boolean betterCombat = CompatHooks.betterCombat(npc);
        double reach = betterCombat ? CompatHooks.betterCombatRange(npc) : MeleeProfile.vanilla(npc, target).reach();
        double distance = NpcCombat.edgeDistance(npc, target);
        boolean visible = npc.getSensing().hasLineOfSight(target);
        if (!npc.isFrozen()) {
            double preferred=npc.combat().role.kind==com.ksorgh.yblknpc.data.CombatRoleData.Kind.NONE?reach*.85:Math.min(reach*.9,npc.combat().role.distance);
            // Resume chasing a little outside the stop distance, always within actual reach.
            double resume = Math.min(reach, preferred + 0.45);
            closingDistance = !visible || distance > (closingDistance ? preferred : resume);
            if (closingDistance) {
                double speed = npc.combat().chaseSpeed;
                if (npc.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation && !npc.isPassenger()) {
                    // Fast source models keep their own walking speed, but approach at a controlled melee pace.
                    double base = npc.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (base > 0.22) speed *= 0.22 / base;
                    // Ease into striking distance instead of arriving at full speed and abruptly stopping.
                    if (visible) speed *= net.minecraft.util.Mth.clamp((distance - preferred) / 2.0, 0.45, 1.0);
                }
                npc.pathRequests().moveTo(this, target, speed);
            } else {
                npc.getNavigation().stop();
            }
        }
        if (cooldown > 0) {
            cooldown--;
        }
        if (windup >= 0) {
            if (modelHitAt >= 0) {
                long now = npc.level().getGameTime();
                if (now >= modelHitAt) {
                    // A chunk can stop ticking while the world's clock continues. Never deliver an old
                    // delayed hit after its synchronized animation has already passed the strike frame.
                    if (now == modelHitAt && now < modelEndsAt) hit(target, reach);
                    else { vanillaSwing = false; npc.cancelModelAttack(); }
                    windup = -1; modelHitAt = -1;
                }
                return;
            }
            if (windup-- <= 0) {
                hit(target, reach);
            }
            return;
        }
        if (cooldown > 0 || !visible || distance > reach) {
            return;
        }
        if (betterCombat) {
            Object swing = CompatHooks.startBetterCombatSwing(npc, combo);
            if (swing != null) {
                // As Better Combat does for players: the body turns to where the head looks, so the animation's head
                // turn (made relative to the body) points at the target.
                if (npc.getNavigation().isDone()) npc.setYBodyRot(npc.getYHeadRot());
                betterCombatSwing = swing;
                cooldown = CompatHooks.swingLength(swing);
                windup = CompatHooks.swingUpswing(swing);
                comboReset = CompatHooks.swingComboReset(swing);
                combo++;
                sinceAttack = 0;
                return;
            }
        }
        int interval = NpcCombat.modelInterval(npc);
        // Priority: native Geo/mob moveset, then player-like Better Combat/Epic Fight, then vanilla swing.
        // Native hit timing comes from verified profiles or per-NPC overrides; file mappings have explicit timing.
        if (npc.appearance().model == AppearanceData.Model.ENTITY || npc.appearance().model == AppearanceData.Model.IMPORTED) {
            MobMovesets.Adapter adapter = MobMovesets.forNpc(npc);
            var animation = npc.appearance().animations;
            boolean timed = animation.timedAttacks && animation.mode != com.ksorgh.yblknpc.data.ModelAnimationData.Mode.ORIGINAL;
            MobMovesets.Attack attack = timed ? new MobMovesets.Attack(animation.effectiveHitTick(), animation.attackTicks, MobMovesets.nativeAttackEvent(npc.appearance().disguiseType()), "", "")
                    : adapter != null ? adapter.beginAttack(npc, target, combo) : MobMovesets.verifiedDefault(npc, interval);
            // A manually selected clip can belong to a model without a native melee adapter.
            // Resolve it before scheduling damage, so the server uses the same hit clock it sends.
            if (attack == null && (!animation.attacks.entries.isEmpty()
                    || npc.appearance().model == AppearanceData.Model.IMPORTED && (!animation.attacks.importedAuto.isEmpty()
                    || com.ksorgh.yblknpc.model.ModelSharing.serverModel(npc.appearance().importedModel) != null))) {
                attack = new MobMovesets.Attack(animation.effectiveHitTick(), animation.attackTicks, (byte)0, "", "");
            }
            if (attack != null) {
                vanillaSwing = true;
                npc.swing(InteractionHand.MAIN_HAND);
                attack = npc.beginModelAttack(attack, false, target);
                cooldown = Math.max(attack.duration(), interval);
                modelHitAt = attack.hitTick() > 0 ? npc.level().getGameTime() + attack.hitTick() : -1;
                modelEndsAt = npc.level().getGameTime() + attack.duration();
                combo++;
                if (attack.hitTick() == 0) {
                    hit(target, reach);
                } else {
                    // tick() decrements once before hit(), so n-1 produces exactly n ticks of windup.
                    windup = attack.hitTick() - 1;
                }
                return;
            }
            // Unknown custom state machines still receive the synchronized swing and retain NPC damage timing.
            npc.startMobAttack(new MobMovesets.Attack(0, interval, (byte) 0, "", ""));
        }
        vanillaSwing = true;
        cooldown = interval;
        windup = (int) Math.round(MeleeProfile.vanilla(npc, target).upswing() * interval);
        comboReset = COMBO_RESET_TICKS;
        npc.swing(InteractionHand.MAIN_HAND);
        CompatHooks.onMeleeSwing(npc, combo);
    }

    private void hit(LivingEntity target, double reach) {
        sinceAttack = 0;
        if (betterCombatSwing != null) {
            CompatHooks.hitBetterCombatSwing(npc, betterCombatSwing, target);
            betterCombatSwing = null;
            return;
        }
        if (!vanillaSwing) {
            return;
        }
        vanillaSwing = false;
        // With Epic Fight driving the attack, its animation deals the damage.
        if (CompatHooks.epicFightHandlesDamage(npc)) {
            return;
        }
        if (NpcCombat.edgeDistance(npc, target) <= reach * 1.15) {
            NpcCombat.strike(npc, target, 1.0);
        }
    }
}
