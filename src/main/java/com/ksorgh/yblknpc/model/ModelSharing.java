package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Explicit server catalog + on-demand bounded asset transfer over the existing chunked NBT channel. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ModelSharing {
    public static final String CATALOG = "model_catalog", REQUEST = "model_request", DATA = "model_data", RELOAD = "model_reload";
    private static ModelLibrary.Scan library = new ModelLibrary.Scan(Map.of(), Map.of());
    private static final Map<UUID, Long> LAST_REQUEST = new HashMap<>();
    private ModelSharing() { }

    @org.jetbrains.annotations.Nullable
    public static ModelDefinition serverModel(String id) {
        var pack = library.models().get(id);
        return pack == null ? null : pack.model();
    }

    public static int limit() {
        try { return Math.min(ModelLibrary.HARD_LIMIT, ServerConfig.MAX_MODEL_KB.get() * 1024); }
        catch (IllegalStateException exception) { return 2 * 1024 * 1024; }
    }

    public static void init() {
        NbtTransfer.registerServer(REQUEST, (player, tag) -> {
            String id = tag.getString("Id"); var pack = library.models().get(id);
            long now = player.serverLevel().getGameTime();
            if (!ServerConfig.SHARE_MODELS.get() || pack == null || now - LAST_REQUEST.getOrDefault(player.getUUID(), -100L) < 2) return;
            LAST_REQUEST.put(player.getUUID(), now);
            CompoundTag data = new CompoundTag(); data.putString("Id", id); data.putString("Hash", pack.hash());
            ListTag files = new ListTag(); pack.files().forEach((name, bytes) -> {
                CompoundTag file = new CompoundTag(); file.putString("Name", name); file.putByteArray("Bytes", bytes); files.add(file);
            });
            data.put("Files", files); NbtTransfer.sendToPlayer(player, DATA, data);
        });
        NbtTransfer.registerServer(RELOAD, (player, tag) -> {
            if (!NpcPermissions.canEdit(player)) return;
            reload(); player.server.getPlayerList().getPlayers().forEach(ModelSharing::sendCatalog);
        });
    }

    public static void reload() { library = ModelLibrary.scan(ModelLibrary.folder(), limit()); }

    @SubscribeEvent public static void started(ServerStartedEvent event) { LAST_REQUEST.clear(); reload(); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) sendCatalog(player); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { LAST_REQUEST.remove(event.getEntity().getUUID()); }

    public static void sendCatalog(ServerPlayer player) {
        CompoundTag tag = new CompoundTag(); ListTag models = new ListTag();
        library.models().values().forEach(pack -> { CompoundTag model = new CompoundTag(); model.putString("Id",pack.id()); model.putString("Name",pack.model().displayName); model.putString("Hash",pack.hash()); models.add(model); });
        tag.put("Models", models); tag.putBoolean("Share", ServerConfig.SHARE_MODELS.get());
        NbtTransfer.sendToPlayer(player, CATALOG, tag);
    }
}
