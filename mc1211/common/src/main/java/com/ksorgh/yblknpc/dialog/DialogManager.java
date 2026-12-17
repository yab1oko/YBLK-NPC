package com.ksorgh.yblknpc.dialog;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.data.NbtJson;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * All dialog trees of the world, kept as {@code <world>/npc_data/dialogs/<id>.json} so they can also be edited by
 * hand, copied between worlds and put under version control. {@code /npc reload} re-reads them.
 */
public final class DialogManager {
    public static final String CHANNEL_LIST = "dialog_list";
    public static final String CHANNEL_INDEX = "dialog_index";
    public static final String CHANNEL_GET = "dialog_get";
    public static final String CHANNEL_TREE = "dialog_tree";
    public static final String CHANNEL_SAVE = "dialog_save";
    public static final String CHANNEL_DELETE = "dialog_delete";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, DialogTree> TREES = new LinkedHashMap<>();
    @Nullable
    private static MinecraftServer loadedFor;

    private DialogManager() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_LIST, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_GET, (player, tag) -> {
            DialogTree tree = get(player.server, tag.getString("Id"));
            if (NpcPermissions.canEdit(player) && tree != null) {
                CompoundTag response = new CompoundTag();
                response.put("Tree", tree.save());
                NbtTransfer.sendToPlayer(player, CHANNEL_TREE, response);
            }
        });
        NbtTransfer.registerServer(CHANNEL_SAVE, (player, tag) -> {
            if (!NpcPermissions.canEdit(player)) {
                NpcEditing.denyPermission(player);
                return;
            }
            if (!NpcPermissions.canSaveCommands(player, tag)) {
                NpcPermissions.denyCommands(player);
                return;
            }
            DialogTree tree = DialogTree.load(tag.getCompound("Tree"));
            if (DialogTree.isValidId(tree.id)) {
                String oldId = tag.getString("OldId");
                if (!oldId.isEmpty() && !oldId.equals(tree.id)) {
                    delete(player.server, oldId);
                }
                save(player.server, tree);
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                delete(player.server, tag.getString("Id"));
                sendIndex(player);
            }
        });
        NpcEditing.addContextProvider((player, context) -> context.put("Dialogs", indexList(player.server)));
    }

    private static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("npc_data").resolve("dialogs");
    }

    private static void ensureLoaded(MinecraftServer server) {
        if (loadedFor != server) {
            reload(server);
        }
    }

    /** Re-reads every dialog file of the world. */
    public static void reload(MinecraftServer server) {
        TREES.clear();
        loadedFor = server;
        Path folder = folder(server);
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    JsonElement json = JsonParser.parseReader(reader);
                    DialogTree tree = DialogTree.load(NbtJson.toNbt(json.getAsJsonObject()));
                    String name = file.getFileName().toString();
                    tree.id = name.substring(0, name.length() - 5);
                    if (DialogTree.isValidId(tree.id)) {
                        TREES.put(tree.id, tree);
                    }
                } catch (IOException | RuntimeException e) {
                    LOGGER.warn("Could not read dialog file {}", file, e);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Could not list dialogs in {}", folder, e);
        }
    }

    @Nullable
    public static DialogTree get(MinecraftServer server, String id) {
        ensureLoaded(server);
        return TREES.get(id);
    }

    public static Collection<DialogTree> all(MinecraftServer server) {
        ensureLoaded(server);
        return Collections.unmodifiableCollection(TREES.values());
    }

    public static void save(MinecraftServer server, DialogTree tree) {
        ensureLoaded(server);
        TREES.put(tree.id, tree);
        Path file = folder(server).resolve(tree.id + ".json");
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(NbtJson.toJson(tree.save()), writer);
            }
        } catch (IOException e) {
            LOGGER.error("Could not save dialog {}", file, e);
        }
    }

    public static void delete(MinecraftServer server, String id) {
        ensureLoaded(server);
        if (TREES.remove(id) != null) {
            try {
                Files.deleteIfExists(folder(server).resolve(id + ".json"));
            } catch (IOException e) {
                LOGGER.warn("Could not delete dialog {}", id, e);
            }
        }
    }

    /** Pretty JSON of a tree, as written to disk (also used for exporting). */
    public static String toJson(DialogTree tree) {
        return GSON.toJson(NbtJson.toJson(tree.save()));
    }

    private static ListTag indexList(MinecraftServer server) {
        ListTag list = new ListTag();
        for (DialogTree tree : all(server)) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Id", tree.id);
            entry.putString("Title", tree.title);
            list.add(entry);
        }
        return list;
    }

    public static void sendIndex(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.put("Dialogs", indexList(player.server));
        NbtTransfer.sendToPlayer(player, CHANNEL_INDEX, tag);
    }
}
