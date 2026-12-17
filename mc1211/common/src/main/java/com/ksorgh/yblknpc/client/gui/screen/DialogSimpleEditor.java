package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.LocalizedText;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The simple dialog editor: the lines in order, the first one starting the conversation, each with up to four answers,
 * and for every answer one plain thing it does - go to another line, open the trade, give a quest, take a finished
 * quest in or end. A line can also be where the conversation begins while a quest is in a given state (offered,
 * in progress, ready to turn in, on cooldown, completed), and have a voice-over. A preview shows the line as players
 * will see it. Everything else (other conditions, scripts, gestures, images) stays as it is and is edited in the
 * advanced mode. Actions and conditions of addons are offered here too: as what an answer does, as "show the answer
 * only if", and as where the conversation begins; without addons the simple mode offers exactly the choices above.
 */
final class DialogSimpleEditor {
    static final int MAX_ANSWERS = 4;
    private static final String TRADE = "open_trade";
    private static final String QUEST = "start_quest";
    private static final String TURN_IN = "complete_quest";

    /**
     * What an answer does. ACTION: one action of an addon. CUSTOM: set in the advanced mode (conditions or other
     * actions); kept unless changed.
     */
    enum Then { NEXT, TRADE, QUEST, TURN_IN, END, ACTION, CUSTOM }

    /** An entry of the answer's "then" list: the kind, and the action for ACTION. */
    record ThenChoice(Then then, String action) {
    }

    /**
     * When a line is where the conversation begins, by the state of one quest; in the order they are tried.
     * CONDITION: a condition of an addon (tried first). CUSTOM: other conditions, set in the advanced mode.
     */
    enum Start { NONE, READY, ACTIVE, AVAILABLE, COOLDOWN, COMPLETED, CONDITION, CUSTOM }

    /** An entry of the line's "starts here" list: the state, and the condition for CONDITION. */
    record StartChoice(Start start, String condition) {
    }

    private final DialogTree tree;
    private final Supplier<String> language;
    private final Supplier<String> selected;
    private final Consumer<String> select;
    private final Runnable dirty;
    private final Runnable rebuild;
    private final Consumer<UiForm> header;
    private final Runnable preview;

    DialogSimpleEditor(DialogTree tree, Supplier<String> language, Supplier<String> selected, Consumer<String> select, Runnable dirty,
                       Runnable rebuild, Consumer<UiForm> header, Runnable preview) {
        this.preview = preview;
        this.header = header;
        this.tree = tree;
        this.language = language;
        this.selected = selected;
        this.select = select;
        this.dirty = dirty;
        this.rebuild = rebuild;
    }

    /** One condition of an addon: the simple mode shows it as "only if" (or "unless", inverted). */
    static boolean isSimpleCondition(List<CompoundTag> conditions) {
        if (conditions.size() != 1) {
            return false;
        }
        ConditionType type = Conditions.get(conditions.get(0).getString("Type"));
        return type != null && type.simple();
    }

    static boolean isSimpleAction(CompoundTag action) {
        ActionType type = Actions.get(action.getString("Type"));
        return type != null && type.simple();
    }

    /** Actions of addons the simple mode offers. */
    static List<ActionType> simpleActions() {
        return Actions.all().stream().filter(ActionType::simple).toList();
    }

    /** Conditions of addons the simple mode offers. */
    static List<ConditionType> simpleConditions() {
        return Conditions.all().stream().filter(ConditionType::simple).toList();
    }

    static Then thenOf(DialogTree.Option option) {
        if (!option.conditions.isEmpty() && !isSimpleCondition(option.conditions)) {
            return Then.CUSTOM;
        }
        if (option.actions.isEmpty()) {
            return option.next.isEmpty() ? Then.END : Then.NEXT;
        }
        if (option.actions.size() == 1 && option.actions.get(0).getString("Type").equals(TURN_IN)) {
            return Then.TURN_IN;
        }
        if (option.actions.size() == 1 && option.next.isEmpty()) {
            String type = option.actions.get(0).getString("Type");
            if (type.equals(TRADE)) {
                return Then.TRADE;
            }
            if (type.equals(QUEST)) {
                return Then.QUEST;
            }
        }
        if (option.actions.size() == 1 && isSimpleAction(option.actions.get(0))) {
            return Then.ACTION;
        }
        return Then.CUSTOM;
    }

