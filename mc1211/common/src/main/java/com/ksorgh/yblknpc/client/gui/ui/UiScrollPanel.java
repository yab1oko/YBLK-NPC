package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A clipped viewport whose children scroll vertically with smooth easing and a draggable scrollbar. */
public class UiScrollPanel extends UiContainer {
    private static final int BAR_WIDTH = 3;
    private static final int SCROLL_STEP = 24;

    private final AnimatedFloat scroll = new AnimatedFloat(0.0F, 18.0F);
    private final AnimatedFloat barHover = new AnimatedFloat(0.0F, 14.0F);
    private int bottomPadding = 6;
    private boolean draggingBar;
    private double dragStartMouse;
    private float dragStartScroll;

    public UiScrollPanel setBottomPadding(int padding) {
        this.bottomPadding = padding;
        return this;
    }

    @Override
    public double childScrollY() {
        return scroll.get();
    }

    public int contentHeight() {
        return contentBottom() - y + bottomPadding;
    }

    public float maxScroll() {
        return Math.max(0, contentHeight() - height);
    }

    public void scrollTo(float value, boolean animate) {
        float clamped = Mth.clamp(value, 0.0F, maxScroll());
        if (animate) {
            scroll.setTarget(clamped);
        } else {
            scroll.snap(clamped);
        }
    }

    public void scrollToTop() {
        scroll.snap(0.0F);
    }

    @Override
    protected boolean acceptsChildMouse(double mouseX, double mouseY) {
        return super.isMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Content may shrink (e.g. a collapsed section), so the target is clamped every frame.
        if (scroll.target() > maxScroll()) {
            scroll.setTarget(maxScroll());
        }
        drawBackground(g, mouseX, mouseY, partialTick);
        float offset = scroll.get();
        if (Theme.pixelPerfect()) {
            offset = Math.round(offset);
        }
        boolean inside = isMouseOver(mouseX, mouseY);
        int childMouseX = inside ? mouseX : -10000;
        int childMouseY = inside ? (int) Math.floor(mouseY + offset) : -10000;

        UiRender.pushScissor(g, x, y, width, height);
        g.pose().pushPose();
        g.pose().translate(0.0F, -offset, 0.0F);
        drawChildren(g, childMouseX, childMouseY, partialTick);
        g.pose().popPose();
        UiRender.popScissor(g);

        drawScrollbar(g, mouseX, mouseY);
    }

    private void drawScrollbar(GuiGraphics g, int mouseX, int mouseY) {
        float max = maxScroll();
        if (max <= 0) {
            return;
        }
        float viewRatio = height / (float) contentHeight();
        float barHeight = Math.max(16.0F, height * viewRatio);
        float barY = y + (height - barHeight) * (scroll.get() / max);
        boolean overBar = mouseX >= right() - BAR_WIDTH - 3 && mouseX < right() && mouseY >= y && mouseY < bottom();
        barHover.setTarget(overBar || draggingBar ? 1.0F : 0.0F);
        float h = barHover.get();
        float barW = BAR_WIDTH + h;
        int color = UiRender.lerpColor(Theme.SCROLLBAR, Theme.accent(0xD0), h);
        UiRender.roundedRect(g, right() - barW - 1, barY, barW, barHeight, barW / 2.0F, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 0 && maxScroll() > 0 && mouseX >= right() - BAR_WIDTH - 3) {
            draggingBar = true;
            dragStartMouse = mouseY;
            dragStartScroll = scroll.target();
            captureMouse();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingBar) {
            float viewRatio = height / (float) contentHeight();
            float barHeight = Math.max(16.0F, height * viewRatio);
            float track = height - barHeight;
            if (track > 0) {
                float delta = (float) (mouseY - dragStartMouse) / track * maxScroll();
                scrollTo(dragStartScroll + delta, false);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingBar) {
            draggingBar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!visible || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (super.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }
        if (maxScroll() <= 0) {
            return false;
        }
        scrollTo(scroll.target() - (float) delta * SCROLL_STEP, true);
        return true;
    }
}
