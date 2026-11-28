package com.ksorgh.yblknpc.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import com.ksorgh.yblknpc.client.gui.screen.SettingsScreen;
import com.ksorgh.yblknpc.client.skin.ClientFolders;

/** Client-only initialization, called from the mod constructor on the physical client. */
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(FMLJavaModLoadingContext context) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SettingsScreen(parent)));
        ClientNetworkHandlers.init();
        ClientFolders.skins();
        ClientFolders.textures();
        ClientFolders.images();
        ClientFolders.sounds();
    }
}
