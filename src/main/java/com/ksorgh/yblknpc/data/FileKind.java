package com.ksorgh.yblknpc.data;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Kinds of user files, each in its own folder under {@code yblk_npc/} (in the game directory on clients, in the
 * server directory on servers). Settings store a file as its name relative to that folder; sounds and images are
 * written as {@code file:<name>} to tell them apart from built-in resource ids.
 */
public enum FileKind {
    SKINS("skins", ".png", "npc_skins"),
    TEXTURES("textures", ".png", "npc_textures"),
    IMAGES("images", ".png", null),
    SOUNDS("sounds", ".ogg", null);

    public static final String FILE_PREFIX = "file:";

    private final String folder;
    private final String extension;
    @Nullable
    private final String legacyFolder;

    FileKind(String folder, String extension, @Nullable String legacyFolder) {
        this.folder = folder;
        this.extension = extension;
        this.legacyFolder = legacyFolder;
    }

    public String folder() {
        return folder;
    }

    public String extension() {
        return extension;
    }

    /** The folder name used before the files moved under {@code yblk_npc/}. */
    @Nullable
    public String legacyFolder() {
        return legacyFolder;
    }

    public static FileKind byId(String id) {
        for (FileKind kind : values()) {
            if (kind.folder.equals(id)) {
                return kind;
            }
        }
        return SKINS;
    }

    /** A plain relative name: letters, digits, spaces, dots, dashes, at most one subfolder, the kind's extension. */
    public boolean isSafeName(String name) {
        return name.length() <= 128 && name.toLowerCase(Locale.ROOT).endsWith(extension)
                && name.matches("[A-Za-z0-9_.\\- ]+(/[A-Za-z0-9_.\\- ]+){0,2}") && !name.contains("..");
    }

    public static boolean isFileId(String id) {
        return id.startsWith(FILE_PREFIX);
    }

    /** The file name of a {@code file:} id, or null for other ids. */
    @Nullable
    public static String fileName(String id) {
        return isFileId(id) ? id.substring(FILE_PREFIX.length()) : null;
    }
}
