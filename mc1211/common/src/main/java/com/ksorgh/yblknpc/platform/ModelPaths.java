package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;

public final class ModelPaths {
    public static Path game() { return net.neoforged.fml.loading.FMLPaths.GAMEDIR.get(); }
    private ModelPaths() {}
    public static Path config() { return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get(); }
}
