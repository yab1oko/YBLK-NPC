package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.api.MobMovesets;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.entity.EntityType;

/** Timing/event contracts verified against the resolved Minecraft 1.20.1 sources. No foreign AI is executed. */
public final class VanillaModelAttacks {
    private VanillaModelAttacks() { }

    public static MobMovesets.Attack attack(NpcEntity npc, int interval) {
        EntityType<?> type = npc.appearance().disguiseType();
        int hit = 0, duration = Math.max(6, interval);
        if (type == EntityType.WARDEN) duration = 18; // WardenAi MeleeAttack.create(18), doHurtTarget hits immediately.
        if (type == EntityType.IRON_GOLEM || type == EntityType.RAVAGER || type == EntityType.HOGLIN || type == EntityType.ZOGLIN) duration = 10;
        if (type == EntityType.EVOKER || type == EntityType.ILLUSIONER) { hit = 20; duration = 40; } // casting pose/warmup, NPC damage, not summoning AI
        var data = npc.appearance().animations;
        int recovery = duration - hit;
        if (data.nativeAttackTicks > 0) duration = data.nativeAttackTicks;
        if (data.nativeHitTick >= 0) hit = data.nativeHitTick;
        if (data.nativeAttackTicks == 0) duration = Math.max(duration, hit + recovery);
        duration = Math.min(1200, Math.max(duration, hit + 1));
        return new MobMovesets.Attack(hit, duration, event(type), "", "");
    }

    public static byte event(EntityType<?> type) {
        return type == EntityType.WARDEN || type == EntityType.IRON_GOLEM || type == EntityType.RAVAGER
                || type == EntityType.HOGLIN || type == EntityType.ZOGLIN ? (byte)4 : 0;
    }
}
