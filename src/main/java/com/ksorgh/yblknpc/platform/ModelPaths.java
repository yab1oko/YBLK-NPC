package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;

public final class ModelPaths {
    private ModelPaths() {}
    public static Path config() { return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(); }
}
