package com.ksorgh.yblknpc.data;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.migration.LegacyMigration;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.network.NbtTransfer;

/** Attaches {@link PlayerNpcData} to players, keeps it across death and mirrors it to the client when it changes. */
@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class PlayerDataEvents {
    public static final String CHANNEL_SYNC = "player_data";
    private static final ResourceLocation KEY = YblkNpc.id("player_data");

    private PlayerDataEvents() {
    }

    /** Players saved by the version published under the earlier mod id keep their reputation, quests and money. */
    @SubscribeEvent
    public static void onLoadFromFile(PlayerEvent.LoadFromFile event) {
        LegacyMigration.migratePlayerData(event, KEY.getPath(), tag -> PlayerNpcData.get(event.getEntity()).load(tag));
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        PlayerNpcData.get(event.getEntity()).copyFrom(PlayerNpcData.get(original));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FactionManager.get(player.server).sendTo(player);
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NbtTransfer.forget(event.getEntity().getUUID());
        com.ksorgh.yblknpc.dialog.DialogService.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && PlayerNpcData.get(player).consumeDirty()) {
            sync(player);
        }
    }

    public static void sync(ServerPlayer player) {
        PlayerNpcData data = PlayerNpcData.get(player);
        data.consumeDirty();
        NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, data.clientTag());
    }
}
