package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;

public final class ModelPaths {
    public static Path game() { return net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get(); }
    private ModelPaths() {}
    public static Path config() { return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(); }
}
