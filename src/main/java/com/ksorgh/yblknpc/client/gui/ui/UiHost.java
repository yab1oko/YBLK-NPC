package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs an element tree inside a screen: rendering with the open animation, popups, focus, mouse capture
 * and delayed tooltips. Shared by plain screens and container screens.
 */
public final class UiHost {
    private static final long TOOLTIP_DELAY_MS = 350L;
    private static final int TOOLTIP_MAX_WIDTH = 220;

    private final UiContainer root = new UiContainer();
    private final List<UiPopup> popups = new ArrayList<>();
    private final AnimatedFloat open = new AnimatedFloat(1.0F, 11.0F);
    @Nullable
    private UiElement focused;
    @Nullable
    private UiElement captured;
    @Nullable
    private UiElement tooltipTarget;
    private long tooltipSince;
    private int screenWidth;
    private int screenHeight;
    private int mouseX;
    private int mouseY;

    @Nullable
    private Component toast;
    private int toastColor;
    private long toastUntil;
    private final AnimatedFloat toastAnim = new AnimatedFloat(0.0F, 14.0F);

    // Focus requested while a click is being dispatched; applied once the click is done.
    private boolean dispatchingClick;
    @Nullable
    private UiElement clickFocus;

    public UiHost() {
        root.host = this;
    }

    public UiContainer root() {
        return root;
    }

    public int screenWidth() {
        return screenWidth;
    }

    public int screenHeight() {
        return screenHeight;
    }

    /** Mouse position of the last rendered frame, in screen space. */
    public int mouseX() {
        return mouseX;
    }

    public int mouseY() {
        return mouseY;
    }

    /** Clears the tree for a rebuild after the screen was (re)initialized. */
    public void reset(int width, int height) {
        this.screenWidth = width;
        this.screenHeight = height;
        root.onClose();
        root.clear();
        popups.clear();
        focused = null;
        captured = null;
        tooltipTarget = null;
    }

    public void playOpenAnimation() {
        open.snap(0.0F);
        open.setTarget(1.0F);
    }

    /** Eased 0..1 progress of the screen opening animation. */
    public float openProgress() {
        float t = open.get();
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    /** Shows a short notice at the top of the screen. */
    public void toast(Component message, int color) {
        this.toast = message;
        this.toastColor = color;
        this.toastUntil = Util.getMillis() + 2600L;
        toastAnim.setTarget(1.0F);
    }

    private void renderToast(GuiGraphics g) {
        if (toast == null) {
            return;
        }
        if (Util.getMillis() > toastUntil) {
            toastAnim.setTarget(0.0F);
        }
        float t = toastAnim.get();
        if (t <= 0.01F && toastAnim.target() == 0.0F) {
            toast = null;
            return;
        }
        Font font = Minecraft.getInstance().font;
        int w = font.width(toast) + 24;
        int h = 18;
        float x = (screenWidth - w) / 2.0F;
        float y = 6 + (t - 1.0F) * 10.0F;
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 1300.0F);
        UiRender.pushAlpha(t);
        Theme.drawTooltip(g, x, y, w, h, UiRender.withAlpha(toastColor, 0.6F));
        UiRender.circle(g, x + 9, y + h / 2.0F, 2.5F, toastColor);
        UiRender.text(g, font, toast, x + 16, y + 5, Theme.TOOLTIP_TEXT);
        UiRender.popAlpha();
        g.pose().popPose();
    }

    // ---- popups ----------------------------------------------------------------------------------------------

    public void openPopup(UiPopup popup) {
        popup.host = this;
        popups.add(popup);
    }

    public void closePopup(UiPopup popup) {
        if (popups.remove(popup)) {
            if (focused != null && isInside(focused, popup)) {
                setFocused(null);
            }
            if (captured != null && isInside(captured, popup)) {
                captured = null;
            }
            popup.notifyClosed();
            popup.host = null;
        }
    }

    public void closeAllPopups() {
        for (UiPopup popup : List.copyOf(popups)) {
            closePopup(popup);
        }
    }

    public boolean hasPopup() {
        return !popups.isEmpty();
    }

    @Nullable
    private UiPopup topPopup() {
        return popups.isEmpty() ? null : popups.get(popups.size() - 1);
    }

    private static boolean isInside(UiElement element, UiContainer container) {
        for (UiElement e = element; e != null; e = e.parent) {
            if (e == container) {
                return true;
            }
        }
        return false;
    }

    // ---- focus and capture -----------------------------------------------------------------------------------

    @Nullable
    public UiElement getFocused() {
        return focused;
    }

    public void setFocused(@Nullable UiElement element) {
        if (dispatchingClick) {
            clickFocus = element;
            return;
        }
        applyFocus(element);
    }

    private void applyFocus(@Nullable UiElement element) {
        if (element == focused) {
            return;
        }
        UiElement old = focused;
        focused = element;
        if (old != null) {
            old.onFocusChanged(false);
        }
        if (element != null) {
            element.onFocusChanged(true);
        }
    }

    void capture(UiElement element) {
        captured = element;
    }