    static ThenChoice thenChoiceOf(DialogTree.Option option) {
        Then then = thenOf(option);
        return new ThenChoice(then, then == Then.ACTION ? option.actions.get(0).getString("Type") : "");
    }

    /** The answer's "only if": the condition id, "!" and the id for "unless", or empty for always. */
    static String showIfOf(DialogTree.Option option) {
        if (!isSimpleCondition(option.conditions)) {
            return "";
        }
        CompoundTag condition = option.conditions.get(0);
        return (condition.getBoolean("Invert") ? "!" : "") + condition.getString("Type");
    }

    static void setShowIf(DialogTree.Option option, String value) {
        option.conditions.clear();
        boolean invert = value.startsWith("!");
        ConditionType type = value.isEmpty() ? null : Conditions.get(invert ? value.substring(1) : value);
        if (type != null) {
            CompoundTag condition = Conditions.create(type);
            condition.putBoolean("Invert", invert);
            option.conditions.add(condition);
        }
    }

    /** The quest state a line begins the conversation in, if it is a simple entry point. */
    static Start startOf(DialogTree tree, String nodeId) {
        DialogTree.Entry entry = tree.entryOf(nodeId);
        if (entry == null) {
            return Start.NONE;
        }
        if (entry.conditions.size() != 1 || entry.conditions.get(0).getBoolean("Invert")) {
            return Start.CUSTOM;
        }
        if (isSimpleCondition(entry.conditions)) {
            return Start.CONDITION;
        }
        CompoundTag condition = entry.conditions.get(0);
        return switch (condition.getString("Type")) {
            case "quest_available" -> Start.AVAILABLE;
            case "quest_cooldown" -> Start.COOLDOWN;
            case "quest_state" -> switch (condition.getString("State")) {
                case "active" -> Start.ACTIVE;
                case "ready" -> Start.READY;
                case "completed" -> Start.COMPLETED;
                default -> Start.CUSTOM;
            };
            default -> Start.CUSTOM;
        };
    }

    static String startQuestOf(DialogTree tree, String nodeId) {
        DialogTree.Entry entry = tree.entryOf(nodeId);
        return entry == null || entry.conditions.isEmpty() ? "" : entry.conditions.get(0).getString("Quest");
    }

    static StartChoice startChoiceOf(DialogTree tree, String nodeId) {
        Start start = startOf(tree, nodeId);
        DialogTree.Entry entry = tree.entryOf(nodeId);
        return new StartChoice(start, start == Start.CONDITION && entry != null ? entry.conditions.get(0).getString("Type") : "");
    }

    /**
     * Makes the line begin the conversation while the quest is in that state, or (CONDITION) while the addon condition
     * {@code value} holds; NONE: not an entry point any more. {@code value} is the quest for the quest states.
     */
    static void setStart(DialogTree tree, String nodeId, Start start, String value) {
        if (start == Start.CUSTOM) {
            return;
        }
        ConditionType simple = start == Start.CONDITION ? Conditions.get(value) : null;
        if (start == Start.CONDITION && simple == null) {
            return;
        }
        tree.entries.removeIf(entry -> entry.node.equals(nodeId));
        if (start == Start.NONE) {
            return;
        }
        CompoundTag condition = new CompoundTag();
        switch (start) {
            case CONDITION -> condition = Conditions.create(simple);
            case AVAILABLE -> condition.putString("Type", "quest_available");
            case COOLDOWN -> condition.putString("Type", "quest_cooldown");
            default -> {
                condition.putString("Type", "quest_state");
                condition.putString("State", start == Start.ACTIVE ? "active" : start == Start.READY ? "ready" : "completed");
            }
        }
        if (start != Start.CONDITION) {
            condition.putString("Quest", value);
        }
        condition.putBoolean("Invert", false);
        tree.entries.add(new DialogTree.Entry(nodeId, condition));
        // Simple entry points are tried in the order of the states; entry points made in the advanced mode and those of
        // addon conditions go first.
        tree.entries.sort(java.util.Comparator.comparingInt(entry -> {
            Start kind = startOf(tree, entry.node);
            return kind == Start.CUSTOM || kind == Start.CONDITION ? 0 : kind.ordinal();
        }));
    }

