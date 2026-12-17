package com.ksorgh.yblknpc.platform;

public final class DevEnvironment {
    public static boolean enabled() { return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment(); }
}
