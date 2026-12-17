package com.ksorgh.yblknpc.platform;

public final class DevEnvironment {
    public static boolean enabled() { return !net.neoforged.fml.loading.FMLEnvironment.production; }
}