    /** Makes the answer do just this (an "only if" of an addon stays). */
    static void setThen(DialogTree.Option option, Then then, String line, String quest) {
        if (then == Then.CUSTOM || then == Then.ACTION) {
            return;
        }
        if (!isSimpleCondition(option.conditions)) {
            option.conditions.clear();
        }
        option.actions.clear();
        option.next = then == Then.NEXT || then == Then.TURN_IN ? line : "";
        if (then == Then.TRADE) {
            CompoundTag action = new CompoundTag();
            action.putString("Type", TRADE);
            option.actions.add(action);
        } else if (then == Then.QUEST || then == Then.TURN_IN) {
            CompoundTag action = new CompoundTag();
            action.putString("Type", then == Then.QUEST ? QUEST : TURN_IN);
            action.putString("Quest", quest);
            option.actions.add(action);
        }
    }

    /** Makes the answer run one action of an addon, then go to the line {@code next} (empty: end). */
    static void setAction(DialogTree.Option option, String actionId, String next) {
        ActionType type = Actions.get(actionId);
        if (type == null) {
            return;
        }
        if (!isSimpleCondition(option.conditions)) {
            option.conditions.clear();
        }
        option.actions.clear();
        option.actions.add(Actions.create(type));
        option.next = next;
    }

    static String questOf(DialogTree.Option option) {
        return option.actions.isEmpty() ? "" : option.actions.get(0).getString("Quest");
    }

    private List<DialogTree.Node> lines() {
        return new ArrayList<>(tree.nodes.values());
    }

    private Component lineName(DialogTree.Node node) {
        int index = lines().indexOf(node);
        String text = node.text.get(language.get()).isEmpty() ? node.text.base : node.text.get(language.get());
        String preview = text.replace("\\n", " ");
        // ▶ the start line, ◆ a line the conversation begins at in some quest state.
        String mark = index == 0 ? "▶ " : tree.entryOf(node.id) != null ? "◆ " : "";
        return Component.literal(mark + (index + 1) + ". " + (preview.isBlank() ? "…" : preview));
    }

