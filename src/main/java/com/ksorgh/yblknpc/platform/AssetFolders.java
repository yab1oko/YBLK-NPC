package com.ksorgh.yblknpc.platform;

import com.ksorgh.yblknpc.YblkNpc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

public final class AssetFolders {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private AssetFolders() {}

    private static boolean folderChecked;

    /**
     * The mod's folder in the game directory (skins, sounds, images and the like). The earlier version's folder is
     * renamed to it the first time it is asked for, if there is no new folder yet.
     */
    public static synchronized Path gameFolder() {
        Path folder = ModelPaths.game().resolve(YblkNpc.MODID);
        if (!folderChecked) {
            folderChecked = true;
            Path old = ModelPaths.game().resolve(String.join("", "npc", "studio"));
            if (Files.isDirectory(old) && !Files.exists(folder)) {
                try {
                    Files.move(old, folder);
                    LOGGER.info("Moved {} to {}", old, folder);
                } catch (IOException e) {
                    LOGGER.warn("Could not move {} to {}", old, folder, e);
                }
            }
        }
        return folder;
    }

}