    // ---- rendering -------------------------------------------------------------------------------------------

    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        float progress = openProgress();
        UiRender.pushAlpha(progress);
        g.pose().pushPose();
        // Pixel-perfect themes only fade in: a scaled or shifted screen would put textures between pixels.
        if (!Theme.pixelPerfect()) {
            float scale = 0.97F + 0.03F * progress;
            g.pose().translate(screenWidth / 2.0F, screenHeight / 2.0F + (1.0F - progress) * 6.0F, 0.0F);
            g.pose().scale(scale, scale, 1.0F);
            g.pose().translate(-screenWidth / 2.0F, -screenHeight / 2.0F, 0.0F);
        }

        UiPopup top = topPopup();
        boolean overPopup = top != null && top.isMouseOver(mouseX, mouseY);
        boolean blocked = top != null;
        root.render(g, blocked ? -10000 : mouseX, blocked ? -10000 : mouseY, partialTick);
        for (int i = 0; i < popups.size(); i++) {
            UiPopup popup = popups.get(i);
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 300.0F + i * 50.0F);
            boolean active = popup == top && overPopup;
            popup.render(g, active ? mouseX : -10000, active ? mouseY : -10000, partialTick);
            g.pose().popPose();
        }
        g.pose().popPose();

        renderTooltip(g, mouseX, mouseY, top);
        UiRender.popAlpha();
        renderToast(g);
    }

    private void renderTooltip(GuiGraphics g, int mouseX, int mouseY, @Nullable UiPopup top) {
        UiElement target;
        if (captured != null) {
            target = null;
        } else if (top != null) {
            target = top.isMouseOver(mouseX, mouseY) ? top.findTooltipTarget(mouseX, mouseY) : null;
        } else {
            target = root.findTooltipTarget(mouseX, mouseY);
        }
        long now = Util.getMillis();
        if (target != tooltipTarget) {
            tooltipTarget = target;
            tooltipSince = now;
        }
        if (target == null || now - tooltipSince < TOOLTIP_DELAY_MS) {
            return;
        }
        List<Component> lines = target.getTooltip();
        if (lines == null || lines.isEmpty()) {
            return;
        }
        drawTooltip(g, lines, mouseX, mouseY, screenWidth, screenHeight);
    }

    /** Draws a tooltip box in the interface style. */
    public static void drawTooltip(GuiGraphics g, List<Component> lines, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            List<FormattedCharSequence> split = font.split(lines.get(i), TOOLTIP_MAX_WIDTH);
            wrapped.addAll(split.isEmpty() ? List.of(FormattedCharSequence.EMPTY) : split);
        }
        int textWidth = 0;
        for (FormattedCharSequence line : wrapped) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int w = textWidth + 12;
        int h = wrapped.size() * 10 + 8;
        int x = mouseX + 10;
        int y = mouseY + 10;
        if (x + w > screenWidth - 4) {
            x = Math.max(4, mouseX - w - 6);
        }
        if (y + h > screenHeight - 4) {
            y = Math.max(4, screenHeight - h - 4);
        }
        g.pose().pushPose();
        // Above item icons in popups, which the item renderer lifts by up to 250 more.
        g.pose().translate(0.0F, 0.0F, 1200.0F);
        Theme.drawTooltip(g, x, y, w, h, Theme.accent(0x50));
        for (int i = 0; i < wrapped.size(); i++) {
            UiRender.text(g, font, wrapped.get(i), x + 6, y + 5 + i * 10, i == 0 ? Theme.TOOLTIP_TEXT : Theme.TOOLTIP_DIM);
        }
        g.pose().popPose();
    }

    // ---- input -----------------------------------------------------------------------------------------------

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        UiPopup top = topPopup();
        if (top != null && !top.isMouseOver(mouseX, mouseY)) {
            if (top.closesOnOutsideClick()) {
                closePopup(top);
            }
            return true;
        }
        UiContainer target = top != null ? top : root;
        dispatchingClick = true;
        clickFocus = null;
        boolean handled;
        try {
            handled = target.mouseClicked(mouseX, mouseY, button);
        } finally {
            dispatchingClick = false;
        }
        applyFocus(clickFocus);
        return handled || top != null;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (captured != null) {
            UiElement element = captured;
            captured = null;
            element.mouseReleased(mouseX, mouseY + element.scrollOffsetY(), button);
            return true;
        }
        UiPopup top = topPopup();
        return (top != null ? top : root).mouseReleased(mouseX, mouseY, button);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (captured != null) {
            return captured.mouseDragged(mouseX, mouseY + captured.scrollOffsetY(), button, dragX, dragY);
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        UiPopup top = topPopup();
        if (top != null) {
            return top.isMouseOver(mouseX, mouseY) && top.mouseScrolled(mouseX, mouseY, delta);
        }
        return root.mouseScrolled(mouseX, mouseY, delta);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (focused != null && focused.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            UiPopup top = topPopup();
            if (top != null) {
                closePopup(top);
                return true;
            }
            if (focused != null) {
                setFocused(null);
                return true;
            }
        }
        return false;
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return focused != null && focused.charTyped(codePoint, modifiers);
    }

    /** Whether a text input currently owns the keyboard, so screen shortcuts must not fire. */
    public boolean isTyping() {
        return focused instanceof UiTextField;
    }

    public void tick() {
        root.tick();
        for (UiPopup popup : List.copyOf(popups)) {
            popup.tick();
        }
    }

    public void close() {
        closeAllPopups();
        root.onClose();
    }
}
