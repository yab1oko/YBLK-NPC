package com.ksorgh.yblknpc.data;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.migration.LegacyMigration;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.network.NbtTransfer;

/** Attaches {@link PlayerNpcData} to players, keeps it across death and mirrors it to the client when it changes. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class PlayerDataEvents {
    public static final String CHANNEL_SYNC = "player_data";
    private static final ResourceLocation KEY = YblkNpc.id("player_data");

    private PlayerDataEvents() {
    }

    /** Mod bus. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.register(PlayerNpcData.class);
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(KEY, new Provider());
        }
    }

    /** Players saved by the version published under the earlier mod id keep their reputation, quests and money. */
    @SubscribeEvent
    public static void onLoadFromFile(PlayerEvent.LoadFromFile event) {
        LegacyMigration.migratePlayerData(event, KEY.getPath(), tag -> PlayerNpcData.get(event.getEntity()).load(tag));
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        original.reviveCaps();
        PlayerNpcData.get(event.getEntity()).copyFrom(PlayerNpcData.get(original));
        original.invalidateCaps();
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
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && PlayerNpcData.get(player).consumeDirty()) {
            sync(player);
        }
    }

    public static void sync(ServerPlayer player) {
        PlayerNpcData data = PlayerNpcData.get(player);
        data.consumeDirty();
        NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, data.clientTag());
    }

    private static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerNpcData data = new PlayerNpcData();
        private final LazyOptional<PlayerNpcData> optional = LazyOptional.of(() -> data);

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            return PlayerNpcData.CAPABILITY.orEmpty(capability, optional);
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.save();
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            data.load(tag);
        }
    }
}
