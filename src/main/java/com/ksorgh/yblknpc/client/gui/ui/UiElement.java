package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Base of every interface element. Coordinates are GUI pixels in the space of the parent's content;
 * only scroll panels shift that space (see {@link UiContainer#childScrollY()}).
 */
public abstract class UiElement {
    protected int x;
    protected int y;
    protected int width;
    protected int height;
    protected boolean visible = true;
    protected boolean enabled = true;
    @Nullable
    private BooleanSupplier enabledWhen;
    protected boolean hovered;
    protected final AnimatedFloat hoverAnim = new AnimatedFloat(0.0F, 16.0F);

    @Nullable
    UiContainer parent;
    @Nullable
    private Supplier<List<Component>> tooltip;

    public UiElement setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        layout();
        return this;
    }

    public void setPosition(int x, int y) {
        setBounds(x, y, width, height);
    }

    /** Positions children after a bounds change. */
    protected void layout() {
    }

    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!visible) {
            return;
        }
        if (enabledWhen != null) {
            enabled = enabledWhen.getAsBoolean();
        }
        hovered = enabled && isMouseOver(mouseX, mouseY);
        hoverAnim.setTarget(hovered ? 1.0F : 0.0F);
        draw(g, mouseX, mouseY, partialTick);
    }

    protected abstract void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick);

    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return false;
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return false;
    }

    public void tick() {
    }

    public void onFocusChanged(boolean focused) {
    }

    /** Called when the host screen closes, e.g. to commit a half-typed value. */
    public void onClose() {
    }

    // ---- tree ------------------------------------------------------------------------------------------------

    @Nullable
    public UiHost host() {
        UiElement element = this;
        while (element.parent != null) {
            element = element.parent;
        }
        return element instanceof UiContainer container ? container.host : null;
    }

    @Nullable
    public UiContainer parent() {
        return parent;
    }

    /** Distance to add to a screen-space Y to get this element's local Y. */
    public double scrollOffsetY() {
        double offset = 0.0;
        for (UiContainer p = parent; p != null; p = p.parent) {
            offset += p.childScrollY();
        }
        return offset;
    }

    public int screenY() {
        return (int) Math.round(y - scrollOffsetY());
    }

    public boolean isFocused() {
        UiHost host = host();
        return host != null && host.getFocused() == this;
    }

    public void requestFocus() {
        UiHost host = host();
        if (host != null) {
            host.setFocused(this);
        }
    }

    /** Routes the following drag and release events to this element, wherever the mouse goes. */
    protected void captureMouse() {
        UiHost host = host();
        if (host != null) {
            host.capture(this);
        }
    }

    // ---- tooltip ---------------------------------------------------------------------------------------------

    public UiElement tooltip(Component... lines) {
        List<Component> list = List.of(lines);
        this.tooltip = list.isEmpty() ? null : () -> list;
        return this;
    }

    public UiElement tooltip(@Nullable Supplier<List<Component>> tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    @Nullable
    public List<Component> getTooltip() {
        return tooltip != null ? tooltip.get() : null;
    }

    /** The innermost element under the mouse that has a tooltip. */
    @Nullable
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) && tooltip != null ? this : null;
    }

    // ---- state -----------------------------------------------------------------------------------------------

    public boolean isVisible() {
        return visible;
    }

    public UiElement setVisible(boolean visible) {
        this.visible = visible;
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public UiElement setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /** Enabled while the condition holds, checked every frame (e.g. buttons that need a selection). */
    public UiElement enabledWhen(BooleanSupplier condition) {
        this.enabledWhen = condition;
        this.enabled = condition.getAsBoolean();
        return this;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int right() {
        return x + width;
    }

    public int bottom() {
        return y + height;
    }

    protected static Font font() {
        return Minecraft.getInstance().font;
    }

    protected static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
