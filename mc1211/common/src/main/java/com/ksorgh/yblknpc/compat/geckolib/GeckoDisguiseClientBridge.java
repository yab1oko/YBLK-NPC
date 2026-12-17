package com.ksorgh.yblknpc.compat.geckolib;

import net.minecraft.client.renderer.entity.EntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;

/** Separate client class: a dedicated server must never resolve any renderer types. */
public final class GeckoDisguiseClientBridge {
    private GeckoDisguiseClientBridge() { }

    public static boolean isGeoRenderer(EntityRenderer<?> renderer) {
        return renderer instanceof GeoRenderer<?>;
    }
}
