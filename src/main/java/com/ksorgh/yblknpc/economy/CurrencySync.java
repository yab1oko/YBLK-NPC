package com.ksorgh.yblknpc.economy;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

/**
 * Keeps every client's idea of the currency (for showing prices and balances) in line with the server's config, and
 * lets admins change the currency in game: {@code currency_set} with the item (and whether its NBT must match) and
 * whether money rewards are handed out as items. Changes are written to the server config.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class CurrencySync {
    public static final String CHANNEL_SYNC = "currency_sync";
    public static final String CHANNEL_SET = "currency_set";
    private static final Logger LOGGER = LogUtils.getLogger();

    private CurrencySync() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_SET, CurrencySync::set);
    }

    private static void set(ServerPlayer player, CompoundTag tag) {
        if (!NpcPermissions.canEdit(player)) {
            player.displayClientMessage(Lang.msg("no_permission").withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack stack = NbtUtil.getItem(tag, "Item");
        boolean coin = tag.getBoolean("Coin") || stack.isEmpty();
        ResourceLocation id = coin ? null : ForgeRegistries.ITEMS.getKey(stack.getItem());
        ServerConfig.CURRENCY_ITEM.set(id != null ? id.toString() : "");
        ServerConfig.CURRENCY_NBT.set(!coin && tag.getBoolean("MatchNbt") && stack.hasTag() ? stack.getTag().toString() : "");
        ServerConfig.CURRENCY_AS_ITEMS.set(tag.getBoolean("AsItems"));
        ServerConfig.SPEC.save();
        LOGGER.info("{} set the currency to {} (NBT: {}, rewards as items: {})", player.getGameProfile().getName(),
                Currency.item(), ServerConfig.CURRENCY_NBT.get(), ServerConfig.CURRENCY_AS_ITEMS.get());
        player.displayClientMessage(Lang.msg("currency.changed", Currency.stack(1).getHoverName()).withStyle(ChatFormatting.GREEN), true);
        broadcast(player.server);
    }

    private static CompoundTag tag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Item", ServerConfig.CURRENCY_ITEM.get());
        tag.putString("Nbt", ServerConfig.CURRENCY_NBT.get());
        tag.putBoolean("AsItems", ServerConfig.CURRENCY_AS_ITEMS.get());
        return tag;
    }

    public static void sendTo(ServerPlayer player) {
        NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, tag());
    }

    public static void broadcast(MinecraftServer server) {
        CompoundTag tag = tag();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, tag);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendTo(player);
        }
    }

    /** Mod bus: the server config file was edited by hand. */
    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getConfig().getType() == ModConfig.Type.SERVER && event.getConfig().getModId().equals(YblkNpc.MODID) && server != null) {
            server.execute(() -> broadcast(server));
        }
    }
}
