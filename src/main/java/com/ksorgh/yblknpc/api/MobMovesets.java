package com.ksorgh.yblknpc.api;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Safe integration point for mobs with their own attack state machines. GeckoLib intentionally defines animation
 * controllers, not combat AI or universal damage markers. An adapter must use the source mob's public hooks or
 * verified source timing; running a foreign AI on an invisible server mob can duplicate damage, grief and spawn.
 */
public final class MobMovesets {
    public record Attack(int hitTick, int duration, byte entityEvent, String controller, String trigger, String animation) {
        public Attack(int hitTick,int duration,byte entityEvent,String controller,String trigger){this(hitTick,duration,entityEvent,controller,trigger,"");}
        public Attack {
            if (hitTick < 0 || duration < 1 || hitTick >= duration || duration > 1200) {
                throw new IllegalArgumentException("Invalid native attack timing");
            }
            controller = controller == null ? "" : controller;
            trigger = trigger == null ? "" : trigger;
            animation = animation == null ? "" : animation;
        }
    }

    public interface Adapter {
        Attack beginAttack(NpcEntity npc, LivingEntity target, int combo);

        /** Only visual, client-side state on an untracked entity. Must not run world-changing AI. */
        default void copyVisualState(NpcEntity npc, LivingEntity model) { }
    }

    private static final Map<ResourceLocation, Adapter> ADAPTERS = new ConcurrentHashMap<>();

    private MobMovesets() { }

    public static void register(ResourceLocation type, Adapter adapter) {
        ADAPTERS.put(type, adapter);
    }

    public static Adapter forNpc(NpcEntity npc) {
        var type = npc.appearance().disguiseType();
        return type == null ? null : ADAPTERS.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    /**
     * Enderman Overhaul 1.0.4 BaseEnderman uses vanilla MeleeAttackGoal (swing and damage in the same tick),
     * and its original attack_controller checks LivingEntity.getAttackAnim. No custom JSON or guessed hit frame.
     * Special projectile/teleport moves of subclasses are deliberately left to their own explicit adapters.
     */
    public static Attack verifiedDefault(NpcEntity npc, int interval) {
        var type = npc.appearance().disguiseType();
        var id = type == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null) return null;
        if (id.getNamespace().equals("minecraft")) return com.ksorgh.yblknpc.ai.combat.VanillaModelAttacks.attack(npc, interval);
        if (npc.appearance().profile.matches(npc.appearance())) {
            var profile=npc.appearance().profile;
            // Every Auto swing uses the same best registered action, including on a headless server.
            var captured=profile.attacks.get(0);
            int duration=npc.appearance().animations.nativeAttackTicks>0?npc.appearance().animations.nativeAttackTicks:captured.duration();
            int hit=npc.appearance().animations.nativeHitTick>=0?npc.appearance().animations.nativeHitTick:captured.hit();
            duration=Math.max(duration,hit+1);
            return new Attack(hit,duration,(byte)0,captured.controller(),captured.trigger(),captured.animation());
        }
        if (id.getNamespace().equals("endermanoverhaul") && id.getPath().endsWith("enderman")) {
            return new Attack(0, interval, nativeAttackEvent(type), "", "");
        }
        if (npc.appearance().animations.nativeHitTick >= 0 || npc.appearance().animations.nativeAttackTicks > 0)
            return com.ksorgh.yblknpc.ai.combat.VanillaModelAttacks.attack(npc, interval);
        return null;
    }

    public static byte nativeAttackEvent(net.minecraft.world.entity.EntityType<?> type) {
        return com.ksorgh.yblknpc.ai.combat.VanillaModelAttacks.event(type);
    }
}
