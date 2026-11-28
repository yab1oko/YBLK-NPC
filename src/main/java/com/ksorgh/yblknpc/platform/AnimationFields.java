package com.ksorgh.yblknpc.platform;

import java.lang.reflect.Field;

public final class AnimationFields {
    private AnimationFields() {}
    public static Field find(Class<?> owner, String key) {
        return net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField(owner, key);
    }
}
