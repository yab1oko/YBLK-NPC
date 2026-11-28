package com.ksorgh.yblknpc.client.skin;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.SharedFiles;
import com.ksorgh.yblknpc.migration.LegacyMigration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Client-side folders of the mod: {@code .minecraft/yblk_npc/} with {@code skins/}, {@code textures/},
 * {@code images/} and {@code sounds/}, created on first use. Older {@code npc_skins}/{@code npc_textures} folders
 * are moved in automatically.
 */
public final class ClientFolders {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ClientFolders() {
    }

    public static Path root() {
        return ensure(LegacyMigration.gameFolder());
    }

    public static Path folder(FileKind kind) {
        Path folder = root().resolve(kind.folder());
        SharedFiles.migrate(kind, folder);
        return ensure(folder);
    }

    /** Player skins (64x64 or legacy 64x32 PNG files). */
    public static Path skins() {
        return folder(FileKind.SKINS);
    }

    /** {@code textures/<modid>/<entity>/}: textures for non-player models. */
    public static Path textures() {
        return folder(FileKind.TEXTURES);
    }

    public static Path images() {
        return folder(FileKind.IMAGES);
    }

    /** OGG Vorbis sounds. */
    public static Path sounds() {
        return folder(FileKind.SOUNDS);
    }

    /** Downloaded skins (by URL or player name) are cached here. */
    public static Path skinCache() {
        return ensure(skins().resolve(".cache"));
    }

    public static Path ensure(Path folder) {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            LOGGER.warn("Could not create folder {}", folder, e);
        }
        return folder;
    }

    public static void open(Path folder) {
        Util.getPlatform().openFile(ensure(folder).toFile());
    }
}
