package com.ksorgh.yblknpc.client.files;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.SharedFiles;
import com.ksorgh.yblknpc.network.NbtTransfer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * The user's files in {@code .minecraft/yblk_npc/<kind>/}: listing, importing, and getting missing ones from the
 * server (stored apart in {@code <kind>/.server/}). Uploads send the files an editor assigns to the server.
 */
public final class ClientFiles {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_UPLOAD_BYTES = 4 * 1024 * 1024;
    private static final Set<String> REQUESTED = new HashSet<>();
    private static final List<BiConsumer<FileKind, String>> LISTENERS = new ArrayList<>();

    private ClientFiles() {
    }

    /** Called with the kind and name of every file that arrived from the server. */
    public static void onReceived(BiConsumer<FileKind, String> listener) {
        LISTENERS.add(listener);
    }

    public static Path serverFolder(FileKind kind) {
        return ClientFolders.ensure(ClientFolders.folder(kind).resolve(".server"));
    }

    /** The local file, else the copy from the server; null (after asking the server) when there is neither. */
    @Nullable
    public static Path find(FileKind kind, String name) {
        if (!kind.isSafeName(name)) {
            return null;
        }
        Path local = ClientFolders.folder(kind).resolve(name);
        if (Files.isRegularFile(local)) {
            return local;
        }
        Path fromServer = serverFolder(kind).resolve(name);
        if (Files.isRegularFile(fromServer)) {
            return fromServer;
        }
        request(kind, name);
        return null;
    }

    public static void request(FileKind kind, String name) {
        if (!Theme.config(ClientConfig.REQUEST_SERVER_SKINS, true) || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        if (REQUESTED.add(kind.folder() + "/" + name)) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Kind", kind.folder());
            tag.putString("Name", name);
            NbtTransfer.sendToServer(SharedFiles.CHANNEL_REQUEST, tag);
        }
    }

    public static void onData(CompoundTag tag) {
        FileKind kind = FileKind.byId(tag.getString("Kind"));
        String name = tag.getString("Name");
        if (!kind.isSafeName(name) || !tag.contains("Data", Tag.TAG_BYTE_ARRAY) || !SharedFiles.valid(kind, tag.getByteArray("Data"))) {
            return;
        }
        Path file = serverFolder(kind).resolve(name);
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, tag.getByteArray("Data"));
        } catch (IOException e) {
            LOGGER.warn("Could not store {} received from the server", name, e);
            return;
        }
        for (BiConsumer<FileKind, String> listener : LISTENERS) {
            listener.accept(kind, name);
        }
    }

    /** Sends a local file to the server so other players can get it. */
    public static void upload(FileKind kind, String name) {
        Path file = ClientFolders.folder(kind).resolve(name);
        if (!kind.isSafeName(name) || !Files.isRegularFile(file) || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        try {
            if (Files.size(file) > MAX_UPLOAD_BYTES) {
                return;
            }
            CompoundTag tag = new CompoundTag();
            tag.putString("Kind", kind.folder());
            tag.putString("Name", name);
            tag.putByteArray("Data", Files.readAllBytes(file));
            NbtTransfer.sendToServer(SharedFiles.CHANNEL_UPLOAD, tag);
        } catch (IOException e) {
            LOGGER.warn("Could not upload {}", name, e);
        }
    }

    /** Files of the kind below {@code subfolder} (two levels deep), as names relative to the kind's folder. */
    public static List<String> list(FileKind kind, String subfolder) {
        Path root = ClientFolders.folder(kind);
        Path start = subfolder.isEmpty() ? root : ClientFolders.ensure(root.resolve(subfolder));
        List<String> result = new ArrayList<>();
        try (Stream<Path> files = Files.walk(start, 2)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                String relative = root.relativize(path).toString().replace('\\', '/');
                if (!relative.startsWith(".") && !relative.contains("/.") && kind.isSafeName(relative)) {
                    result.add(relative);
                }
            });
        } catch (IOException e) {
            LOGGER.warn("Could not list {}", start, e);
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    /** Copies a file into the kind's folder (or a subfolder of it) under a safe name and returns its relative name. */
    public static String importFile(FileKind kind, Path source, String subfolder) throws IOException {
        String base = source.getFileName().toString().replaceAll("[^A-Za-z0-9_.\\- ]", "_");
        if (!base.toLowerCase(Locale.ROOT).endsWith(kind.extension())) {
            base = base + kind.extension();
        }
        if (base.length() > 64) {
            base = base.substring(base.length() - 64);
        }
        if (kind == FileKind.IMAGES && Files.size(source) > MAX_UPLOAD_BYTES)
            throw new IOException("PNG > " + MAX_UPLOAD_BYTES / 1024 + " KB");
        byte[] data = Files.readAllBytes(source);
        if (!SharedFiles.valid(kind == FileKind.SKINS ? FileKind.IMAGES : kind, data)) {
            throw new IOException(kind == FileKind.SOUNDS ? "Not an OGG Vorbis file" : "Not a PNG image");
        }
        Path folder = subfolder.isEmpty() ? ClientFolders.folder(kind) : ClientFolders.folder(kind).resolve(subfolder);
        Files.createDirectories(folder);
        if (kind == FileKind.IMAGES) {
            // Different portraits often have the same file name. Preserve previous dialogue art.
            String stem = base.substring(0,base.length()-4).replace("..","_").replaceAll("[.]+","_").trim();
            if (stem.isEmpty()) stem = "portrait";
            for (int i=0;;i++) {
                base = stem + (i==0 ? "" : "_" + i) + ".png";
                Path dest = folder.resolve(base);
                if (!Files.exists(dest)) {
                    Files.write(dest,data,java.nio.file.StandardOpenOption.CREATE_NEW);
                    break;
                }
                if (Files.isRegularFile(dest) && Files.size(dest)==data.length
                        && java.util.Arrays.equals(Files.readAllBytes(dest),data)) break;
            }
        } else Files.copy(source, folder.resolve(base), StandardCopyOption.REPLACE_EXISTING);
        return subfolder.isEmpty() ? base : subfolder + "/" + base;
    }

    /** New server, new chances: missing files are requested again after reconnecting. */
    public static void onDisconnect() {
        REQUESTED.clear();
    }
}
