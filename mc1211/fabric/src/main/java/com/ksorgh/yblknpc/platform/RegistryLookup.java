package com.ksorgh.yblknpc.platform;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

public final class RegistryLookup {
    private static volatile MinecraftServer activeServer;
    private RegistryLookup() {}
    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server->activeServer=server);
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{ if(server==activeServer) activeServer=null; });
    }
    public static HolderLookup.Provider provider() {
        var server=activeServer;
        if(server!=null) return server.registryAccess();
        if(FabricLoader.getInstance().getEnvironmentType()==EnvType.CLIENT) return Client.provider();
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
    private static final class Client {
        static HolderLookup.Provider provider() {
            var listener=net.minecraft.client.Minecraft.getInstance().getConnection();
            return listener!=null?listener.registryAccess():RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }
    }
}
