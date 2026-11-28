package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.config.ServerConfig;
import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import net.minecraftforge.fml.config.ModConfig;

public final class FabricConfig {
    public static void register() {
        com.ksorgh.yblknpc.entity.NpcHealth.ensureCapacity(com.ksorgh.yblknpc.entity.NpcHealth.DEFAULT_LIMIT);
        java.util.function.Consumer<ModConfig> healthLimit = config -> {
            if (config.getSpec() == ServerConfig.SPEC) com.ksorgh.yblknpc.entity.NpcHealth.ensureCapacity(com.ksorgh.yblknpc.entity.NpcHealth.limit());
        };
        fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents.loading("yblk_npc").register(healthLimit::accept);
        fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents.reloading("yblk_npc").register(healthLimit::accept);
        ForgeConfigRegistry.INSTANCE.register("yblk_npc", ModConfig.Type.SERVER, ServerConfig.SPEC);
        ForgeConfigRegistry.INSTANCE.register("yblk_npc", ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }
}
