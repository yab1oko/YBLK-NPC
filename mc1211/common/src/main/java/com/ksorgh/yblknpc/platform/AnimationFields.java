package com.ksorgh.yblknpc.platform;

import java.lang.reflect.Field;

public final class AnimationFields {
    private AnimationFields() {}
    public static Field find(Class<?> owner, String key) {
        // Shared model animation code supplies stable keys. NeoForge 1.21 uses named fields at runtime.
        String field = switch (key) {
            case "f_27703_", "f_32216_" -> "DATA_FLAGS_ID";
            case "f_28830_" -> "attackAnimationTick";
            case "f_29649_" -> "jumpTicks";
            case "f_32804_" -> "clientSideAttackTime";
            case "f_32807_" -> "DATA_ID_ATTACK_TARGET";
            case "f_33320_" -> "attackTick";
            case "f_33401_" -> "DATA_PEEK_ID";
            case "f_33720_" -> "DATA_SPELL_CASTING_ID";
            case "f_34199_", "f_34483_" -> "attackAnimationRemainingTicks";
            default -> throw new IllegalArgumentException(key);
        };
        return net.neoforged.fml.util.ObfuscationReflectionHelper.findField(owner, field);
    }
}
