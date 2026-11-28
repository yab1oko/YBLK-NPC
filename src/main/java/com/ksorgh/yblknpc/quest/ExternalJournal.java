package com.ksorgh.yblknpc.quest;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.api.journal.JournalApi;
import com.ksorgh.yblknpc.api.journal.JournalEntry;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.network.NbtTransfer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Journal entries of addons on the server: collected from the providers addons register and sent to the player's
 * journal. Entry ids are namespaced, quest ids never contain ':', so a tracked id tells which one it is.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ExternalJournal {
    public static final String CHANNEL_SYNC = "journal_entries";
    private static final int MAX_ENTRIES = 256;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceLocation, JournalApi.Provider> PROVIDERS = new LinkedHashMap<>();

    private ExternalJournal() {
    }

    public static synchronized void register(ResourceLocation id, JournalApi.Provider provider) {
        if (PROVIDERS.containsKey(id)) {
            throw new IllegalStateException("Duplicate journal provider " + id);
        }
        PROVIDERS.put(id, provider);
    }

    private static synchronized List<JournalApi.Provider> providers() {
        return new ArrayList<>(PROVIDERS.values());
    }

    public static boolean isExternalId(String id) {
        return id.indexOf(':') > 0;
    }

    public static List<JournalEntry> collect(ServerPlayer player) {
        List<JournalEntry> entries = new ArrayList<>();
        for (JournalApi.Provider provider : providers()) {
            try {
                for (JournalEntry entry : provider.entries(player)) {
                    if (entries.size() < MAX_ENTRIES) {
                        entries.add(entry);
                    }
                }
            } catch (RuntimeException e) {
                LOGGER.error("A journal provider failed for {}", player.getGameProfile().getName(), e);
            }
        }
        return entries;
    }

    public static boolean isActive(ServerPlayer player, String id) {
        if (!isExternalId(id)) {
            return false;
        }
        for (JournalEntry entry : collect(player)) {
            if (entry.id().equals(id) && entry.isActive()) {
                return true;
            }
        }
        return false;
    }

    /** Sends the player's entries; a tracked entry that ended is no longer tracked. */
    public static void refresh(ServerPlayer player) {
        if (PROVIDERS.isEmpty()) {
            return;
        }
        List<JournalEntry> entries = collect(player);
        PlayerNpcData data = PlayerNpcData.get(player);
        String tracked = data.trackedQuest();
        if (isExternalId(tracked) && entries.stream().noneMatch(entry -> entry.id().equals(tracked) && entry.isActive())) {
            data.setTrackedQuest("");
        }
        ListTag list = new ListTag();
        entries.forEach(entry -> list.add(entry.save()));
        CompoundTag tag = new CompoundTag();
        tag.put("Entries", list);
        NbtTransfer.sendToPlayer(player, CHANNEL_SYNC, tag);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
        }
    }
}
