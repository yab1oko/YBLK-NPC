package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.script.ScriptLibrary;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;
import java.util.Locale;

/** Editor of the world's shared scripts, run from anywhere with the "run script" action. */
public class ScriptLibraryScreen extends UiScreen {
    @Nullable
    private static ScriptLibraryScreen open;

    @Nullable
    private ScriptLibrary.Entry script;
    @Nullable
    private String loadedId;
    private boolean dirty;
    private float scroll;
    @Nullable
    private UiScrollPanel body;

    public ScriptLibraryScreen(@Nullable Screen parent) {
        super(Lang.gui("script_library.title"), parent);
        open = this;
        NbtTransfer.sendToServer(ScriptLibrary.CHANNEL_LIST, new CompoundTag());
    }

    @Nullable
    public static ScriptLibraryScreen current() {
        return open;
    }

    public void onIndex() {
        rebuild();
    }

    public void onEntry(CompoundTag tag) {
        script = ScriptLibrary.Entry.load(tag.getCompound("Script"));
        loadedId = script.id;
        dirty = false;
        scroll = 0;
        rebuild();
    }

    @Override
    public void removed() {
        super.removed();
        if (open == this) {
            open = null;
        }
    }

    private void markDirty() {
        dirty = true;
    }

    private void rebuildKeepingScroll() {
        scroll = body != null ? (float) body.childScrollY() : 0;
        rebuild();
    }

    @Override
    protected void build() {
        int w = Math.min(width - 12, 420);
        int h = height - 12;
        int px = (width - w) / 2;
        int py = 6;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);

        int barY = panel.contentTop() + 2;
        int bx = px + w - 8;
        bx = button(panel, bx, barY, "script_library.save", UiButton.Style.PRIMARY, this::save, script != null);
        bx = button(panel, bx, barY, "script_library.delete", UiButton.Style.DANGER, this::delete, loadedId != null);
        bx = button(panel, bx, barY, "script_library.new", UiButton.Style.SECONDARY, this::create, true);
        UiDropdown<String> list = new UiDropdown<>(ClientIndex::scriptIds, id -> Component.literal(ClientIndex.scriptTitle(id)),
                () -> loadedId, this::request);
        list.emptyLabel(Lang.gui("script_library.choose")).popupWidth(Math.max(200, bx - px - 8));
        panel.add(list).tooltip(Lang.gui("script_library.choose")).setBounds(px + 8, barY, bx - px - 8, Theme.CONTROL_HEIGHT);

        int top = barY + Theme.CONTROL_HEIGHT + 6;
        if (script == null) {
            panel.add(new Hint()).setBounds(px + 8, top, w - 16, py + h - top - 8);
            return;
        }
        ScriptLibrary.Entry entry = script;
        body = panel.add(new UiScrollPanel());
        body.setBounds(px + 4, top, w - 8, py + h - top - 6);
        UiForm form = new UiForm(body, "script_library", px + 8, top + 2, w - 24).onChange(this::markDirty);
        form.text("id", () -> entry.id, value -> entry.id = value.trim().toLowerCase(Locale.ROOT)).maxLength(64)
                .validator(value -> ScriptLibrary.isValidId(value.trim().toLowerCase(Locale.ROOT)));
        form.text("script_title", () -> entry.title, value -> entry.title = value).maxLength(96);
        form.hint(form.label("hint"));
        form.section("conditions");
        ActionEditors.conditions(body, form, entry.conditions, this::markDirty, this::rebuildKeepingScroll);
        form.section("actions");
        ActionEditors.actions(body, form, entry.actions, this::markDirty, this::rebuildKeepingScroll);
        body.scrollTo(scroll, false);
    }

    private int button(UiPanel panel, int right, int y, String key, UiButton.Style style, Runnable action, boolean enabled) {
        int width = Math.max(56, font.width(Lang.gui(key)) + 14);
        panel.add(new UiButton(Lang.gui(key), action).style(style)).setEnabled(enabled).tooltip(Lang.gui(key + ".tooltip"))
                .setBounds(right - width, y, width, Theme.CONTROL_HEIGHT);
        return right - width - 4;
    }

    private void request(String id) {
        Runnable load = () -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            NbtTransfer.sendToServer(ScriptLibrary.CHANNEL_GET, tag);
        };
        if (dirty) {
            confirmDiscard(load);
        } else {
            load.run();
        }
    }

    private void create() {
        Runnable prompt = () -> UiDialog.prompt(ui, Lang.gui("script_library.new"), "", Lang.gui("script_library.create"), name -> {
            String id = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]+", "_");
            if (!ScriptLibrary.isValidId(id)) {
                ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
                return;
            }
            script = new ScriptLibrary.Entry(id);
            script.title = name.trim();
            loadedId = null;
            dirty = true;
            scroll = 0;
            rebuild();
        });
        if (dirty) {
            confirmDiscard(prompt);
        } else {
            prompt.run();
        }
    }

    private void save() {
        if (script == null) {
            return;
        }
        ui.setFocused(null);
        if (!ScriptLibrary.isValidId(script.id)) {
            ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Script", script.save());
        tag.putString("OldId", loadedId != null ? loadedId : "");
        NbtTransfer.sendToServer(ScriptLibrary.CHANNEL_SAVE, tag);
        loadedId = script.id;
        dirty = false;
        ui.toast(Lang.gui("script_library.saved"), Theme.SUCCESS);
        rebuildKeepingScroll();
    }

    private void delete() {
        if (loadedId == null) {
            return;
        }
        String id = loadedId;
        UiDialog.open(ui, Lang.gui("script_library.delete"), Lang.gui("script_library.delete.confirm", id), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("script_library.delete"), UiButton.Style.DANGER, () -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Id", id);
                    NbtTransfer.sendToServer(ScriptLibrary.CHANNEL_DELETE, tag);
                    script = null;
                    loadedId = null;
                    dirty = false;
                    rebuild();
                })));
    }

    private void confirmDiscard(Runnable then) {
        UiDialog.open(ui, Lang.gui("editor.unsaved.title"), Lang.gui("script_library.discard"), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("editor.discard"), UiButton.Style.DANGER, () -> {
                    dirty = false;
                    then.run();
                })));
    }

    @Override
    public void onClose() {
        if (dirty) {
            confirmDiscard(super::onClose);
        } else {
            super.onClose();
        }
    }

    private final class Hint extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.textCentered(g, font(), Lang.gui("script_library.empty"), x + width / 2.0F, y + height / 2.0F - 4, Theme.TEXT_MUTED);
        }
    }
}
