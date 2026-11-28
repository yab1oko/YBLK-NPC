package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;
import org.jetbrains.annotations.Nullable;

public final class ModAssets {
    private static net.minecraftforge.forgespi.language.IModInfo info() {
        return net.minecraftforge.fml.ModList.get().getModContainerById("yblk_npc").orElseThrow().getModInfo();
    }
    public static String displayVersion() { return info().getDisplayName() + " " + info().getVersion(); }
    public static String authors() { return info().getConfig().getConfigElement("authors").map(Object::toString).orElse(""); }

    private ModAssets() {}
    @Nullable public static Path find(String namespace, String resource) {
        var mod = net.minecraftforge.fml.ModList.get().getModFileById(namespace);
        return mod == null ? null : mod.getFile().findResource("assets",namespace,resource);
    }
}
