package com.ksorgh.yblknpc.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.api.dialog.DialogTemplate;
import com.ksorgh.yblknpc.api.dialog.DialogTemplateBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Dialog templates of addons and how a dialog is made from one. The text function turns a translation key into the
 * stored text: the translation itself (the dialog editor) or {@code #key} (dialogs made on the server, which every
 * player then reads in their own language).
 */
public final class TemplateDialogs {
    private static final Map<ResourceLocation, DialogTemplate> TEMPLATES = new LinkedHashMap<>();

    private TemplateDialogs() {
    }

    public static synchronized void register(DialogTemplate template) {
        if (TEMPLATES.containsKey(template.id())) {
            throw new IllegalStateException("Duplicate dialog template " + template.id());
        }
        TEMPLATES.put(template.id(), template);
    }

    public static synchronized List<DialogTemplate> all() {
        return new ArrayList<>(TEMPLATES.values());
    }

    @Nullable
    public static synchronized DialogTemplate get(ResourceLocation id) {
        return TEMPLATES.get(id);
    }

    /** A new dialog tree with the template's lines and answers. */
    public static DialogTree create(DialogTemplate template, String id, String title, String language, Function<String, String> text) {
        DialogTree tree = new DialogTree(id, title);
        tree.language = language;
        template.content().accept(new Builder(tree, text));
        DialogTree.Node first = tree.nodes.values().stream().findFirst().orElse(null);
        tree.start = first != null ? first.id : "";
        return tree;
    }

    private static final class Builder implements DialogTemplateBuilder {
        private final DialogTree tree;
        private final Function<String, String> text;

        Builder(DialogTree tree, Function<String, String> text) {
            this.tree = tree;
            this.text = text;
        }

        @Override
        public Line line(String id, String textKey) {
            if (tree.nodes.containsKey(id) || !id.matches("[A-Za-z0-9_\\-]{1,48}") || tree.nodes.size() >= DialogTree.MAX_NODES) {
                throw new IllegalArgumentException("Bad or duplicate line id in a dialog template: " + id);
            }
            int index = tree.nodes.size();
            DialogTree.Node node = new DialogTree.Node(id);
            node.text = new LocalizedText(text.apply(textKey));
            // The grid the simple editor uses too, so the advanced mode's canvas shows the lines tidily.
            node.x = 20 + (index % 4) * 160;
            node.y = 20 + (index / 4) * 80;
            tree.nodes.put(id, node);
            return new LineImpl(node);
        }

        private final class LineImpl implements Line {
            private final DialogTree.Node node;

            LineImpl(DialogTree.Node node) {
                this.node = node;
            }

            @Override
            public String id() {
                return node.id;
            }

            @Override
            public Answer answer(String textKey) {
                DialogTree.Option option = new DialogTree.Option();
                option.text = new LocalizedText(text.apply(textKey));
                node.options.add(option);
                return new AnswerImpl(option);
            }

            @Override
            public Line startsWhen(ResourceLocation condition) {
                CompoundTag tag = Conditions.create(condition(condition));
                tag.putBoolean("Invert", false);
                tree.entries.removeIf(entry -> entry.node.equals(node.id));
                if (tree.entries.size() < DialogTree.MAX_ENTRIES) {
                    tree.entries.add(new DialogTree.Entry(node.id, tag));
                }
                return this;
            }
        }

        private static final class AnswerImpl implements Answer {
            private final DialogTree.Option option;

            AnswerImpl(DialogTree.Option option) {
                this.option = option;
            }

            @Override
            public Answer next(Line line) {
                option.next = line.id();
                return this;
            }

            @Override
            public Answer trade() {
                CompoundTag action = new CompoundTag();
                action.putString("Type", "open_trade");
                option.actions.add(action);
                return this;
            }

            @Override
            public Answer action(ResourceLocation action) {
                return action(action, new CompoundTag());
            }

            @Override
            public Answer action(ResourceLocation action, CompoundTag params) {
                ActionType type = Actions.get(action.toString());
                if (type == null) {
                    throw new IllegalArgumentException("Unknown dialog action in a template: " + action);
                }
                CompoundTag tag = Actions.create(type);
                tag.merge(params.copy());
                tag.putString("Type", type.id());
                option.actions.add(tag);
                return this;
            }

            @Override
            public Answer showIf(ResourceLocation condition) {
                return condition(condition, false);
            }

            @Override
            public Answer showUnless(ResourceLocation condition) {
                return condition(condition, true);
            }

            private Answer condition(ResourceLocation condition, boolean invert) {
                CompoundTag tag = Conditions.create(TemplateDialogs.condition(condition));
                tag.putBoolean("Invert", invert);
                option.conditions.clear();
                option.conditions.add(tag);
                return this;
            }
        }
    }

    private static ConditionType condition(ResourceLocation id) {
        ConditionType type = Conditions.get(id.toString());
        if (type == null) {
            throw new IllegalArgumentException("Unknown dialog condition in a template: " + id);
        }
        return type;
    }
}
