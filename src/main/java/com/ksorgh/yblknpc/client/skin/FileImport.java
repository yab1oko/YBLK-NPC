package com.ksorgh.yblknpc.client.skin;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.function.Consumer;

/** Native "open file" dialog for importing images; runs off the render thread so the game keeps drawing. */
public final class FileImport {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean open;

    private FileImport() {
    }

    public static void pickPng(String title, Consumer<Path> onPicked) {
        pickFile(title, "*.png", "PNG", onPicked);
    }

    public static void pickFile(String title, String pattern, String description, Consumer<Path> onPicked) {
        if (open) {
            return;
        }
        open = true;
        Util.ioPool().execute(() -> {
            String result = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8(pattern));
                filters.flip();
                result = TinyFileDialogs.tinyfd_openFileDialog(title, null, filters, description, false);
            } catch (Throwable e) {
                LOGGER.warn("The file dialog could not be opened", e);
            } finally {
                open = false;
            }
            if (result != null) {
                Path path = Path.of(result);
                Minecraft.getInstance().execute(() -> onPicked.accept(path));
            }
        });
    }
}
