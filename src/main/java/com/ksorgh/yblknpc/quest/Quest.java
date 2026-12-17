package com.ksorgh.yblknpc.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.ArrayList;
import java.util.List;

/** A quest definition: what to do, what it takes to start and what it gives. Player progress lives elsewhere. */
public final class Quest {
    public static final int MAX_OBJECTIVES = 8;
    public static final int MAX_REWARD_ITEMS = 6;

    public enum Repeat { ONCE, REPEATABLE, DAILY }

    public enum ObjectiveType { KILL, ITEM, TALK, LOCATION, MANUAL }

    public static final class Objective {
        public ObjectiveType type = ObjectiveType.KILL;
        /** Custom description; empty for a generated one. */
        public String text = "";
        /** KILL: entity type id; TALK: NPC name. */
        public String target = "";
        /** KILL: only victims with this name count (empty = any). */
        public String name = "";
        public ItemStack item = ItemStack.EMPTY;
        /** ITEM: the items are taken when the quest is turned in. */
        public boolean consume = true;
        public int count = 1;
        public double x;
        public double y = 64;
        public double z;
        public double radius = 5;
        public String dimension = "minecraft:overworld";

        /** How much progress completes the objective. */
        public int required() {
            return switch (type) {
                case KILL, ITEM, MANUAL -> Math.max(1, count);
                case TALK, LOCATION -> 1;
            };
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putEnum(tag, "Type", type);
            tag.putString("Text", text);
            tag.putString("Target", target);
            tag.putString("Name", name);
            NbtUtil.putItem(tag, "Item", item);
            tag.putBoolean("Consume", consume);
            tag.putInt("Count", count);
            tag.putDouble("X", x);
            tag.putDouble("Y", y);
            tag.putDouble("Z", z);
            tag.putDouble("Radius", radius);
            tag.putString("Dimension", dimension);
            return tag;
        }

        public static Objective load(CompoundTag tag) {
            Objective objective = new Objective();
            objective.type = NbtUtil.getEnum(tag, "Type", ObjectiveType.KILL);
            objective.text = NbtUtil.getString(tag, "Text", "", 256);
            objective.target = NbtUtil.getString(tag, "Target", "", 128);
            objective.name = NbtUtil.getString(tag, "Name", "", 64);
            objective.item = NbtUtil.getItem(tag, "Item");
            objective.consume = NbtUtil.getBool(tag, "Consume", true);
            objective.count = NbtUtil.getInt(tag, "Count", 1, 1, 100000);
            objective.x = NbtUtil.getDouble(tag, "X", 0, -3.0E7, 3.0E7);
            objective.y = NbtUtil.getDouble(tag, "Y", 64, -2048, 2048);
            objective.z = NbtUtil.getDouble(tag, "Z", 0, -3.0E7, 3.0E7);
            objective.radius = NbtUtil.getDouble(tag, "Radius", 5, 1, 512);
            objective.dimension = NbtUtil.getString(tag, "Dimension", "minecraft:overworld", 128);
            return objective;
        }
    }

    public String id;
    public String title = "";
    public String category = "";
    public String description = "";
    public String completionText = "";
    /** Completes by itself when the objectives are done instead of being turned in. */
    public boolean autoComplete;
    public enum TurnIn { NPC, BOARD, AUTO }
    // A missing destination in older data follows the original source of the quest.
    private TurnIn destination;
    public String recipient = "";

    public TurnIn turnIn() {
        if (autoComplete) return TurnIn.AUTO;
        if (destination != null) return destination;
        return category.equals("board") || category.equals("board_radiant") ? TurnIn.BOARD : TurnIn.NPC;
    }

    public void setTurnIn(TurnIn value) {
        autoComplete = value == TurnIn.AUTO;
        destination = autoComplete ? null : value;
    }

    public boolean boardOnly() { return turnIn() == TurnIn.BOARD; }

    public net.minecraft.network.chat.Component returnLabel() {
        return switch (turnIn()) {
            case BOARD -> com.ksorgh.yblknpc.util.Lang.gui("quest.return.board");
            case AUTO -> com.ksorgh.yblknpc.util.Lang.gui("quest.return.auto");
            case NPC -> recipient.isBlank() ? com.ksorgh.yblknpc.util.Lang.gui("quest.return.npc")
                : com.ksorgh.yblknpc.util.Lang.gui("quest.return.named",recipient);
        };
    }
    public boolean abandonable = true;
    public Repeat repeat = Repeat.ONCE;
    /** REPEATABLE: minutes before the quest can be taken again. */
    public int cooldownMinutes;
    /** Quest started automatically when this one is completed. */
    public String next = "";
    public final List<CompoundTag> conditions = new ArrayList<>();
    public final List<Objective> objectives = new ArrayList<>();
    public final List<ItemStack> rewardItems = new ArrayList<>();
    public final List<ItemStack> choiceRewards = new ArrayList<>();
    public int choiceCount;
    public int rewardXp;
    public long rewardMoney;
    public final List<CompoundTag> rewardActions = new ArrayList<>();

