package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/** Modal message box with a title, wrapped text and a row of buttons, centered on the screen. */
public final class UiDialog extends UiPopup {
    public record Choice(Component label, UiButton.Style style, Runnable action) {
    }

    private final Component title;
    private final UiLabel message;

    private UiDialog(Component title, Component message) {
        this.title = title;
        this.message = add(new UiLabel(message).color(Theme.TEXT_DIM).wrap());
        closeOnOutsideClick(false);
    }

    public static UiDialog open(UiHost host, Component title, Component message, List<Choice> choices) {
        UiDialog dialog = new UiDialog(title, message);
        int w = Math.min(260, host.screenWidth() - 20);
        dialog.message.setBounds(0, 0, w - 20, 10);
        int textHeight = dialog.message.wrappedHeight();
        int h = 30 + textHeight + 10 + Theme.CONTROL_HEIGHT + 10;
        int x = (host.screenWidth() - w) / 2;
        int y = (host.screenHeight() - h) / 2;
        dialog.setBounds(x, y, w, h);
        dialog.message.setBounds(x + 10, y + 26, w - 20, textHeight);
        int gap = 4;
        int bw = (w - 20 - gap * (choices.size() - 1)) / Math.max(1, choices.size());
        for (int i = 0; i < choices.size(); i++) {
            Choice choice = choices.get(i);
            dialog.add(new UiButton(choice.label(), () -> {
                dialog.close();
                choice.action().run();
            }).style(choice.style())).setBounds(x + 10 + i * (bw + gap), y + h - Theme.CONTROL_HEIGHT - 10, bw, Theme.CONTROL_HEIGHT);
        }
        host.openPopup(dialog);
        return dialog;
    }

    /** Asks for a line of text; {@code onDone} receives it when confirmed. */
    public static void prompt(UiHost host, Component title, String initial, Component confirm, Consumer<String> onDone) {
        UiDialog dialog = new UiDialog(title, Component.empty());
        int w = Math.min(240, host.screenWidth() - 20);
        int h = 26 + Theme.CONTROL_HEIGHT + 10 + Theme.CONTROL_HEIGHT + 10;
        int x = (host.screenWidth() - w) / 2;
        int y = (host.screenHeight() - h) / 2;
        dialog.setBounds(x, y, w, h);
        UiTextField field = dialog.add(new UiTextField(title));
        field.setValue(initial);
        field.setBounds(x + 10, y + 26, w - 20, Theme.CONTROL_HEIGHT);
        int bw = (w - 24) / 2;
        dialog.add(new UiButton(com.ksorgh.yblknpc.util.Lang.gui("common.cancel"), dialog::close).style(UiButton.Style.GHOST))
                .setBounds(x + 10, y + h - Theme.CONTROL_HEIGHT - 10, bw, Theme.CONTROL_HEIGHT);
        Runnable submit = () -> {
            dialog.close();
            onDone.accept(field.getValue());
        };
        field.onEnter(submit);
        dialog.add(new UiButton(confirm, submit).style(UiButton.Style.PRIMARY)).setBounds(x + w - 10 - bw, y + h - Theme.CONTROL_HEIGHT - 10, bw, Theme.CONTROL_HEIGHT);
        host.openPopup(dialog);
        field.requestFocus();
    }

    @Override
    protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        UiRender.rect(g, -2000, -2000, 6000, 6000, 0x60000000);
        super.drawBackground(g, mouseX, mouseY, partialTick);
        if (Theme.current().titleMark()) {
            UiRender.roundedRect(g, x + 10, y + 9, 3, 10, 1.5F, Theme.accent());
        }
        UiRender.text(g, font(), title, x + 17, y + 10, Theme.TEXT);
    }
}