    void build(UiContainer panel, int x, int y, int width, int height) {
        int listWidth = Math.max(140, (int) (width * 0.36));
        int buttonsHeight = Theme.CONTROL_HEIGHT * 2 + 4;
        UiList<DialogTree.Node> list = new UiList<>(this::lineName);
        list.secondary(node -> Lang.gui("dialog_editor.simple.answers_count", node.options.size()))
                .rowHeight(24).selected(() -> tree.node(selected.get())).onSelect(node -> {
                    select.accept(node.id);
                    rebuild.run();
                }).setItems(lines());
        panel.add(list).setBounds(x, y, listWidth, height - buttonsHeight - 4);
        int by = y + height - buttonsHeight;
        int half = (listWidth - 4) / 2;
        panel.add(new UiButton(Lang.gui("dialog_editor.simple.add_line"), this::addLine).style(UiButton.Style.PRIMARY))
                .tooltip(Lang.gui("dialog_editor.simple.add_line"), Lang.gui("dialog_editor.simple.add_line.tooltip"))
                .setBounds(x, by, half, Theme.CONTROL_HEIGHT);
        UiButton remove = new UiButton(Lang.gui("dialog_editor.simple.remove_line"), this::removeLine).style(UiButton.Style.DANGER);
        remove.enabledWhen(() -> tree.node(selected.get()) != null && tree.nodes.size() > 1);
        panel.add(remove).tooltip(Lang.gui("dialog_editor.simple.remove_line"), Lang.gui("dialog_editor.simple.remove_line.tooltip"))
                .setBounds(x + half + 4, by, listWidth - half - 4, Theme.CONTROL_HEIGHT);
        UiButton up = new UiButton(Lang.gui("dialog_editor.simple.up"), () -> move(-1));
        up.enabledWhen(() -> lines().indexOf(tree.node(selected.get())) > 0);
        panel.add(up).tooltip(Lang.gui("dialog_editor.simple.up"), Lang.gui("dialog_editor.simple.up.tooltip"))
                .setBounds(x, by + Theme.CONTROL_HEIGHT + 4, half, Theme.CONTROL_HEIGHT);
        UiButton down = new UiButton(Lang.gui("dialog_editor.simple.down"), () -> move(1));
        down.enabledWhen(() -> {
            int index = lines().indexOf(tree.node(selected.get()));
            return index >= 0 && index < tree.nodes.size() - 1;
        });
        panel.add(down).tooltip(Lang.gui("dialog_editor.simple.down"), Lang.gui("dialog_editor.simple.down.tooltip"))
                .setBounds(x + half + 4, by + Theme.CONTROL_HEIGHT + 4, listWidth - half - 4, Theme.CONTROL_HEIGHT);

        int fx = x + listWidth + 8;
        int fw = width - listWidth - 8;
        UiScrollPanel scroll = panel.add(new UiScrollPanel());
        scroll.setBounds(fx, y, fw, height);
        DialogTree.Node node = tree.node(selected.get());
        if (node == null) {
            return;
        }
        buildLine(scroll, node, fx + 4, y + 4, fw - 18);
    }

