package com.ksorgh.yblknpc.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.action.Placeholders;
import com.ksorgh.yblknpc.data.DialogLinkData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcGesture;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.script.ScriptEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs conversations. The server decides which options a player sees (their conditions are checked here) and
 * re-checks everything when an option is chosen, so the client can never pick something it was not offered.
 */
public final class DialogService {
    public static final String CHANNEL_SHOW = "dialog_show";
    public static final String CHANNEL_CHOOSE = "dialog_choose";
    public static final String CHANNEL_CLOSE = "dialog_close";
    private static final double MAX_DISTANCE = 10.0;

    private record Session(int npcId, UUID npcUuid, String tree, String node, List<Integer> options) {
    }

    /** The conversation an NPC would start with a player: the tree and the line (empty: the tree's entry points). */
    public record Pick(DialogTree tree, String node) {
    }

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private DialogService() {
    }

    /** The last viewer leaving ends the pose. Page changes keep the same clock. */
    @Nullable
    public static net.minecraft.world.entity.player.Player conversationPartner(NpcEntity npc) {
        if (SESSIONS.isEmpty()) return null;
        for (var entry : SESSIONS.entrySet()) {
            var session = entry.getValue();
            if (session.npcId() != npc.getId() || !session.npcUuid().equals(npc.getUUID())) continue;
            var viewer = npc.level().getPlayerByUUID(entry.getKey());
            if (viewer != null && viewer.isAlive() && viewer.distanceToSqr(npc) <= MAX_DISTANCE * MAX_DISTANCE)
                return viewer;
        }
        return null;
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_CHOOSE, (player, tag) -> choose(player, tag.getInt("Option")));
        NbtTransfer.registerServer(CHANNEL_CLOSE, (player, tag) -> SESSIONS.remove(player.getUUID()));
        Actions.register(ActionType.of("open_dialog", List.of(Param.of("Dialog", Param.Kind.DIALOG), Param.text("Node", "")), (cfg, ctx) -> {
            if (ctx.player() != null && ctx.npc() != null) {
                open(ctx.player(), ctx.npc(), cfg.getString("Dialog"), cfg.getString("Node"));
            }
        }));
    }

    /**
     * Which of the NPC's dialogs starts for this player: the first one in its "Dialogs" tab whose conditions the
     * player meets and whose tree exists; null if none does.
     */
    @Nullable
    public static Pick pick(ServerPlayer player, NpcEntity npc) {
        ActionContext context = ActionContext.of(npc, player);
        for (DialogLinkData.Entry entry : npc.dialog().entries) {
            if (entry.dialog.isEmpty()) {
                continue;
            }
            DialogTree tree = DialogManager.get(player.server, entry.dialog);
            if (tree != null && Conditions.testAll(entry.conditions, context)) {
                return new Pick(tree, entry.node);
            }
        }
        return null;
    }

    /** The line a conversation begins at: the first entry point whose conditions are met, else the start line. */
    @Nullable
    public static DialogTree.Node entryNode(ServerPlayer player, NpcEntity npc, DialogTree tree) {
        ActionContext context = ActionContext.of(npc, player).with("dialog", tree.id);
        for (DialogTree.Entry entry : tree.entries) {
            DialogTree.Node node = tree.node(entry.node);
            if (node != null && Conditions.testAll(entry.conditions, context)) {
                return node;
            }
        }
        return tree.startNode();
    }

    /** Starts a conversation; returns false if the tree does not exist. */
    public static boolean open(ServerPlayer player, NpcEntity npc, String treeId, @Nullable String nodeId) {
        DialogTree tree = DialogManager.get(player.server, treeId);
        if (tree == null) {
            return false;
        }
        DialogTree.Node node = nodeId != null && !nodeId.isEmpty() ? tree.node(nodeId) : null;
        if (node == null) {
            node = entryNode(player, npc, tree);
        }
        if (node == null) {
            return false;
        }
        show(player, npc, tree, node);
        return true;
    }

    private static void show(ServerPlayer player, NpcEntity npc, DialogTree tree, DialogTree.Node node) {
        String language = com.ksorgh.yblknpc.platform.PlayerLanguage.get(player).toLowerCase(Locale.ROOT);
        ActionContext context = ActionContext.of(npc, player).with("dialog", tree.id).with("node", node.id);
        Actions.runAll(node.actions, context);
        if (context.isDialogClosed()) {
            close(player);
            return;
        }
        List<Integer> visible = new ArrayList<>();
        ListTag options = new ListTag();
        for (int i = 0; i < node.options.size(); i++) {
            DialogTree.Option option = node.options.get(i);
            boolean available = Conditions.testAll(option.conditions, context);
            if (!available && !option.showLocked) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putInt("Index", i);
            putText(entry, "Text", option.text.resolve(language, tree.language), context);
            entry.putBoolean("Locked", !available);
            options.add(entry);
            if (available) {
                visible.add(i);
            }
        }
        SESSIONS.put(player.getUUID(), new Session(npc.getId(), npc.getUUID(), tree.id, node.id, visible));
        CompoundTag tag = new CompoundTag();
        tag.putInt("Entity", npc.getId());
        String speaker = node.speaker.resolve(language, tree.language);
        if (speaker.isBlank()) {
            tag.putString("Speaker", npc.getDisplayName().getString());
        } else {
            putText(tag, "Speaker", speaker, context);
        }
        String text = node.text.resolve(language, tree.language);
        putText(tag, "Text", text, context);
        tag.put("Options", options);
        tag.put("Style", tree.style.toTag());
        DialogTree.Display display = tree.displayOf(node);
        NbtUtil.putEnum(tag, "Display", display);
        if (display == DialogTree.Display.IMAGE) {
            tag.putString("Image", tree.imageOf(node));
        }
        tag.putString("Voice", node.voice);
        tag.putFloat("VoiceVolume", node.voiceVolume);
        NbtTransfer.sendToPlayer(player, CHANNEL_SHOW, tag);
        if (node.gesture != NpcGesture.NONE) {
            npc.playGesture(node.gesture, node.gesture.ticksFor(text.length()));
        }
    }

    /** A text for the client: placeholders filled in, or a translation key the client looks up itself. */
    private static void putText(CompoundTag tag, String key, String value, ActionContext context) {
        String translationKey = LocalizedText.translationKey(value);
        if (translationKey != null) {
            tag.putString(key + "Key", translationKey);
            tag.putString(key, translationKey);
        } else {
            tag.putString(key, Placeholders.apply(LocalizedText.unescape(value), context));
        }
    }

    private static void choose(ServerPlayer player, int index) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.options().contains(index)) {
            return;
        }
        NpcEntity npc = NpcEditing.find(player.server, session.npcId(), null);
        DialogTree tree = DialogManager.get(player.server, session.tree());
        DialogTree.Node node = tree != null ? tree.node(session.node()) : null;
        if (npc == null || !npc.getUUID().equals(session.npcUuid()) || npc.level() != player.level()
                || node == null || index >= node.options.size() || npc.distanceToSqr(player) > MAX_DISTANCE * MAX_DISTANCE) {
            close(player);
            return;
        }
        DialogTree.Option option = node.options.get(index);
        ActionContext context = ActionContext.of(npc, player).with("dialog", tree.id).with("node", node.id).with("option", index);
        if (!Conditions.testAll(option.conditions, context)) {
            show(player, npc, tree, node);
            return;
        }
        PlayerNpcData.get(player).markRead(tree.id);
        SESSIONS.remove(player.getUUID());
        Actions.runAll(option.actions, context);
        ScriptEvents.onDialogOption(npc, player, tree.id, node.id, index);
        if (SESSIONS.containsKey(player.getUUID())) {
            // An action opened another dialog.
            return;
        }
        DialogTree.Node next = option.next.isEmpty() ? null : tree.node(option.next);
        if (context.isDialogClosed() || next == null) {
            close(player);
        } else {
            show(player, npc, tree, next);
        }
    }

    public static void close(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
        NbtTransfer.sendToPlayer(player, CHANNEL_CLOSE, new CompoundTag());
    }

    public static void forget(UUID player) {
        SESSIONS.remove(player);
    }
}
