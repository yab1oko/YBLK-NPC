package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/** A floating panel drawn above the screen content, e.g. a dropdown list or a color picker. */
public class UiPopup extends UiContainer {
    private final AnimatedFloat appear = new AnimatedFloat(0.0F, 22.0F);
    private boolean closeOnOutsideClick = true;
    @Nullable
    private Runnable onClosed;

    public UiPopup() {
        appear.setTarget(1.0F);
    }

    public UiPopup closeOnOutsideClick(boolean value) {
        this.closeOnOutsideClick = value;
        return this;
    }

    public boolean closesOnOutsideClick() {
        return closeOnOutsideClick;
    }

    public UiPopup onClosed(@Nullable Runnable onClosed) {
        this.onClosed = onClosed;
        return this;
    }

    void notifyClosed() {
        onClose();
        if (onClosed != null) {
            onClosed.run();
        }
    }

    public void close() {
        UiHost host = host();
        if (host != null) {
            host.closePopup(this);
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = appear.get();
        UiRender.pushAlpha(t);
        g.pose().pushPose();
        // In front of 3D entity previews, which are drawn with depth.
        g.pose().translate(0.0F, Theme.pixelPerfect() ? 0.0F : (1.0F - t) * -4.0F, 400.0F);
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().popPose();
        UiRender.popAlpha();
    }

    @Override
    protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if ((Theme.SHADOW >>> 24) != 0) {
            UiRender.shadow(g, x, y, width, height, Theme.RADIUS, 6, Theme.SHADOW);
        }
        Theme.drawPanel(g, x, y, width, height, Theme.RADIUS, Theme.panelRaised() | 0xFF000000, true);
    }

    /** Places the popup under (or above, if there is no room) the anchor, kept inside the screen. */
    public void placeNear(UiElement anchor, int popupWidth, int popupHeight, int screenWidth, int screenHeight) {
        int ax = anchor.getX();
        int ay = anchor.screenY();
        int px = Math.max(4, Math.min(ax, screenWidth - popupWidth - 4));
        int py = ay + anchor.getHeight() + 2;
        if (py + popupHeight > screenHeight - 4) {
            py = Math.max(4, ay - popupHeight - 2);
        }
        setBounds(px, py, popupWidth, popupHeight);
    }
}
