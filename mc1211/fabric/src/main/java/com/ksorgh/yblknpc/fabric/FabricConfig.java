package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.config.ServerConfig;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import net.neoforged.fml.config.ModConfig;

public final class FabricConfig {
    public static void register() {
        com.ksorgh.yblknpc.entity.NpcHealth.ensureCapacity(com.ksorgh.yblknpc.entity.NpcHealth.DEFAULT_LIMIT);
        java.util.function.Consumer<ModConfig> healthLimit = config -> {
            if (config.getSpec() == ServerConfig.SPEC) com.ksorgh.yblknpc.entity.NpcHealth.ensureCapacity(com.ksorgh.yblknpc.entity.NpcHealth.limit());
        };
        fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents.loading("yblk_npc").register(healthLimit::accept);
        fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents.reloading("yblk_npc").register(healthLimit::accept);
        NeoForgeConfigRegistry.INSTANCE.register("yblk_npc", ModConfig.Type.SERVER, ServerConfig.SPEC);
        NeoForgeConfigRegistry.INSTANCE.register("yblk_npc", ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }
}
