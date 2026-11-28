package com.ksorgh.yblknpc.platform;

import java.nio.file.Path;
import org.jetbrains.annotations.Nullable;

public final class ModAssets {
    private static net.fabricmc.loader.api.metadata.ModMetadata info() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("yblk_npc").orElseThrow().getMetadata();
    }
    public static String displayVersion() { return info().getName() + " " + info().getVersion().getFriendlyString(); }
    public static String authors() { return info().getAuthors().stream().map(p -> p.getName()).collect(java.util.stream.Collectors.joining(", ")); }

    private ModAssets() {}
    @Nullable public static Path find(String namespace, String resource) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(namespace)
                .flatMap(mod -> mod.findPath("assets/" + namespace + "/" + resource)).orElse(null);
    }
}
