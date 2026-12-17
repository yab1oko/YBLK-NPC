package com.ksorgh.yblknpc.compat.bettercombat;

import com.google.common.collect.Multimap;
import net.bettercombat.BetterCombatMod;
import net.bettercombat.api.AttackHand;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.logic.PlayerAttackHelper;
import net.bettercombat.logic.WeaponRegistry;
import net.bettercombat.utils.SoundHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.ai.combat.MeleeDamage;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.AttackAnimationPacket;
import com.ksorgh.yblknpc.network.ModNetwork;

import java.util.List;

/**
 * NPC melee with Better Combat weapons, done the way Better Combat does it for players: the attack (and its combo
 * order, hand and conditions) comes from the weapon's Better Combat attributes, every watching client plays Better
 * Combat's own animation for it (see the client bridge), and at the attack's upswing moment the targets inside the
 * attack's hitbox and range are hit, with the swing sound. Only loaded when Better Combat is installed.
 */
public final class BetterCombatBridge {
    private BetterCombatBridge() {
    }

    /** One started attack: Better Combat's choice, how long it takes and when it hits (ticks). */
    public record Swing(AttackHand hand, float length, int upswingTicks) {
    }

    /** Whether the weapon in hand has Better Combat attacks. */
    public static boolean handles(NpcEntity npc) {
        WeaponAttributes attributes = WeaponRegistry.getAttributes(npc.getMainHandItem());
        return attributes != null && attributes.attacks() != null && attributes.attacks().length > 0;
    }

    public static double attackRange(NpcEntity npc) {
        WeaponAttributes attributes = WeaponRegistry.getAttributes(npc.getMainHandItem());
        return attributes != null ? weaponReach(attributes) : 2.5;
    }

    // Better Combat 2.x can specify either an absolute attack_range or a range_bonus
    // on top of vanilla reach. Use the same rule for pursuit and the actual strike.
    private static double weaponReach(WeaponAttributes attributes) {
        return PlayerAttackHelper.combineAttackRange(attributes, Attributes.ENTITY_INTERACTION_RANGE.value().getDefaultValue());
    }

    public static boolean isTwoHanded(ItemStack stack) {
        WeaponAttributes attributes = WeaponRegistry.getAttributes(stack);
        return attributes != null && attributes.isTwoHanded();
    }

    /** Ticks an attack lasts: the attack cooldown from the attack speed (as for players), capped like Better Combat caps it. */
    public static float attackLength(NpcEntity npc) {
        double speed = npc.getAttributeValue(Attributes.ATTACK_SPEED) * npc.combat().attackSpeed;
        float delay = (float) (20.0 / Math.max(0.05, speed));
        return Math.max(delay, BetterCombatMod.config.attack_interval_cap);
    }

    /** Idle ticks after which the combo starts over (Better Combat's combo reset rate). */
    public static int comboReset(float length) {
        return Math.max(1, Math.round(length * BetterCombatMod.config.combo_reset_rate));
    }

    /** Starts the attack for this combo count and has the watching clients play its animation; null if there is none. */
    @Nullable
    public static Swing start(NpcEntity npc, int combo) {
        AttackHand hand = BcAttackSelection.currentAttack(npc, combo);
        if (hand == null || hand.attack().animation() == null) {
            return null;
        }
        float length = attackLength(npc);
        float upswing = (float) hand.upswingRate();
        int upswingTicks = Math.max(1, Math.round(length * upswing));
        ModNetwork.sendToTracking(npc, new AttackAnimationPacket(npc.getId(), hand.attack().animation(), hand.isOffHand(),
                hand.attributes().isTwoHanded(), length, upswing));
        return new Swing(hand, length, upswingTicks);
    }

    /** The upswing is over: hits everything hostile inside the attack's hitbox, with the attack's damage multiplier. */
    public static void hit(NpcEntity npc, Swing swing, @Nullable LivingEntity aimed) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        WeaponAttributes.Attack attack = swing.hand().attack();
        List<Entity> targets = BcTargetFinder.findTargets(npc, aimed, attack, weaponReach(swing.hand().attributes()), npc.getXRot(),
                npc.getYHeadRot(), entity -> entity == aimed || entity instanceof LivingEntity living && npc.isCombatEnemy(living));
        if (attack.swingSound() != null) {
            SoundHelper.playSound(level, npc, attack.swingSound());
        }
        for (Entity target : targets) {
            if (target instanceof LivingEntity victim) {
                strike(npc, victim, attack.damageMultiplier(), swing.hand().isOffHand());
            }
        }
    }

    /** An offhand attack hits with the offhand weapon's damage, as Better Combat swaps the hands' modifiers for players. */
    private static void strike(NpcEntity npc, LivingEntity victim, double multiplier, boolean offHand) {
        if (!offHand) {
            MeleeDamage.strike(npc, victim, multiplier);
            return;
        }
        Multimap<net.minecraft.core.Holder<Attribute>,AttributeModifier> main = com.google.common.collect.HashMultimap.create();
        npc.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND,main::put);
        Multimap<net.minecraft.core.Holder<Attribute>,AttributeModifier> off = com.google.common.collect.HashMultimap.create();
        npc.getOffhandItem().forEachModifier(EquipmentSlot.MAINHAND,off::put);
        npc.getAttributes().removeAttributeModifiers(main);
        npc.getAttributes().addTransientAttributeModifiers(off);
        try {
            MeleeDamage.strike(npc, victim, multiplier);
        } finally {
            npc.getAttributes().removeAttributeModifiers(off);
            npc.getAttributes().addTransientAttributeModifiers(main);
        }
    }
}
