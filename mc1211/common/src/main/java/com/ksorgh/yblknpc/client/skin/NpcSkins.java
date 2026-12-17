package com.ksorgh.yblknpc.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.client.files.ClientFiles;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.SharedFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Resolves NPC skins and custom mob textures to registered dynamic textures. Everything is loaded lazily and
 * asynchronously; until a texture is ready the default skin or texture is used. {@link #reload()} drops all of
 * them so changed files are picked up without restarting the game.
 */
public final class NpcSkins {
    public static final ResourceLocation STEVE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
    public static final ResourceLocation ALEX = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/slim/alex.png");

    private static final Logger LOGGER = LogUtils.getLogger();

    public enum State { NONE, LOADING, READY, MISSING, FAILED, DISABLED }

    public record Status(State state, String detail) {
    }

    private static final class Entry {
        volatile State state = State.LOADING;
        volatile String detail = "";
        @Nullable
        volatile ResourceLocation texture;
    }

    private interface Loader {
        byte[] load() throws IOException;
    }

    private static final Map<String, Entry> ENTRIES = new ConcurrentHashMap<>();
    private static final AtomicInteger GENERATION = new AtomicInteger();
    private static final AtomicInteger TEXTURE_IDS = new AtomicInteger();

    private NpcSkins() {
    }

    // ---- lookups used by rendering -----------------------------------------------------------------------------

    public static ResourceLocation skinFor(AppearanceData appearance) {
        ResourceLocation fallback = appearance.model == AppearanceData.Model.ALEX ? ALEX : STEVE;
        String key = skinKey(appearance);
        if (key == null) {
            return fallback;
        }
        Entry entry = entry(key);
        ResourceLocation texture = entry.texture;
        return entry.state == State.READY && texture != null ? texture : fallback;
    }

    /** A custom texture for a disguised NPC, or null to keep the mob's own texture. */
    @Nullable
    public static ResourceLocation textureFor(AppearanceData appearance) {
        String key = textureKey(appearance);
        if (key == null) {
            return null;
        }
        Entry entry = entry(key);
        return entry.state == State.READY ? entry.texture : null;
    }

    public static Status skinStatus(AppearanceData appearance) {
        String key = skinKey(appearance);
        return key == null ? new Status(State.NONE, "") : status(entry(key));
    }

    public static Status textureStatus(AppearanceData appearance) {
        String key = textureKey(appearance);
        return key == null ? new Status(State.NONE, "") : status(entry(key));
    }

    private static Status status(Entry entry) {
        return new Status(entry.state, entry.detail);
    }

    @Nullable
    private static String skinKey(AppearanceData appearance) {
        String value = appearance.skin.trim();
        if (value.isEmpty()) {
            return null;
        }
        return switch (appearance.skinSource) {
            case DEFAULT -> null;
            case FILE -> "file:" + value;
            case PLAYER -> "player:" + value.toLowerCase(Locale.ROOT);
            case URL -> "url:" + value;
            case RESOURCE -> "res:" + value;
        };
    }

    @Nullable
    private static String textureKey(AppearanceData appearance) {
        if (appearance.model != AppearanceData.Model.ENTITY || appearance.textureSource == AppearanceData.TextureSource.DEFAULT
                || appearance.texture.isEmpty()) {
            return null;
        }
        if (appearance.textureSource == AppearanceData.TextureSource.RESOURCE) {
            return "res:" + appearance.texture;
        }
        return "tex:" + appearance.entityType + "|" + appearance.texture;
    }

    private static Entry entry(String key) {
        Entry existing = ENTRIES.get(key);
        if (existing != null) {
            return existing;
        }
        Entry created = new Entry();
        ENTRIES.put(key, created);
        start(key, created);
        return created;
    }

    private static void start(String key, Entry entry) {
        int split = key.indexOf(':');
        String kind = key.substring(0, split);
        String value = key.substring(split + 1);
        switch (kind) {
            case "file" -> loadFile(value, entry);
            case "player" -> {
                if (downloadsAllowed(entry)) {
                    load(entry, () -> SkinDownloader.download(SkinDownloader.lookupPlayer(value).url()), true);
                }
            }
            case "res" -> {
                // Built-in textures are already known to the texture manager.
                ResourceLocation id = AppearanceData.isResourceId(value) ? ResourceLocation.tryParse(value) : null;
                if (id != null && Minecraft.getInstance().getResourceManager().getResource(id).isPresent()) {
                    entry.texture = id;
                    entry.state = State.READY;
                } else {
                    entry.state = State.MISSING;
                }
            }
            case "url" -> {
                if (downloadsAllowed(entry)) {
                    load(entry, () -> SkinDownloader.download(value), true);
                }
            }
            case "tex" -> {
                int bar = value.indexOf('|');
                Path file = AppearanceData.isSafeFileName(value.substring(bar + 1))
                        ? ClientFiles.find(FileKind.TEXTURES, textureName(value.substring(0, bar), value.substring(bar + 1))) : null;
                if (file != null) {
                    load(entry, () -> Files.readAllBytes(file), false);
                } else {
                    entry.state = State.MISSING;
                }
            }
            default -> entry.state = State.FAILED;
        }
    }

    private static boolean downloadsAllowed(Entry entry) {
        if (!Theme.config(ClientConfig.DOWNLOAD_SKINS, true)) {
            entry.state = State.DISABLED;
            return false;
        }
        return true;
    }

    private static void loadFile(String name, Entry entry) {
        if (!AppearanceData.isSafeFileName(name)) {
            entry.state = State.FAILED;
            entry.detail = "bad file name";
            return;
        }
        Path path = ClientFiles.find(FileKind.SKINS, name);
        if (path != null) {
            load(entry, () -> Files.readAllBytes(path), true);
        } else {
            entry.state = State.MISSING;
        }
    }

    private static void load(Entry entry, Loader loader, boolean skin) {
        int generation = GENERATION.get();
        CompletableFuture.supplyAsync(() -> {
            try {
                return loader.load();
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor()).whenComplete((bytes, error) -> Minecraft.getInstance().execute(() -> {
            if (generation != GENERATION.get()) {
                return;
            }
            if (error != null) {
                Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                entry.state = State.FAILED;
                entry.detail = String.valueOf(cause.getMessage());
                return;
            }
            try {
                NativeImage image = skin ? SkinImage.decodeSkin(bytes) : SkinImage.decodeTexture(bytes);
                ResourceLocation id = YblkNpc.id("dynamic/" + (skin ? "skin_" : "texture_") + TEXTURE_IDS.incrementAndGet());
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
                entry.texture = id;
                entry.state = State.READY;
            } catch (IOException e) {
                entry.state = State.FAILED;
                entry.detail = String.valueOf(e.getMessage());
            }
        }));
    }

    /** Forgets every loaded skin and texture; they are loaded again from disk on next use. */
    public static void reload() {
        GENERATION.incrementAndGet();
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (Entry entry : ENTRIES.values()) {
            release(textures, entry.texture);
        }
        ENTRIES.clear();
    }

    /** Drops one skin file from the cache, e.g. after it was replaced by an import. */
    public static void invalidateFile(String name) {
        Entry entry = ENTRIES.remove("file:" + name);
        if (entry != null) {
            release(Minecraft.getInstance().getTextureManager(), entry.texture);
        }
    }

    /** Frees a texture this class made; built-in ones (from "res:" entries) belong to the game. */
    private static void release(TextureManager textures, @Nullable ResourceLocation texture) {
        if (texture != null && texture.getNamespace().equals(YblkNpc.MODID)) {
            textures.release(texture);
        }
    }

    public static void invalidateTexture(String entityType, String name) {
        Entry entry = ENTRIES.remove("tex:" + entityType + "|" + name);
        if (entry != null) {
            release(Minecraft.getInstance().getTextureManager(), entry.texture);
        }
    }

    /** New server, new chances: missing skins are requested again after reconnecting. */
    public static void onDisconnect() {
        ENTRIES.entrySet().removeIf(e -> e.getValue().state == State.MISSING);
    }

    /** A skin or texture arrived from the server: whatever was missing is looked up again. */
    public static void onFileReceived(FileKind kind, String name) {
        if (kind == FileKind.SKINS || kind == FileKind.TEXTURES) {
            ENTRIES.entrySet().removeIf(e -> e.getValue().state == State.MISSING);
        }
    }

    /** Sends a local skin file to the server so other players can get it. */
    public static void upload(String name) {
        ClientFiles.upload(FileKind.SKINS, name);
    }

    /** Sends an entity texture file to the server. */
    public static void uploadTexture(String entityType, String name) {
        ClientFiles.upload(FileKind.TEXTURES, textureName(entityType, name));
    }

    // ---- files -------------------------------------------------------------------------------------------------

    /** Skin files and those in up to two levels of subfolders, as relative names with '/'. */
    public static List<String> listSkinFiles() {
        return ClientFiles.list(FileKind.SKINS, "");
    }

    /** The subfolder of an entity type's textures, e.g. {@code minecraft/zombie}. */
    public static String textureSubfolder(String entityType) {
        ResourceLocation id = ResourceLocation.tryParse(entityType);
        return id == null ? "" : id.getNamespace() + "/" + id.getPath();
    }

    private static String textureName(String entityType, String name) {
        String sub = textureSubfolder(entityType);
        return sub.isEmpty() ? name : sub + "/" + name;
    }

    public static Path textureFolder(String entityType) {
        String sub = textureSubfolder(entityType);
        return ClientFolders.ensure(sub.isEmpty() ? ClientFolders.textures() : ClientFolders.textures().resolve(sub));
    }

    /** Textures of an entity type, as names relative to its own folder. */
    public static List<String> listTextureFiles(String entityType) {
        String prefix = textureSubfolder(entityType).isEmpty() ? "" : textureSubfolder(entityType) + "/";
        List<String> result = new ArrayList<>();
        for (String name : ClientFiles.list(FileKind.TEXTURES, textureSubfolder(entityType))) {
            if (name.startsWith(prefix) && AppearanceData.isSafeFileName(name.substring(prefix.length()))) {
                result.add(name.substring(prefix.length()));
            }
        }
        return result;
    }

    /** Copies an image into the folder under a safe name and returns that name. */
    public static String importFile(Path source, Path folder) throws IOException {
        String base = source.getFileName().toString().replaceAll("[^A-Za-z0-9_.\\- ]", "_");
        if (!base.toLowerCase(Locale.ROOT).endsWith(".png")) {
            base = base + ".png";
        }
        if (base.length() > 64) {
            base = base.substring(base.length() - 64);
        }
        byte[] data = Files.readAllBytes(source);
        if (SharedFiles.pngSize(data) == null) {
            throw new IOException("Not a PNG image");
        }
        Files.createDirectories(folder);
        Files.copy(source, folder.resolve(base), StandardCopyOption.REPLACE_EXISTING);
        return base;
    }
}
