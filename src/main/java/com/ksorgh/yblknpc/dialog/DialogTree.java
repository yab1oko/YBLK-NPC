package com.ksorgh.yblknpc.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcGesture;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A conversation: nodes with an NPC line and player responses; each response runs actions and leads to another
 * node or ends the conversation. Texts can be translated ({@link LocalizedText}); each line can show the NPC model,
 * an image or nothing, play a gesture and a voice-over. Stored as one JSON file per tree.
 */
public final class DialogTree {
    public static final int MAX_NODES = 128;
    public static final int MAX_ENTRIES = 16;

    /** What the dialog screen shows above the text. INHERIT (lines only) uses the tree's choice. */
    public enum Display { INHERIT, MODEL, IMAGE, NONE }

    public String id;
    public String title;
    public String start = "";
    /** Language of the base texts; players with another language see translations where there are some. */
    public String language = "en_us";
    public Display display = Display.MODEL;
    public final DialogStyle style = new DialogStyle();
    /** Image id ({@code file:<name>} or a resource id) for {@link Display#IMAGE}. */
    public String image = "";
    public final Map<String, Node> nodes = new LinkedHashMap<>();
    /**
     * Where the conversation begins, tried in order: the first entry whose conditions the player meets picks the
     * line (for example "quest ready to turn in" → the turn-in line). Without a match it begins at {@link #start}.
     */
    public final List<Entry> entries = new ArrayList<>();

    public DialogTree(String id, String title) {
        this.id = id;
        this.title = title;
    }

    public static final class Node {
        public String id;
        /** Shown instead of the NPC's name when not empty. */
        public LocalizedText speaker = new LocalizedText();
        public LocalizedText text = new LocalizedText();
        public Display display = Display.INHERIT;
        public String image = "";
        public NpcGesture gesture = NpcGesture.NONE;
        /** Sound id played to the player while the line is shown. */
        public String voice = "";
        /** Loudness of the voice-over, 0..2 (1 = as recorded). */
        public float voiceVolume = 1.0F;
        /** Position on the editor canvas. */
        public int x;
        public int y;
        public final List<CompoundTag> actions = new ArrayList<>();
        public final List<Option> options = new ArrayList<>();

        public Node(String id) {
            this.id = id;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            speaker.save(tag, "Speaker");
            text.save(tag, "Text");
            NbtUtil.putEnum(tag, "Display", display);
            tag.putString("Image", image);
            NbtUtil.putEnum(tag, "Gesture", gesture);
            tag.putString("Voice", voice);
            tag.putFloat("VoiceVolume", voiceVolume);
            tag.putInt("X", x);
            tag.putInt("Y", y);
            tag.put("Actions", list(actions));
            ListTag list = new ListTag();
            for (Option option : options) {
                list.add(option.save());
            }
            tag.put("Options", list);
            return tag;
        }

        static Node load(CompoundTag tag) {
            Node node = new Node(NbtUtil.getString(tag, "Id", "start", 48));
            node.speaker = LocalizedText.load(tag, "Speaker", 64);
            node.text = LocalizedText.load(tag, "Text", 4096);
            node.display = NbtUtil.getEnum(tag, "Display", Display.INHERIT);
            node.image = NbtUtil.getString(tag, "Image", "", 256);
            node.gesture = NbtUtil.getEnum(tag, "Gesture", NpcGesture.NONE);
            node.voice = NbtUtil.getString(tag, "Voice", "", 256);
            node.voiceVolume = NbtUtil.getFloat(tag, "VoiceVolume", 1.0F, 0.0F, 2.0F);
            node.x = tag.getInt("X");
            node.y = tag.getInt("Y");
            node.actions.addAll(NbtUtil.getCompounds(tag, "Actions", 32));
            for (CompoundTag option : NbtUtil.getCompounds(tag, "Options", 16)) {
                node.options.add(Option.load(option));
            }
            return node;
        }
    }

    /** An entry point: a line and the conditions under which the conversation begins there. */
    public static final class Entry {
        public String node = "";
        public final List<CompoundTag> conditions = new ArrayList<>();

        public Entry() {
        }

        public Entry(String node, CompoundTag... conditions) {
            this.node = node;
            this.conditions.addAll(List.of(conditions));
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Node", node);
            tag.put("Conditions", list(conditions));
            return tag;
        }

