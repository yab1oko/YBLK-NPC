package com.ksorgh.yblknpc.client;

import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.fml.ModContainer;
import com.ksorgh.yblknpc.client.gui.screen.SettingsScreen;
import com.ksorgh.yblknpc.client.skin.ClientFolders;

/** Client-only initialization, called from the mod constructor on the physical client. */
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(ModContainer context) {
        context.registerExtensionPoint(IConfigScreenFactory.class,
                (container, parent) -> new SettingsScreen(parent));
        ClientNetworkHandlers.init();
        ClientFolders.skins();
        ClientFolders.textures();
        ClientFolders.images();
        ClientFolders.sounds();
    }
}