    private void buildLine(UiScrollPanel target, DialogTree.Node node, int x, int y, int width) {
        UiForm form = new UiForm(target, "dialog_editor.simple", x, y, width).labelRatio(0.28F).onChange(dirty);
        header.accept(form);
        form.section(Lang.gui("dialog_editor.simple.line", lines().indexOf(node) + 1));
        text(form, "npc_says", node.text, 4096);
        VoiceRow.add(form, node, dirty);
        List<String> questIds = ClientIndex.questIds();
        StartChoice current = startChoiceOf(tree, node.id);
        Start start = current.start();
        List<StartChoice> starts = new ArrayList<>();
        for (Start state : List.of(Start.NONE, Start.AVAILABLE, Start.ACTIVE, Start.READY, Start.COOLDOWN, Start.COMPLETED)) {
            starts.add(new StartChoice(state, ""));
        }
        for (ConditionType condition : simpleConditions()) {
            starts.add(new StartChoice(Start.CONDITION, condition.id()));
        }
        if (!starts.contains(current)) {
            starts.add(current);
        }
        UiRow startRow = new UiRow();
        startRow.add(new UiDropdown<>(() -> starts, value -> startLabel(form, value), () -> current, value -> {
            if (value.start() == Start.CONDITION) {
                setStart(tree, node.id, Start.CONDITION, value.condition());
            } else {
                String quest = startQuestOf(tree, node.id);
                setStart(tree, node.id, value.start(), quest.isEmpty() && !questIds.isEmpty() ? questIds.get(0) : quest);
            }
            dirty.run();
            rebuild.run();
        })).tooltip(form.label("starts"), form.tooltip("starts"));
        if (start != Start.NONE && start != Start.CUSTOM && start != Start.CONDITION) {
            startRow.add(new UiDropdown<>(() -> questIds, id -> Component.literal(ClientIndex.questTitle(id)), () -> startQuestOf(tree, node.id), value -> {
                setStart(tree, node.id, start, value);
                dirty.run();
            }).emptyLabel(form.label("then.quest.none"))).tooltip(form.label("then.quest"), form.tooltip("then.quest"));
        }
        form.row(form.label("starts"), form.tooltip("starts"), startRow, Theme.ROW_HEIGHT);
        if (start == Start.CUSTOM) {
            form.hint(form.label("starts.custom.hint"));
        }
        form.section("answers");
        if (node.options.isEmpty()) {
            form.hint(form.label("no_answers"));
        }
        List<DialogTree.Node> lines = lines();
        List<String> lineIds = new ArrayList<>();
        lines.forEach(line -> lineIds.add(line.id));
        List<String> quests = ClientIndex.questIds();
        List<String> showIfChoices = new ArrayList<>();
        showIfChoices.add("");
        for (ConditionType condition : simpleConditions()) {
            showIfChoices.add(condition.id());
            showIfChoices.add("!" + condition.id());
        }
        for (int i = 0; i < node.options.size() && i < MAX_ANSWERS; i++) {
            DialogTree.Option option = node.options.get(i);
            int index = i;
            text(form, Lang.gui("dialog_editor.simple.answer", i + 1), form.tooltip("answer"), option.text, 512);
            ThenChoice thenChoice = thenChoiceOf(option);
            Then then = thenChoice.then();
            List<ThenChoice> choices = new ArrayList<>();
            for (Then kind : List.of(Then.NEXT, Then.TRADE, Then.QUEST, Then.TURN_IN, Then.END)) {
                choices.add(new ThenChoice(kind, ""));
            }
            for (ActionType action : simpleActions()) {
                choices.add(new ThenChoice(Then.ACTION, action.id()));
            }
            if (!choices.contains(thenChoice)) {
                choices.add(thenChoice);
            }
            UiRow row = new UiRow().fixedLast(Theme.CONTROL_HEIGHT + 2);
            row.add(new UiDropdown<>(() -> choices, value -> thenLabel(form, value), () -> thenChoice, value -> {
                String nextLine = lineIds.stream().filter(id -> !id.equals(node.id)).findFirst().orElse(node.id);
                if (value.then() == Then.ACTION) {
                    setAction(option, value.action(), "");
                } else {
                    setThen(option, value.then(), nextLine, quests.isEmpty() ? "" : quests.get(0));
                }
                dirty.run();
                rebuild.run();
            })).tooltip(form.label("then"), form.tooltip("then"));
            if (then == Then.NEXT) {
                row.add(new UiDropdown<>(() -> lineIds, id -> lineName(tree.node(id)), () -> option.next, value -> {
                    option.next = value;
                    dirty.run();
                })).tooltip(form.label("then.next"), form.tooltip("then.next"));
            } else if (then == Then.QUEST || then == Then.TURN_IN) {
                row.add(new UiDropdown<>(() -> quests, id -> Component.literal(ClientIndex.questTitle(id)), () -> questOf(option), value -> {
                    option.actions.get(0).putString("Quest", value);
                    dirty.run();
                }).emptyLabel(form.label("then.quest.none"))).tooltip(form.label("then.quest"), form.tooltip("then.quest"));
                if (then == Then.TURN_IN) {
                    List<String> afterLines = new ArrayList<>();
                    afterLines.add("");
                    afterLines.addAll(lineIds);
                    row.add(new UiDropdown<>(() -> afterLines, id -> id.isEmpty() ? form.label("then.end") : lineName(tree.node(id)),
                            () -> option.next, value -> {
                                option.next = value;
                                dirty.run();
                            })).tooltip(form.label("then.turn_in.next"), form.tooltip("then.turn_in.next"));
                }
            } else if (then == Then.ACTION) {
                List<String> afterLines = new ArrayList<>();
                afterLines.add("");
                afterLines.addAll(lineIds);
                row.add(new UiDropdown<>(() -> afterLines, id -> id.isEmpty() ? form.label("then.end") : lineName(tree.node(id)),
                        () -> option.next, value -> {
                            option.next = value;
                            dirty.run();
                        })).tooltip(form.label("then.action.next"), form.tooltip("then.action.next"));
            }
            row.add(new UiButton(form.label("remove_answer"), () -> {
                node.options.remove(index);
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.GHOST)).tooltip(form.label("remove_answer"), form.tooltip("remove_answer"));
            form.row(form.label("then"), form.tooltip("then"), row, Theme.ROW_HEIGHT);
            if (then == Then.CUSTOM) {
                form.hint(form.label("then.custom.hint"));
            } else {
                if (then == Then.ACTION) {
                    ActionType action = Actions.get(thenChoice.action());
                    if (action != null && !action.params().isEmpty()) {
                        form.gap(ActionEditors.params(target, option.actions.get(0), action.params(), form.x() + 10, form.y(),
                                form.width() - 10, dirty) - form.y());
                    }
                }
                if (showIfChoices.size() > 1) {
                    form.dropdown("show_if", () -> showIfChoices, value -> showIfLabel(form, value), () -> showIfOf(option), value -> {
                        setShowIf(option, value);
                        dirty.run();
                    }).popupWidth(Math.max(200, form.width() / 2));
                }
            }
        }
        if (node.options.size() > MAX_ANSWERS) {
            form.hint(Lang.gui("dialog_editor.simple.more_answers", node.options.size() - MAX_ANSWERS));
        } else if (node.options.size() < MAX_ANSWERS) {
            form.full(new UiButton(form.label("add_answer"), () -> {
                DialogTree.Option option = new DialogTree.Option();
                option.text = new LocalizedText(Lang.gui("dialog_editor.simple.new_answer").getString());
                node.options.add(option);
                dirty.run();
                rebuild.run();
            }), Theme.CONTROL_HEIGHT).tooltip(form.label("add_answer"), form.tooltip("add_answer"));
        }

        form.section("preview");
        form.full(new UiButton(Lang.gui("dialog_style.preview"), preview), Theme.CONTROL_HEIGHT);
        form.full(new Preview(node), 110);
        form.hint(form.label("advanced.hint"));
    }

    private static Component thenLabel(UiForm form, ThenChoice choice) {
        return choice.then() == Then.ACTION ? ActionEditors.label(false, choice.action())
                : form.label("then." + choice.then().name().toLowerCase(Locale.ROOT));
    }

    private static Component startLabel(UiForm form, StartChoice choice) {
        return choice.start() == Start.CONDITION ? Lang.gui("dialog_editor.simple.starts.condition", ActionEditors.label(true, choice.condition()))
                : form.label("starts." + choice.start().name().toLowerCase(Locale.ROOT));
    }

    private static Component showIfLabel(UiForm form, String value) {
        if (value.isEmpty()) {
            return form.label("show_if.always");
        }
        boolean unless = value.startsWith("!");
        Component condition = ActionEditors.label(true, unless ? value.substring(1) : value);
        return Lang.gui(unless ? "dialog_editor.simple.show_if.unless" : "dialog_editor.simple.show_if.when", condition);
    }

    private void text(UiForm form, String key, LocalizedText text, int maxLength) {
        text(form, form.label(key), form.tooltip(key), text, maxLength);
    }

    private void text(UiForm form, Component label, Component tooltip, LocalizedText text, int maxLength) {
        UiTextField field = new UiTextField(label);
        field.maxLength(maxLength);
        field.setValue(text.get(language.get()));
        field.onChange(value -> {
            text.set(language.get(), value);
            dirty.run();
        });
        if (language.get() != null && !text.base.isEmpty()) {
            field.placeholder(Component.literal(text.base));
        }
        form.row(label, tooltip, field, Theme.ROW_HEIGHT);
    }

    private void addLine() {
        if (tree.nodes.size() >= DialogTree.MAX_NODES) {
            return;
        }
        int index = tree.nodes.size();
        DialogTree.Node node = new DialogTree.Node(tree.freeNodeId());
        // Laid out in a grid, so the advanced mode's canvas shows the lines tidily.
        node.x = 20 + (index % 4) * 140;
        node.y = 20 + (index / 4) * 60;
        node.text = new LocalizedText(Lang.gui("dialog_editor.simple.new_line").getString());
        tree.nodes.put(node.id, node);
        if (tree.start.isEmpty()) {
            tree.start = node.id;
        }
        DialogTree.Node current = tree.node(selected.get());
        // A line added from a line's answer list follows it: its first answer that ends now leads there.
        if (current != null) {
            for (DialogTree.Option option : current.options) {
                if (thenOf(option) == Then.END) {
                    option.next = node.id;
                    break;
                }
            }
        }
        select.accept(node.id);
        dirty.run();
        rebuild.run();
    }

    private void removeLine() {
        DialogTree.Node node = tree.node(selected.get());
        if (node == null || tree.nodes.size() <= 1) {
            return;
        }
        tree.nodes.remove(node.id);
        tree.entries.removeIf(entry -> entry.node.equals(node.id));
        for (DialogTree.Node other : tree.nodes.values()) {
            for (DialogTree.Option option : other.options) {
                if (option.next.equals(node.id)) {
                    option.next = "";
                }
            }
        }
        List<DialogTree.Node> lines = lines();
        if (tree.start.equals(node.id)) {
            tree.start = lines.get(0).id;
        }
        select.accept(lines.get(0).id);
        dirty.run();
        rebuild.run();
    }

    /** Moves the selected line up or down; the first line is where the conversation starts. */
    private void move(int direction) {
        List<DialogTree.Node> lines = lines();
        DialogTree.Node node = tree.node(selected.get());
        int index = lines.indexOf(node);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= lines.size()) {
            return;
        }
        lines.remove(index);
        lines.add(target, node);
        LinkedHashMap<String, DialogTree.Node> ordered = new LinkedHashMap<>();
        lines.forEach(line -> ordered.put(line.id, line));
        tree.nodes.clear();
        tree.nodes.putAll(ordered);
        tree.start = lines.get(0).id;
        dirty.run();
        rebuild.run();
    }

