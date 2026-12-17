package com.ksorgh.yblknpc.client.files;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.FileKind;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Images for the interface (dialog pictures, file picker previews): a user's {@code file:} PNG uploaded to the
 * GPU once, or a built-in texture by its resource id. Unknown or missing images give null.
 */
public final class ClientImages {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Image> LOADED = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static int counter;

    public record Image(ResourceLocation texture, int width, int height) {
    }

    private ClientImages() {
    }

    @Nullable
    public static Image get(FileKind kind, String id) {
        if (id.isEmpty()) {
            return null;
        }
        String key = kind.folder() + "|" + id;
        Image image = LOADED.get(key);
        if (image != null || FAILED.contains(key)) {
            return image;
        }
        String fileName = FileKind.fileName(id);
        image = fileName != null ? loadFile(kind, fileName) : loadResource(id);
        if (image != null) {
            LOADED.put(key, image);
        } else if (fileName == null || ClientFiles.find(kind, fileName) != null) {
            // Missing files may still arrive from the server, so only real failures are remembered.
            FAILED.add(key);
        }
        return image;
    }

    @Nullable
    private static Image loadFile(FileKind kind, String name) {
        Path file = ClientFiles.find(kind, name);
        if (file == null) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage pixels = NativeImage.read(in);
            ResourceLocation id = YblkNpc.id("dynamic/image_" + counter++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(pixels));
            return new Image(id, pixels.getWidth(), pixels.getHeight());
        } catch (IOException e) {
            LOGGER.warn("Could not load image {}", file, e);
            return null;
        }
    }

    @Nullable
    private static Image loadResource(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return null;
        }
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            return new Image(location, image.getWidth(), image.getHeight());
        } catch (IOException e) {
            return null;
        }
    }

    /** Forgets loaded images, e.g. after files changed; they load again on next use. */
    public static void reload() {
        for (Image image : LOADED.values()) {
            if (image.texture().getNamespace().equals(YblkNpc.MODID)) {
                Minecraft.getInstance().getTextureManager().release(image.texture());
            }
        }
        LOADED.clear();
        FAILED.clear();
    }

    public static void onFileReceived(FileKind kind, String name) {
        if (kind == FileKind.IMAGES) {
            FAILED.remove(kind.folder() + "|" + FileKind.FILE_PREFIX + name);
        }
    }
}
