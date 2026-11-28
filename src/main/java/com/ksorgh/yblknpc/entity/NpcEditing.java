package com.ksorgh.yblknpc.entity;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Server side of the NPC editor: sends the NPC's sections to an editor and applies what it saves. */
public final class NpcEditing {
    public static final String CHANNEL_OPEN = "open_editor";
    public static final String CHANNEL_SAVE = "save_npc";
    public static final String CHANNEL_SAVED = "editor_saved";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<BiConsumer<ServerPlayer, CompoundTag>> CONTEXT_PROVIDERS = new ArrayList<>();
    private static final List<SaveListener> SAVE_LISTENERS = new ArrayList<>();

    /** Told after edited sections were applied to an NPC (by the editor or the admin panel's tab copy). */
    @FunctionalInterface
    public interface SaveListener {
        void onSaved(ServerPlayer editor, NpcEntity npc, Set<String> sections);
    }

    private NpcEditing() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_SAVE, NpcEditing::handleSave);
        addContextProvider((player, context) -> {
            context.putDouble("MinScale", ServerConfig.MIN_NPC_SCALE.get());
            context.putDouble("MaxScale", Math.max(ServerConfig.MIN_NPC_SCALE.get(), ServerConfig.MAX_NPC_SCALE.get()));
            context.putDouble("MaxHealthLimit", com.ksorgh.yblknpc.entity.NpcHealth.limit());
        });
    }

    /**
     * Global data the editor needs to show choices (faction list, dialogs, quests…) is collected from providers
     * registered by the systems that own it.
     */
    public static void addContextProvider(BiConsumer<ServerPlayer, CompoundTag> provider) {
        CONTEXT_PROVIDERS.add(provider);
    }

    public static synchronized void addSaveListener(SaveListener listener) {
        SAVE_LISTENERS.add(listener);
    }

    /** Runs the save listeners; called once all sections of a save are applied. */
    public static void afterSave(ServerPlayer editor, NpcEntity npc, Set<String> sections) {
        List<SaveListener> listeners;
        synchronized (NpcEditing.class) {
            listeners = List.copyOf(SAVE_LISTENERS);
        }
        for (SaveListener listener : listeners) {
            try {
                listener.onSaved(editor, npc, sections);
            } catch (RuntimeException e) {
                LOGGER.error("An NPC save listener failed for {}", npc.getStringUUID(), e);
            }
        }
    }

    public static void open(ServerPlayer player, NpcEntity npc) {
        if (!NpcPermissions.canEdit(player)) {
            denyPermission(player);
            return;
        }
        CompoundTag payload = new CompoundTag();
        payload.putInt("Entity", npc.getId());
        payload.putUUID("Uuid", npc.getUUID());
        payload.put("Sections", NpcSections.writeAll(npc));
        CompoundTag context = new CompoundTag();
        for (BiConsumer<ServerPlayer, CompoundTag> provider : CONTEXT_PROVIDERS) {
            provider.accept(player, context);
        }
        payload.put("Context", context);
        NbtTransfer.sendToPlayer(player, CHANNEL_OPEN, payload);
    }

    private static void handleSave(ServerPlayer player, CompoundTag payload) {
        if (!NpcPermissions.canEdit(player)) {
            denyPermission(player);
            return;
        }
        if (!NpcPermissions.canSaveCommands(player, payload)) {
            NpcPermissions.denyCommands(player);
            return;
        }
        NpcEntity npc = find(player.server, payload.getInt("Entity"),
                payload.hasUUID("Uuid") ? payload.getUUID("Uuid") : null);
        if (npc == null) {
            player.displayClientMessage(Lang.msg("editor.npc_gone").withStyle(ChatFormatting.RED), true);
            return;
        }
        CompoundTag sections = payload.getCompound("Sections");
        for (String id : sections.getAllKeys().stream().sorted(java.util.Comparator.comparingInt(id ->
                id.equals(NpcSections.APPEARANCE) ? 0 : id.equals(NpcSections.STATS) ? 2 : 1)).toList()) {
            if (sections.contains(id, Tag.TAG_COMPOUND)) {
                NpcSections.apply(npc, id, sections.getCompound(id), player);
            }
        }
        afterSave(player, npc, Set.copyOf(sections.getAllKeys()));
        LOGGER.debug("{} edited NPC {} ({}): {}", player.getGameProfile().getName(), npc.getName().getString(),
                npc.getStringUUID(), sections.getAllKeys());
        LOGGER.debug("NPC HP after save: {} / {}; attribute base {}", npc.getHealth(), npc.getMaxHealth(), npc.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue());
        if (!payload.getBoolean("Close")) {
            CompoundTag response = new CompoundTag();
            response.putInt("Entity", npc.getId());
            response.put("Sections", NpcSections.writeAll(npc));
            NbtTransfer.sendToPlayer(player, CHANNEL_SAVED, response);
        }
    }

    /** Finds a loaded NPC by network id, falling back to its UUID in every dimension. */
    @Nullable
    public static NpcEntity find(MinecraftServer server, int entityId, @Nullable UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(entityId);
            if (entity instanceof NpcEntity npc && (uuid == null || npc.getUUID().equals(uuid))) {
                return npc;
            }
        }
        if (uuid != null) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(uuid) instanceof NpcEntity npc) {
                    return npc;
                }
            }
        }
        return null;
    }

    public static void denyPermission(ServerPlayer player) {
        player.displayClientMessage(Lang.msg("no_permission").withStyle(ChatFormatting.RED), true);
    }
}
