package com.ksorgh.yblknpc.platform;

public final class DevEnvironment {
    public static boolean enabled() { return !net.minecraftforge.fml.loading.FMLEnvironment.production; }
}
