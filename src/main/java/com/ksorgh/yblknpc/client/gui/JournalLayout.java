package com.ksorgh.yblknpc.client.gui;

import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** All coordinates use scaled GUI pixels, including the clickable button bounds. */
public final class JournalLayout {
    private static final int GAP = 3;

    public record Rect(int x, int y, int width, int height) {
        boolean intersects(Rect other) {
            return x < other.x + other.width && other.x < x + width
                    && y < other.y + other.height && other.y < y + height;
        }
    }

    private JournalLayout() {}

    @Nullable
    public static Rect hud(int w, int h, int width, int height) {
        List<Rect> occupied = new ArrayList<>();
        hudEffects(w, occupied);
        avoidPlayerHud(w, h, occupied);
        return choose(w, h, width, height, occupied, w - width - GAP, h / 3);
    }

    private static void avoidPlayerHud(int w, int h, List<Rect> occupied) {
        // Forge maintains these offsets for stacked armor, health, absorption and mount bars.
        var game = Minecraft.getInstance();
        var gui = game.gui;
        int bars = gui instanceof ForgeGui forge ? Math.max(forge.leftHeight, forge.rightHeight) : 65;
        bars = Math.max(65, bars);
        int hotbarHalf = game.player != null && !game.player.getOffhandItem().isEmpty() ? 122 : 94;
        occupied.add(new Rect(w / 2 - hotbarHalf, h - bars, hotbarHalf * 2, bars));
        occupied.add(new Rect(w / 2 - 9, h / 2 - 9, 18, 18));
    }

    private static void hudEffects(int width, List<Rect> occupied) {
        var game = Minecraft.getInstance();
        if (game.player == null) return;
        int good = 0, other = 0;
        for (var effect : game.player.getActiveEffects()) {
            if (!effect.showIcon() || !IClientMobEffectExtensions.of(effect).isVisibleInGui(effect)) continue;
            if (effect.getEffect().isBeneficial()) good++;
            else other++;
        }
        if (good + other == 0) return;
        int columns = Math.max(1, width / 25);
        int goodRows = Math.max(1, (good + columns - 1) / columns);
        int otherRows = (other + columns - 1) / columns;
        int span = Math.min(width, 25 * Math.max(good, other));
        occupied.add(new Rect(width - span, 0, span, (game.isDemo() ? 16 : 1) + 26 * (goodRows + otherRows)));
    }

    @Nullable
    static Rect button(AbstractContainerScreen<?> screen, boolean creative, @Nullable Rect actualEffects) {
        int w = screen.width, h = screen.height;
        int x = screen.getGuiLeft(), y = screen.getGuiTop();
        int invWidth = screen.getXSize(), invHeight = screen.getYSize();
        List<Rect> occupied = new ArrayList<>();
        avoidPlayerHud(w, h, occupied);
        if (actualEffects != null) occupied.add(actualEffects);
        // HUD effects remain visible when the inventory is too narrow for its side panel.
        if (w - (x + invWidth + 2) < 32) hudEffects(w, occupied);
        int topMargin = creative ? 30 : 0;
        for (var child : screen.children()) {
            if (!(child instanceof AbstractWidget widget) || !widget.visible || child instanceof JournalButton) continue;
            occupied.add(new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            // Forge renders a centered page number between its two page buttons above the creative tabs.
            if (creative && widget.getY() == y - 50) topMargin = 50;
        }
        occupied.add(new Rect(x, y - topMargin, invWidth, invHeight + topMargin + (creative ? 30 : 0)));
        if (screen instanceof InventoryScreen inventory && inventory.getRecipeBookComponent().isVisible()) {
            int bookX = (w - 147) / 2 - (w < 379 ? 0 : 86);
            occupied.add(new Rect(bookX - 30, (h - 166) / 2, 177, 166));
        }
        return choose(w, h, JournalButton.SIZE, JournalButton.SIZE, occupied,
                x + invWidth - JournalButton.SIZE, y - JournalButton.SIZE - GAP);
    }

    @Nullable
    private static Rect choose(int w, int h, int width, int height, List<Rect> occupied, int invX, int invY) {
        int right = w - width - GAP, bottom = h - height - GAP;
        if (right < GAP || bottom < GAP) return null;
        var anchor = Theme.config(ClientConfig.JOURNAL_ANCHOR, ClientConfig.JournalAnchor.TOP_LEFT);
        int x = switch (anchor) {
            case TOP_RIGHT, BOTTOM_RIGHT -> right;
            case INVENTORY -> invX;
            default -> GAP;
        };
        int y = switch (anchor) {
            case BOTTOM_LEFT, BOTTOM_RIGHT -> bottom;
            case INVENTORY -> invY;
            default -> GAP;
        };
        x = Mth.clamp(x + Theme.config(ClientConfig.JOURNAL_BUTTON_X, 0), GAP, right);
        y = Mth.clamp(y + Theme.config(ClientConfig.JOURNAL_BUTTON_Y, 0), GAP, bottom);
        Rect preferred = new Rect(x, y, width, height);
        if (clear(preferred, occupied)) return preferred;
        // The nearest valid rectangle touches an obstacle edge or the viewport edge.
        List<Integer> xs = new ArrayList<>(List.of(x, GAP, right));
        List<Integer> ys = new ArrayList<>(List.of(y, GAP, bottom));
        for (Rect area : occupied) {
            xs.add(Mth.clamp(area.x - width - GAP, GAP, right));
            xs.add(Mth.clamp(area.x + area.width + GAP, GAP, right));
            ys.add(Mth.clamp(area.y - height - GAP, GAP, bottom));
            ys.add(Mth.clamp(area.y + area.height + GAP, GAP, bottom));
        }
        Rect best = null;
        long distance = Long.MAX_VALUE;
        for (int cx : xs) for (int cy : ys) {
            long d = (long)(cx - x) * (cx - x) + (long)(cy - y) * (cy - y);
            if (d >= distance) continue;
            Rect candidate = new Rect(cx, cy, width, height);
            if (clear(candidate, occupied)) {
                best = candidate;
                distance = d;
            }
        }
        return best;
    }

    private static boolean clear(Rect rect, List<Rect> occupied) {
        for (Rect area : occupied) if (rect.intersects(area)) return false;
        return true;
    }
}
