package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import java.util.*;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeModelEvents {
    @SubscribeEvent public static void started(ServerStartedEvent event) { ModelSharing.started(); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) ModelSharing.sendCatalog(player); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { ModelSharing.logout(event.getEntity().getUUID()); }

}
