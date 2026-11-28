package com.ksorgh.yblknpc.data;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;
import com.ksorgh.yblknpc.migration.LegacyMigration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Optional server-to-client transfer of user files (skins, textures, images, sounds). Settings only store file
 * names; a client that lacks a file asks the server, which answers from its own {@code yblk_npc/<kind>} folder.
 * Editors upload the files they assign. Clients without the file simply go without it.
 */
public final class SharedFiles {
    public static final String CHANNEL_REQUEST = "file_request";
    public static final String CHANNEL_DATA = "file_data";
    public static final String CHANNEL_UPLOAD = "file_upload";

    private static final Logger LOGGER = LogUtils.getLogger();

    private SharedFiles() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_REQUEST, SharedFiles::handleRequest);
        NbtTransfer.registerServer(CHANNEL_UPLOAD, SharedFiles::handleUpload);
    }

    /** The server's folder for a kind; files of the old folder are moved over the first time. */
    public static Path folder(FileKind kind) {
        Path folder = LegacyMigration.gameFolder().resolve(kind.folder());
        migrate(kind, folder);
        return folder;
    }

    /** Moves an old top-level folder (e.g. {@code npc_skins}) to its new place when the new one does not exist yet. */
    public static void migrate(FileKind kind, Path folder) {
        if (kind.legacyFolder() == null || Files.exists(folder)) {
            return;
        }
        Path legacy = folder.getParent().getParent().resolve(kind.legacyFolder());
        if (!Files.isDirectory(legacy)) {
            return;
        }
        try {
            Files.createDirectories(folder.getParent());
            Files.move(legacy, folder);
            LOGGER.info("Moved {} to {}", legacy, folder);
        } catch (IOException e) {
            LOGGER.warn("Could not move {} to {}", legacy, folder, e);
        }
    }

    public static int maxBytes(FileKind kind) {
        return (kind == FileKind.SOUNDS ? ServerConfig.MAX_SOUND_KB.get() : ServerConfig.MAX_SKIN_KB.get()) * 1024;
    }

    private static void handleRequest(ServerPlayer player, CompoundTag tag) {
        FileKind kind = FileKind.byId(tag.getString("Kind"));
        String name = tag.getString("Name");
        CompoundTag response = new CompoundTag();
        response.putString("Kind", kind.folder());
        response.putString("Name", name);
        if (ServerConfig.SHARE_SKINS.get() && kind.isSafeName(name)) {
            Path file = folder(kind).resolve(name);
            try {
                if (Files.isRegularFile(file) && Files.size(file) <= maxBytes(kind)) {
                    response.putByteArray("Data", Files.readAllBytes(file));
                }
            } catch (IOException e) {
                LOGGER.warn("Could not read {}", file, e);
            }
        }
        NbtTransfer.sendToPlayer(player, CHANNEL_DATA, response);
    }

    private static void handleUpload(ServerPlayer player, CompoundTag tag) {
        FileKind kind = FileKind.byId(tag.getString("Kind"));
        String name = tag.getString("Name");
        byte[] data = tag.getByteArray("Data");
        if (!NpcPermissions.canEdit(player) || !ServerConfig.SHARE_SKINS.get() || !kind.isSafeName(name)
                || data.length == 0 || data.length > maxBytes(kind) || !valid(kind, data)) {
            return;
        }
        Path file = folder(kind).resolve(name);
        try {
            Files.createDirectories(file.getParent());
            if (Files.isRegularFile(file) && Arrays.equals(Files.readAllBytes(file), data)) {
                return;
            }
            Files.write(file, data);
            LOGGER.info("{} uploaded {} file {}", player.getGameProfile().getName(), kind.folder(), name);
        } catch (IOException e) {
            LOGGER.warn("Could not store uploaded file {}", file, e);
        }
    }

    /** Checks the file header so only real PNG / OGG files are stored. */
    public static boolean valid(FileKind kind, byte[] data) {
        if (kind == FileKind.SOUNDS) {
            return data.length > 4 && data[0] == 'O' && data[1] == 'g' && data[2] == 'g' && data[3] == 'S';
        }
        int[] size = pngSize(data);
        if (size == null) {
            return false;
        }
        if (kind == FileKind.SKINS) {
            return size[0] == 64 && (size[1] == 64 || size[1] == 32);
        }
        return size[0] > 0 && size[1] > 0 && size[0] <= 2048 && size[1] <= 2048;
    }

    /** Width and height from a PNG header without decoding the image, or null if it is not a PNG. */
    public static int[] pngSize(byte[] data) {
        if (data.length < 24 || (data[0] & 0xFF) != 0x89 || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') {
            return null;
        }
        int width = ((data[16] & 0xFF) << 24) | ((data[17] & 0xFF) << 16) | ((data[18] & 0xFF) << 8) | (data[19] & 0xFF);
        int height = ((data[20] & 0xFF) << 24) | ((data[21] & 0xFF) << 16) | ((data[22] & 0xFF) << 8) | (data[23] & 0xFF);
        return new int[]{width, height};
    }
}
