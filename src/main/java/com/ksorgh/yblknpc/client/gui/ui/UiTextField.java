package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Text input in the interface style. Text editing itself (cursor, selection, clipboard) is delegated to a
 * borderless vanilla {@link EditBox}.
 */
public class UiTextField extends UiElement {
    protected final EditBox box;
    private final AnimatedFloat focusAnim = new AnimatedFloat(0.0F, 16.0F);
    private Predicate<String> validator = text -> true;
    @Nullable
    private Consumer<String> onChange;
    @Nullable
    private Consumer<String> onCommit;
    @Nullable
    private Runnable onEnter;
    private boolean silent;
    @Nullable
    private Component hint;
    private int colorsVersion = -1;

    public UiTextField(Component narration) {
        box = new EditBox(font(), 0, 0, 0, 8, narration);
        box.setBordered(false);
        box.setMaxLength(256);
        box.setResponder(this::handleChange);
        applyColors();
    }

    public UiTextField placeholder(Component hint) {
        this.hint = hint;
        applyColors();
        return this;
    }

    /** Text colors of the current theme; set again when the theme changes. */
    private void applyColors() {
        colorsVersion = Theme.version();
        box.setTextColor(Theme.FIELD_TEXT);
        box.setTextColorUneditable(Theme.FIELD_TEXT_MUTED);
        if (hint != null) {
            box.setHint(hint.copy().withStyle(style -> style.withColor(Theme.FIELD_TEXT_MUTED & 0xFFFFFF)));
        }
    }

    public UiTextField maxLength(int length) {
        box.setMaxLength(length);
        return this;
    }

    /** Characters the field accepts while typing. */
    public UiTextField filter(Predicate<String> filter) {
        box.setFilter(filter);
        return this;
    }

    /** Marks the field red while the text is not valid. */
    public UiTextField validator(Predicate<String> validator) {
        this.validator = validator;
        return this;
    }

    /** Called on every edit. */
    public UiTextField onChange(@Nullable Consumer<String> onChange) {
        this.onChange = onChange;
        return this;
    }

    /** Called after Enter has committed the value. */
    public UiTextField onEnter(@Nullable Runnable onEnter) {
        this.onEnter = onEnter;
        return this;
    }

    /** Called when the field loses focus or Enter is pressed. */
    public UiTextField onCommit(@Nullable Consumer<String> onCommit) {
        this.onCommit = onCommit;
        return this;
    }

    public String getValue() {
        return box.getValue();
    }

    /** Sets the text without firing the change listener. */
    public void setValue(String value) {
        silent = true;
        try {
            box.setValue(value);
            box.moveCursorToStart();
        } finally {
            silent = false;
        }
    }

    public boolean isValid() {
        return validator.test(box.getValue());
    }

    @Override
    public UiElement setEnabled(boolean enabled) {
        box.setEditable(enabled);
        return super.setEnabled(enabled);
    }

    private void handleChange(String value) {
        if (!silent && onChange != null) {
            onChange.accept(value);
        }
    }

    protected void commit() {
        if (onCommit != null) {
            onCommit.accept(box.getValue());
        }
    }

    @Override
    protected void layout() {
        box.setX(x + 5);
        box.setY(y + (height - 8) / 2 + 1);
        box.setWidth(Math.max(1, width - 10));
        box.setHeight(8);
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        focusAnim.setTarget(isFocused() ? 1.0F : 0.0F);
        float f = focusAnim.get();
        float h = hoverAnim.get();
        Theme.drawField(g, x, y, width, height, h, f, !isValid());
        if (colorsVersion != Theme.version()) {
            applyColors();
        }
        UiRender.pushScissor(g, x + 2, y, width - 4, height);
        if ("light".equals(Theme.current().id())) {
            // EditBox always asks for shadowed text, even on a light field. Keep its cursor and selection logic.
            GuiGraphics field = new GuiGraphics(net.minecraft.client.Minecraft.getInstance(), g.bufferSource()) {
                @Override public int drawString(net.minecraft.client.gui.Font font, net.minecraft.util.FormattedCharSequence text,
                                                int x, int y, int color) { return g.drawString(font, text, x, y, color, false); }
                @Override public int drawString(net.minecraft.client.gui.Font font, Component text, int x, int y, int color) {
                    return g.drawString(font, text, x, y, color, false);
                }
                @Override public int drawString(net.minecraft.client.gui.Font font, String text, int x, int y, int color) {
                    return g.drawString(font, text, x, y, color, false);
                }
            };
            field.pose().last().pose().set(g.pose().last().pose());
            box.render(field, mouseX, mouseY, partialTick);
        } else box.render(g, mouseX, mouseY, partialTick);
        UiRender.popScissor(g);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        requestFocus();
        if (button == 1 && enabled) {
            box.setValue("");
            return true;
        }
        box.setFocused(true);
        box.onClick(Mth.clamp(mouseX, box.getX(), box.getX() + box.getWidth()), box.getY());
        return true;
    }

    @Override
    public void onFocusChanged(boolean focused) {
        box.setFocused(focused);
        if (!focused) {
            commit();
        }
    }

    @Override
    public void onClose() {
        if (isFocused()) {
            commit();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            UiHost host = host();
            if (host != null) {
                host.setFocused(null);
            }
            if (onEnter != null) {
                onEnter.run();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            return false;
        }
        box.keyPressed(keyCode, scanCode, modifiers);
        // Swallow everything else so typing never triggers screen shortcuts or the inventory key.
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return box.charTyped(codePoint, modifiers);
    }

    @Override
    public void tick() {
        box.tick();
    }
}