    public Quest(String id) {
        this.id = id;
    }

    public static boolean isValidId(String id) {
        return id.matches("[a-z0-9_\\-]{1,64}");
    }

    public String displayTitle() {
        return title.isBlank() ? id : title;
    }

    /** Minimum milliseconds between two completions, or -1 if the quest cannot be repeated. */
    public long cooldownMillis() {
        return switch (repeat) {
            case ONCE -> -1L;
            case REPEATABLE -> cooldownMinutes * 60_000L;
            case DAILY -> 24L * 60 * 60_000L;
        };
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        tag.putString("Title", title);
        tag.putString("Category", category);
        tag.putString("Description", description);
        tag.putString("CompletionText", completionText);
        tag.putBoolean("AutoComplete", autoComplete);
        if (destination != null) tag.putString("TurnIn", destination.name());
        if (!recipient.isBlank()) tag.putString("Recipient", recipient.trim());
        tag.putBoolean("Abandonable", abandonable);
        NbtUtil.putEnum(tag, "Repeat", repeat);
        tag.putInt("CooldownMinutes", cooldownMinutes);
        tag.putString("Next", next);
        tag.put("Conditions", copy(conditions));
        ListTag objectiveList = new ListTag();
        objectives.forEach(objective -> objectiveList.add(objective.save()));
        tag.put("Objectives", objectiveList);
        ListTag items = new ListTag();
        for (ItemStack stack : rewardItems) {
            CompoundTag entry = new CompoundTag();
            NbtUtil.putItem(entry, "Item", stack);
            items.add(entry);
        }
        tag.put("RewardItems", items);
        var choices=new ListTag();for(var stack:choiceRewards){var row=new CompoundTag();NbtUtil.putItem(row,"Item",stack);choices.add(row);}tag.put("ChoiceRewards",choices);tag.putInt("ChoiceCount",choiceCount);
        tag.putInt("RewardXp", rewardXp);
        tag.putLong("RewardMoney", rewardMoney);
        tag.put("RewardActions", copy(rewardActions));
        return tag;
    }

    public static Quest load(CompoundTag tag) {
        Quest quest = new Quest(NbtUtil.getString(tag, "Id", "", 64));
        quest.title = NbtUtil.getString(tag, "Title", "", 96);
        quest.category = NbtUtil.getString(tag, "Category", "", 48);
        quest.description = NbtUtil.getString(tag, "Description", "", 4096);
        quest.completionText = NbtUtil.getString(tag, "CompletionText", "", 2048);
        quest.autoComplete = NbtUtil.getBool(tag, "AutoComplete", false);
        if (!quest.autoComplete) {
            if ("BOARD".equals(tag.getString("TurnIn"))) quest.setTurnIn(TurnIn.BOARD);
            if ("NPC".equals(tag.getString("TurnIn"))) quest.setTurnIn(TurnIn.NPC);
        }
        quest.recipient = NbtUtil.getString(tag, "Recipient", "", 64).trim();
        quest.abandonable = NbtUtil.getBool(tag, "Abandonable", true);
        quest.repeat = NbtUtil.getEnum(tag, "Repeat", Repeat.ONCE);
        quest.cooldownMinutes = NbtUtil.getInt(tag, "CooldownMinutes", 0, 0, 525600);
        quest.next = NbtUtil.getString(tag, "Next", "", 64);
        quest.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 32));
        for (CompoundTag objective : NbtUtil.getCompounds(tag, "Objectives", MAX_OBJECTIVES)) {
            quest.objectives.add(Objective.load(objective));
        }
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "RewardItems", MAX_REWARD_ITEMS)) {
            ItemStack stack = NbtUtil.getItem(entry, "Item");
            if (!stack.isEmpty()) {
                quest.rewardItems.add(stack);
            }
        }
        quest.rewardXp = NbtUtil.getInt(tag, "RewardXp", 0, 0, 1_000_000);
        for(var row:NbtUtil.getCompounds(tag,"ChoiceRewards",18)){var stack=NbtUtil.getItem(row,"Item");if(!stack.isEmpty())quest.choiceRewards.add(stack);}
        quest.choiceCount=NbtUtil.getInt(tag,"ChoiceCount",0,0,quest.choiceRewards.size());
        quest.rewardMoney = Math.max(0, tag.getLong("RewardMoney"));
        quest.rewardActions.addAll(NbtUtil.getCompounds(tag, "RewardActions", 64));
        return quest;
    }

    /** What players see: requirements and reward actions (which may hold commands) are left out. */
    public CompoundTag clientTag() {
        CompoundTag tag = save();
        tag.remove("Conditions");
        tag.remove("RewardActions");
        return tag;
    }

    private static ListTag copy(List<CompoundTag> tags) {
        ListTag list = new ListTag();
        tags.forEach(tag -> list.add(tag.copy()));
        return list;
    }
}
