package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** An element holding other elements; events go to the top-most child first. */
public class UiContainer extends UiElement {
    protected final List<UiElement> children = new ArrayList<>();
    @Nullable
    UiHost host;

    public <T extends UiElement> T add(T child) {
        child.parent = this;
        children.add(child);
        return child;
    }

    public void remove(UiElement child) {
        if (children.remove(child)) {
            child.parent = null;
        }
    }

    public void clear() {
        for (UiElement child : children) {
            child.parent = null;
        }
        children.clear();
    }

    public List<UiElement> children() {
        return Collections.unmodifiableList(children);
    }

    /** Scroll distance applied to the children's space. */
    public double childScrollY() {
        return 0.0;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawBackground(g, mouseX, mouseY, partialTick);
        drawChildren(g, mouseX, mouseY, partialTick);
    }

    protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    protected void drawChildren(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (UiElement child : List.copyOf(children)) {
            child.render(g, mouseX, mouseY, partialTick);
        }
    }

    /** Whether children may receive the mouse at this point; scroll panels reject points outside the viewport. */
    protected boolean acceptsChildMouse(double mouseX, double mouseY) {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !enabled || !acceptsChildMouse(mouseX, mouseY)) {
            return false;
        }
        double localY = mouseY + childScrollY();
        for (int i = children.size() - 1; i >= 0; i--) {
            UiElement child = children.get(i);
            if (child.visible && child.enabled && child.mouseClicked(mouseX, localY, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        double localY = mouseY + childScrollY();
        boolean handled = false;
        for (int i = children.size() - 1; i >= 0; i--) {
            UiElement child = children.get(i);
            if (child.visible) {
                handled |= child.mouseReleased(mouseX, localY, button);
            }
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!visible || !acceptsChildMouse(mouseX, mouseY)) {
            return false;
        }
        double localY = mouseY + childScrollY();
        for (int i = children.size() - 1; i >= 0; i--) {
            UiElement child = children.get(i);
            if (child.visible && child.enabled && child.isMouseOver(mouseX, localY)
                    && child.mouseScrolled(mouseX, localY, delta)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        for (UiElement child : List.copyOf(children)) {
            child.tick();
        }
    }

    @Override
    public void onClose() {
        for (UiElement child : children) {
            child.onClose();
        }
    }

    @Override
    @Nullable
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        if (!visible) {
            return null;
        }
        if (acceptsChildMouse(mouseX, mouseY)) {
            double localY = mouseY + childScrollY();
            for (int i = children.size() - 1; i >= 0; i--) {
                UiElement found = children.get(i).findTooltipTarget(mouseX, localY);
                if (found != null) {
                    return found;
                }
            }
        }
        return super.findTooltipTarget(mouseX, mouseY);
    }

    /** Lowest bottom edge of the visible children, in content space. */
    public int contentBottom() {
        int bottom = y;
        for (UiElement child : children) {
            if (child.visible) {
                bottom = Math.max(bottom, child.bottom());
            }
        }
        return bottom;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        // The root container spans the whole screen without explicit bounds.
        return host != null || super.isMouseOver(mouseX, mouseY);
    }
}
