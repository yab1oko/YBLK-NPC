package com.ksorgh.yblknpc.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** All quests of the world, in {@code data/yblk_npc_quests.dat}. */
public final class QuestManager extends SavedData {
    public static final String CHANNEL_LIST = "quest_list";
    public static final String CHANNEL_INDEX = "quest_index";
    public static final String CHANNEL_GET = "quest_get";
    public static final String CHANNEL_ENTRY = "quest_entry";
    public static final String CHANNEL_SAVE = "quest_save";
    public static final String CHANNEL_DELETE = "quest_delete";
    public static final int MAX_QUESTS = 2048;
    private static final String DATA_NAME = "yblk_npc_quests";

    private final Map<String, Quest> quests = new LinkedHashMap<>();

    public static QuestManager get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(QuestManager::new, (tag, registries) -> QuestManager.load(tag),null), DATA_NAME);
    }

    private static QuestManager load(CompoundTag tag) {
        QuestManager manager = new QuestManager();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Quests", MAX_QUESTS)) {
            Quest quest = Quest.load(entry);
            if (Quest.isValidId(quest.id)) {
                manager.quests.put(quest.id, quest);
            }
        }
        return manager;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        quests.values().forEach(quest -> list.add(quest.save()));
        tag.put("Quests", list);
        return tag;
    }

    @Nullable
    public Quest quest(String id) {
        return quests.get(id);
    }

    public Collection<Quest> all() {
        return quests.values();
    }

    public void put(Quest quest) {
        if (quests.containsKey(quest.id) || quests.size() < MAX_QUESTS) {
            quests.put(quest.id, quest);
            setDirty();
        }
    }

    public void remove(String id) {
        if (quests.remove(id) != null) {
            setDirty();
        }
    }

    public static ListTag indexList(MinecraftServer server) {
        ListTag list = new ListTag();
        for (Quest quest : get(server).all()) {
            CompoundTag item = new CompoundTag();
            item.putString("Id", quest.id);
            item.putString("Title", quest.title);
            list.add(item);
        }
        return list;
    }

    private static void sendIndex(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.put("Quests", indexList(player.server));
        NbtTransfer.sendToPlayer(player, CHANNEL_INDEX, tag);
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_LIST, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_GET, (player, tag) -> {
            Quest quest = get(player.server).quest(tag.getString("Id"));
            if (NpcPermissions.canEdit(player) && quest != null) {
                CompoundTag response = new CompoundTag();
                response.put("Quest", quest.save());
                NbtTransfer.sendToPlayer(player, CHANNEL_ENTRY, response);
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
            Quest quest = Quest.load(tag.getCompound("Quest"));
            if (Quest.isValidId(quest.id)) {
                QuestManager manager = get(player.server);
                String oldId = tag.getString("OldId");
                if (!oldId.isEmpty() && !oldId.equals(quest.id)) {
                    manager.remove(oldId);
                }
                manager.put(quest);
                sendIndex(player);
                QuestService.resendLogs(player.server);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                get(player.server).remove(tag.getString("Id"));
                sendIndex(player);
                QuestService.resendLogs(player.server);
            }
        });
        NpcEditing.addContextProvider((player, context) -> context.put("Quests", indexList(player.server)));
    }
}
