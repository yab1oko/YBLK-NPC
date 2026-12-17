package com.ksorgh.yblknpc.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import com.ksorgh.yblknpc.api.dialog.DialogApi;
import com.ksorgh.yblknpc.api.journal.JournalApi;
import com.ksorgh.yblknpc.api.role.RoleApi;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.SectionData;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Entry point of YBLK NPC's API for addons. Everything addons need goes through here: roles, dialog actions,
 * conditions and templates, journal entries, NPCs and templates, trade offers, the currency and who may edit NPCs.
 * Client-side extensions of the NPC editor are in {@link com.ksorgh.yblknpc.api.client.YblkNpcClientApi}.
 *
 * <p>Register everything during mod setup, in {@code FMLCommonSetupEvent#enqueueWork} (common parts, on both sides)
 * and {@code FMLClientSetupEvent#enqueueWork} (editor extensions), before any world loads. Declare a dependency on
 * {@code yblk_npc} with the version range {@code [1.0,)}; check {@link #API_VERSION} for newer additions.</p>
 */
public final class YblkNpcApi {
    /** Additive API revision: 6 adds portable bundles, schedules, memory and companion dialog actions. */
    public static final int API_VERSION = 6;

    private YblkNpcApi() {
    }

    public static RoleApi roles() {
        return RoleApi.INSTANCE;
    }

    public static DialogApi dialogs() {
        return DialogApi.INSTANCE;
    }

    public static JournalApi journal() {
        return JournalApi.INSTANCE;
    }

    public static NpcApi npcs() {
        return NpcApi.INSTANCE;
    }

    public static TradeApi trades() {
        return TradeApi.INSTANCE;
    }

    public static EconomyApi economy() {
        return EconomyApi.INSTANCE;
    }

    /** Whether the player may edit NPCs (YBLK NPC's permission settings). Server side only. */
    public static boolean canEdit(Player player) {
        return NpcPermissions.canEdit(player);
    }

    /**
     * Adds data of the addon's own to every NPC: the NPC editor loads it with the NPC's settings and sends it back when
     * the player saves (the applier runs on the server, after the permission check). The admin panel can copy it
     * between NPCs like the editor's tabs.
     *
     * @param id       namespaced, e.g. {@code my_addon:shop}
     * @param labelKey translation key of its name in the admin panel
     */
    public static <T extends SectionData> void registerNpcSection(String id, String labelKey, Supplier<T> factory,
                                                                  Function<NpcEntity, T> reader, NpcSections.Applier<T> applier) {
        NpcSections.registerAddon(id, labelKey, factory, reader, applier);
    }

    /** Adds data sent along whenever a player opens the NPC editor (read it from the editor context on the client). */
    public static void addEditorContext(BiConsumer<ServerPlayer, CompoundTag> provider) {
        NpcEditing.addContextProvider(provider);
    }

    /** Called on the server after a player saved NPC settings (in the editor or by copying tabs in the admin panel). */
    public static void onEditorSave(EditorSaveListener listener) {
        NpcEditing.addSaveListener(listener::onSaved);
    }

    @FunctionalInterface
    public interface EditorSaveListener {
        /** @param sections ids of the sections that were saved */
        void onSaved(ServerPlayer editor, NpcEntity npc, Set<String> sections);
    }
}
