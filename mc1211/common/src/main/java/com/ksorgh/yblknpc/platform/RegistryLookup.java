package com.ksorgh.yblknpc.platform;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Resolve the active registry context for existing codecs without a world parameter. */
public final class RegistryLookup {
    private RegistryLookup() {}
    public static HolderLookup.Provider provider() {
        var server=ServerLifecycleHooks.getCurrentServer();
        if (server!=null) return server.registryAccess();
        if (FMLEnvironment.dist.isClient()) return Client.provider();
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
    private static final class Client {
        static HolderLookup.Provider provider() {
            var listener=net.minecraft.client.Minecraft.getInstance().getConnection();
            return listener!=null?listener.registryAccess():RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }
    }
}