        static Entry load(CompoundTag tag) {
            Entry entry = new Entry();
            entry.node = NbtUtil.getString(tag, "Node", "", 48);
            entry.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 16));
            return entry;
        }
    }

    public static final class Option {
        public LocalizedText text = new LocalizedText();
        public final List<CompoundTag> conditions = new ArrayList<>();
        public final List<CompoundTag> actions = new ArrayList<>();
        /** Next node id; empty ends the conversation. */
        public String next = "";
        /** Show the option greyed out instead of hiding it when its conditions fail. */
        public boolean showLocked;

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            text.save(tag, "Text");
            tag.put("Conditions", list(conditions));
            tag.put("Actions", list(actions));
            tag.putString("Next", next);
            tag.putBoolean("ShowLocked", showLocked);
            return tag;
        }

        static Option load(CompoundTag tag) {
            Option option = new Option();
            option.text = LocalizedText.load(tag, "Text", 512);
            option.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 16));
            option.actions.addAll(NbtUtil.getCompounds(tag, "Actions", 32));
            option.next = NbtUtil.getString(tag, "Next", "", 48);
            option.showLocked = tag.getBoolean("ShowLocked");
            return option;
        }
    }

    private static ListTag list(List<CompoundTag> tags) {
        ListTag list = new ListTag();
        for (CompoundTag tag : tags) {
            list.add(tag.copy());
        }
        return list;
    }

    /** The line's own display mode, or the tree's when the line inherits it. */
    public Display displayOf(Node node) {
        return node.display == Display.INHERIT ? display : node.display;
    }

    public String imageOf(Node node) {
        return node.display == Display.IMAGE && !node.image.isEmpty() ? node.image : image;
    }

    @Nullable
    public Node node(String nodeId) {
        return nodes.get(nodeId);
    }

    @Nullable
    public Node startNode() {
        Node node = nodes.get(start);
        return node != null ? node : nodes.values().stream().findFirst().orElse(null);
    }

    /** The entry point of a line, if it is one. */
    @Nullable
    public Entry entryOf(String nodeId) {
        return entries.stream().filter(entry -> entry.node.equals(nodeId)).findFirst().orElse(null);
    }

    /** Whether any condition or action of the dialog refers to the quest, so the dialog itself deals with it. */
    public boolean mentionsQuest(String questId) {
        for (Entry entry : entries) {
            if (mentions(entry.conditions, questId)) {
                return true;
            }
        }
        for (Node node : nodes.values()) {
            if (mentions(node.actions, questId)) {
                return true;
            }
            for (Option option : node.options) {
                if (mentions(option.conditions, questId) || mentions(option.actions, questId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean mentions(List<CompoundTag> tags, String questId) {
        return tags.stream().anyMatch(tag -> tag.getString("Quest").equals(questId));
    }

    /** A node id not used yet, like node_3. */
    public String freeNodeId() {
        int i = nodes.size() + 1;
        while (nodes.containsKey("node_" + i)) {
            i++;
        }
        return "node_" + i;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        tag.putString("Title", title);
        tag.putString("Start", start);
        tag.putString("Language", language);
        tag.put("Style", style.toTag());
        NbtUtil.putEnum(tag, "Display", display == Display.INHERIT ? Display.MODEL : display);
        tag.putString("Image", image);
        ListTag list = new ListTag();
        for (Node node : nodes.values()) {
            list.add(node.save());
        }
        tag.put("Nodes", list);
        ListTag entryList = new ListTag();
        for (Entry entry : entries) {
            entryList.add(entry.save());
        }
        tag.put("Entries", entryList);
        return tag;
    }

    public static DialogTree load(CompoundTag tag) {
        DialogTree tree = new DialogTree(NbtUtil.getString(tag, "Id", "dialog", 64), NbtUtil.getString(tag, "Title", "", 96));
        tree.start = NbtUtil.getString(tag, "Start", "", 48);
        tree.style.load(tag.getCompound("Style"));
        tree.display = NbtUtil.getEnum(tag, "Display", Display.MODEL);
        if (tree.display == Display.INHERIT) {
            tree.display = Display.MODEL;
        }
        tree.image = NbtUtil.getString(tag, "Image", "", 256);
        for (CompoundTag node : NbtUtil.getCompounds(tag, "Nodes", MAX_NODES)) {
            Node loaded = Node.load(node);
            tree.nodes.put(loaded.id, loaded);
        }
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Entries", MAX_ENTRIES)) {
            tree.entries.add(Entry.load(entry));
        }
        String language = NbtUtil.getString(tag, "Language", "", 16);
        if (LocalizedText.isLanguageCode(language)) {
            tree.language = language;
        } else {
            // Trees from before translations: their texts are in whatever language the author wrote them.
            boolean russian = tree.nodes.values().stream().anyMatch(node -> node.text.containsCyrillic());
            tree.language = russian ? "ru_ru" : "en_us";
        }
        return tree;
    }

    /** Ids are file names, so they are restricted to a safe alphabet. */
    public static boolean isValidId(String id) {
        return id.matches("[a-z0-9_\\-]{1,64}");
    }
}