    /** The line as the dialog screen will show it: the speaker, the text and the answer buttons. */
    private final class Preview extends UiElement {
        private final DialogTree.Node node;

        Preview(DialogTree.Node node) {
            this.node = node;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = font();
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, 0x40000000);
            String speaker = node.speaker.get(language.get()).isEmpty() ? Lang.gui("dialog_editor.simple.preview.npc").getString()
                    : node.speaker.get(language.get());
            UiRender.text(g, font, Component.literal(speaker), x + 6, y + 5, Theme.accent());
            String text = node.text.get(language.get()).isEmpty() ? node.text.base : node.text.get(language.get());
            int lineY = y + 17;
            for (FormattedCharSequence line : font.split(Component.literal(text.replace("\\n", "\n")), width - 12)) {
                if (lineY > y + height - 18 * Math.min(MAX_ANSWERS, node.options.size()) - 12) {
                    break;
                }
                UiRender.text(g, font, line, x + 6, lineY, Theme.TEXT);
                lineY += 10;
            }
            int buttonY = y + height - 4;
            for (int i = Math.min(MAX_ANSWERS, node.options.size()) - 1; i >= 0; i--) {
                buttonY -= 15;
                DialogTree.Option option = node.options.get(i);
                String answer = option.text.get(language.get()).isEmpty() ? option.text.base : option.text.get(language.get());
                Theme.drawField(g, x + 6, buttonY, width - 12, 13, 0.0F, 0.0F, false);
                UiRender.fieldText(g, font, UiRender.ellipsize(font, Component.literal((i + 1) + ". " + answer), width - 20), x + 10, buttonY + 3,
                        Theme.FIELD_TEXT);
            }
        }
    }
}
