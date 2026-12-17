package com.ksorgh.yblknpc.script;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared scripts of the world ({@code data/yblk_npc_scripts.dat}): named condition/action lists that any NPC rule,
 * dialog or quest can run with the "run script" action, so common logic is written once.
 */
public final class ScriptLibrary extends SavedData {
    public static final String CHANNEL_LIST = "script_list";
    public static final String CHANNEL_INDEX = "script_index";
    public static final String CHANNEL_GET = "script_get";
    public static final String CHANNEL_ENTRY = "script_entry";
    public static final String CHANNEL_SAVE = "script_save";
    public static final String CHANNEL_DELETE = "script_delete";
    public static final int MAX_SCRIPTS = 512;
    private static final String DATA_NAME = "yblk_npc_scripts";
    private static final int MAX_DEPTH = 8;
    private static int depth;

    private final Map<String, Entry> scripts = new LinkedHashMap<>();

    public static final class Entry {
        public String id;
        public String title = "";
        public final List<CompoundTag> conditions = new ArrayList<>();
        public final List<CompoundTag> actions = new ArrayList<>();

        public Entry(String id) {
            this.id = id;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            tag.putString("Title", title);
            ListTag conditionList = new ListTag();
            conditions.forEach(condition -> conditionList.add(condition.copy()));
            tag.put("Conditions", conditionList);
            ListTag actionList = new ListTag();
            actions.forEach(action -> actionList.add(action.copy()));
            tag.put("Actions", actionList);
            return tag;
        }

        public static Entry load(CompoundTag tag) {
            Entry entry = new Entry(NbtUtil.getString(tag, "Id", "", 64));
            entry.title = NbtUtil.getString(tag, "Title", "", 96);
            entry.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 32));
            entry.actions.addAll(NbtUtil.getCompounds(tag, "Actions", 64));
            return entry;
        }
    }

    public static ScriptLibrary get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ScriptLibrary::new, (tag, registries) -> ScriptLibrary.load(tag),null), DATA_NAME);
    }

    private static ScriptLibrary load(CompoundTag tag) {
        ScriptLibrary library = new ScriptLibrary();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Scripts", MAX_SCRIPTS)) {
            Entry script = Entry.load(entry);
            if (isValidId(script.id)) {
                library.scripts.put(script.id, script);
            }
        }
        return library;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        scripts.values().forEach(script -> list.add(script.save()));
        tag.put("Scripts", list);
        return tag;
    }

    public static boolean isValidId(String id) {
        return id.matches("[a-z0-9_\\-]{1,64}");
    }

    @Nullable
    public Entry script(String id) {
        return scripts.get(id);
    }

    public Collection<Entry> all() {
        return scripts.values();
    }

    public void put(Entry entry) {
        if (scripts.containsKey(entry.id) || scripts.size() < MAX_SCRIPTS) {
            scripts.put(entry.id, entry);
            setDirty();
        }
    }

    public void remove(String id) {
        if (scripts.remove(id) != null) {
            setDirty();
        }
    }

    /** Runs a library script for the context if its conditions pass. */
    public static void run(String id, ActionContext context) {
        Entry entry = get(context.level().getServer()).script(id);
        if (entry == null || depth >= MAX_DEPTH) {
            return;
        }
        depth++;
        try {
            if (Conditions.testAll(entry.conditions, context)) {
                Actions.runAll(entry.actions, context);
            }
        } finally {
            depth--;
        }
    }

    public static ListTag indexList(MinecraftServer server) {
        ListTag list = new ListTag();
        for (Entry entry : get(server).all()) {
            CompoundTag item = new CompoundTag();
            item.putString("Id", entry.id);
            item.putString("Title", entry.title);
            list.add(item);
        }
        return list;
    }

    private static void sendIndex(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.put("Scripts", indexList(player.server));
        NbtTransfer.sendToPlayer(player, CHANNEL_INDEX, tag);
    }

    public static void init() {
        Actions.register(ActionType.of("run_script", List.of(Param.of("Script", Param.Kind.SCRIPT)),
                (cfg, ctx) -> run(cfg.getString("Script"), ctx)));
        NbtTransfer.registerServer(CHANNEL_LIST, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_GET, (player, tag) -> {
            Entry entry = get(player.server).script(tag.getString("Id"));
            if (NpcPermissions.canEdit(player) && entry != null) {
                CompoundTag response = new CompoundTag();
                response.put("Script", entry.save());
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
            Entry entry = Entry.load(tag.getCompound("Script"));
            if (isValidId(entry.id)) {
                ScriptLibrary library = get(player.server);
                String oldId = tag.getString("OldId");
                if (!oldId.isEmpty() && !oldId.equals(entry.id)) {
                    library.remove(oldId);
                }
                library.put(entry);
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                get(player.server).remove(tag.getString("Id"));
                sendIndex(player);
            }
        });
        NpcEditing.addContextProvider((player, context) -> context.put("Scripts", indexList(player.server)));
    }
}
