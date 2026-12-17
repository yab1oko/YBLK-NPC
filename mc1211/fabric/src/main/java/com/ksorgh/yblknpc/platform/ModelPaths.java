package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;

public final class ModelPaths {
    public static Path game() { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir(); }
    private ModelPaths() {}
    public static Path config() { return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir(); }
}
