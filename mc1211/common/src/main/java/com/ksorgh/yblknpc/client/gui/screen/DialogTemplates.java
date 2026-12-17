package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.LocalizedText;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/**
 * Ready-made dialogs to start from: a greeting, a trader, a quest giver and a guard warning. Their texts are written
 * in the player's language; every part can be changed afterwards. The quest giver has a branch for every state of its
 * quest: it offers the quest, asks how it goes, takes it in, and thanks the player afterwards (or asks them to come
 * back while a repeatable quest is on cooldown).
 */
final class DialogTemplates {
    enum Template { EMPTY, GREETING, TRADER, QUEST_GIVER, GUARD }

    private DialogTemplates() {
    }

    static DialogTree create(Template template, String id, String title, String language, String quest) {
        DialogTree tree = new DialogTree(id, title);
        tree.language = language;
        switch (template) {
            case EMPTY -> line(tree, "start", "sample", 0);
            case GREETING -> {
                DialogTree.Node start = line(tree, "start", "greeting.hello", 0);
                DialogTree.Node about = line(tree, "about", "greeting.about", 1);
                answer(start, "greeting.answer_hello", DialogSimpleEditor.Then.END, "");
                answer(start, "greeting.answer_who", DialogSimpleEditor.Then.NEXT, about.id);
                answer(about, "greeting.answer_bye", DialogSimpleEditor.Then.END, "");
            }
            case TRADER -> {
                DialogTree.Node start = line(tree, "start", "trader.hello", 0);
                answer(start, "trader.answer_trade", DialogSimpleEditor.Then.TRADE, "");
                answer(start, "trader.answer_later", DialogSimpleEditor.Then.END, "");
            }
            case QUEST_GIVER -> {
                // The start line is only used when no branch fits, e.g. while the quest's own conditions are not met.
                DialogTree.Node start = line(tree, "start", "quest.idle", 0, 0);
                DialogTree.Node offer = line(tree, "offer", "quest.hello", 1, 0);
                DialogTree.Node details = line(tree, "details", "quest.details", 2, 0);
                DialogTree.Node active = line(tree, "active", "quest.active", 1, 1);
                DialogTree.Node ready = line(tree, "ready", "quest.ready", 2, 1);
                DialogTree.Node thanks = line(tree, "thanks", "quest.thanks", 3, 1);
                DialogTree.Node cooldown = line(tree, "cooldown", "quest.cooldown", 1, 2);
                DialogTree.Node done = line(tree, "done", "quest.done", 2, 2);
                answer(start, "quest.answer_bye", DialogSimpleEditor.Then.END, "", quest);
                answer(offer, "quest.answer_more", DialogSimpleEditor.Then.NEXT, details.id, quest);
                answer(offer, "quest.answer_later", DialogSimpleEditor.Then.END, "", quest);
                answer(details, "quest.answer_accept", DialogSimpleEditor.Then.QUEST, "", quest);
                answer(details, "quest.answer_decline", DialogSimpleEditor.Then.END, "", quest);
                answer(active, "quest.answer_working", DialogSimpleEditor.Then.END, "", quest);
                answer(ready, "quest.answer_turn_in", DialogSimpleEditor.Then.TURN_IN, thanks.id, quest);
                answer(ready, "quest.answer_not_yet", DialogSimpleEditor.Then.END, "", quest);
                answer(thanks, "quest.answer_bye", DialogSimpleEditor.Then.END, "", quest);
                answer(cooldown, "quest.answer_bye", DialogSimpleEditor.Then.END, "", quest);
                answer(done, "quest.answer_bye", DialogSimpleEditor.Then.END, "", quest);
                DialogSimpleEditor.setStart(tree, ready.id, DialogSimpleEditor.Start.READY, quest);
                DialogSimpleEditor.setStart(tree, active.id, DialogSimpleEditor.Start.ACTIVE, quest);
                DialogSimpleEditor.setStart(tree, offer.id, DialogSimpleEditor.Start.AVAILABLE, quest);
                DialogSimpleEditor.setStart(tree, cooldown.id, DialogSimpleEditor.Start.COOLDOWN, quest);
                DialogSimpleEditor.setStart(tree, done.id, DialogSimpleEditor.Start.COMPLETED, quest);
            }
            case GUARD -> {
                DialogTree.Node start = line(tree, "start", "guard.halt", 0);
                DialogTree.Node warn = line(tree, "warn", "guard.warn", 1);
                answer(start, "guard.answer_leave", DialogSimpleEditor.Then.END, "");
                answer(start, "guard.answer_why", DialogSimpleEditor.Then.NEXT, warn.id);
                answer(warn, "guard.answer_ok", DialogSimpleEditor.Then.END, "");
            }
        }
        tree.start = "start";
        return tree;
    }

    static List<Template> all() {
        return List.of(Template.values());
    }

    private static DialogTree.Node line(DialogTree tree, String id, String text, int index) {
        return line(tree, id, text, index, 0);
    }

    private static DialogTree.Node line(DialogTree tree, String id, String text, int column, int row) {
        DialogTree.Node node = new DialogTree.Node(id);
        node.text = new LocalizedText(Lang.gui("dialog_editor.template." + text).getString());
        node.x = 20 + column * 160;
        node.y = 20 + row * 80;
        tree.nodes.put(id, node);
        return node;
    }

    private static void answer(DialogTree.Node node, String text, DialogSimpleEditor.Then then, String line) {
        answer(node, text, then, line, "");
    }

    private static void answer(DialogTree.Node node, String text, DialogSimpleEditor.Then then, String line, String quest) {
        DialogTree.Option option = new DialogTree.Option();
        option.text = new LocalizedText(Lang.gui("dialog_editor.template." + text).getString());
        DialogSimpleEditor.setThen(option, then, line, quest);
        node.options.add(option);
    }
}
