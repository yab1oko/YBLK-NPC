package com.ksorgh.yblknpc.r3journalqa;

import com.ksorgh.yblknpc.client.ClientJournal;
import com.ksorgh.yblknpc.client.gui.JournalButton;
import com.ksorgh.yblknpc.client.gui.JournalLayout;
import com.ksorgh.yblknpc.client.gui.screen.JournalScreen;
import com.ksorgh.yblknpc.config.ClientConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

import org.lwjgl.glfw.GLFW;

import java.nio.file.*;
import java.util.*;

/** Measures existing widget hitboxes and exercises the mouse event path used by Forge screens. */
@Mod.EventBusSubscriber(modid = "r3journalqa", value = Dist.CLIENT)
public final class JournalView {
    record Case(
            String screen,
            int count,
            boolean narrow,
            ClientConfig.JournalAnchor corner,
            int x,
            int y) {
        String id() {
            return screen + "-" + count + "-" + corner + "-" + (narrow ? "narrow" : "standard");
        }
    }

    static final ClientConfig.JournalAnchor LEFT = ClientConfig.JournalAnchor.TOP_LEFT,
            RIGHT = ClientConfig.JournalAnchor.TOP_RIGHT,
            LOW = ClientConfig.JournalAnchor.BOTTOM_LEFT;
    static final List<Case> cases =
            List.of(
                    new Case("hud", 0, false, LEFT, 0, 0),
                    new Case("hud", 3, false, LEFT, 0, 0),
                    new Case("hud", 12, false, LEFT, 0, 0),
                    new Case("hud", 12, false, RIGHT, 0, 0),
                    new Case("hud", 12, false, LOW, 9, -7),
                    new Case("inventory", 3, false, RIGHT, 0, 0),
                    new Case("inventory", 12, false, LEFT, 0, 0),
                    new Case("book", 12, false, RIGHT, 0, 0),
                    new Case("creative", 12, false, RIGHT, 0, 0),
                    new Case("creative-page", 12, false, LEFT, 0, 0),
                    new Case("book", 12, true, RIGHT, 0, 0),
                    new Case("inventory-hotbar", 0, true, LOW, 150, 0));
    static int index, age, frames;
    static boolean requested, arranged, clicked, done;

    static Case current() {
        return cases.get(index);
    }

    static void fail(Throwable t) {
        t.printStackTrace();
        JournalScene.write("result.txt", "FAIL " + current().id() + " " + t);
        done = true;
        Minecraft.getInstance().stop();
    }

    static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        var mc = Minecraft.getInstance();
        try {
            mc.options.pauseOnLostFocus = false;
            age++;
            if (mc.level == null || mc.player == null) {
                if (age % 20 == 0
                        && (mc.screen instanceof ConfirmScreen
                                || mc.screen instanceof BackupConfirmScreen))
                    mc.screen.children().stream()
                            .filter(Button.class::isInstance)
                            .map(Button.class::cast)
                            .filter(
                                    b ->
                                            b.getMessage()
                                                    .getString()
                                                    .toLowerCase(Locale.ROOT)
                                                    .matches(
                                                            ".*(continue|proceed|продолжить|загрузить).*"))
                            .findFirst()
                            .ifPresent(Button::onPress);
                return;
            }
            if (age > 550)
                throw new AssertionError(
                        "Client timeout (effects="
                                + mc.player.getActiveEffects().size()
                                + " journal="
                                + ClientJournal.tracked()
                                + " screen="
                                + mc.screen
                                + ")");
            Case c = current();
            if (!requested) {
                mc.setScreen(null);
                if (index == 0) {
                    require(
                            ClientConfig.JOURNAL_ANCHOR.get() == LEFT
                                    && ClientConfig.JOURNAL_BUTTON_X.get() == 0
                                    && ClientConfig.JOURNAL_BUTTON_Y.get() == 0,
                            "wrong fresh defaults");
                }
                boolean compact = c.screen.equals("inventory-hotbar");
                mc.options.guiScale().set(c.narrow ? 2 : 3);
                GLFW.glfwSetWindowSize(
                        mc.getWindow().getWindow(),
                        compact ? 640 : c.narrow ? 706 : 1920,
                        compact ? 480 : c.narrow ? 570 : 1080);
                mc.resizeDisplay();
                ClientConfig.JOURNAL_ANCHOR.set(c.corner);
                ClientConfig.JOURNAL_BUTTON_X.set(c.x);
                ClientConfig.JOURNAL_BUTTON_Y.set(c.y);
                Files.writeString(
                        JournalScene.DIR.resolve("request"),
                        index
                                + " "
                                + c.count
                                + " "
                                + (c.screen.startsWith("creative") ? "creative" : "survival"));
                requested = true;
                age = 0;
                return;
            }
            if (mc.player.getActiveEffects().size() != c.count
                    || ClientJournal.tracked() == null
                    || mc.gameMode.hasInfiniteItems() != c.screen.startsWith("creative")) return;
            if (!arranged) {
                if (age < 8) return;
                if (!c.screen.equals("hud")) {
                    mc.setScreen(new InventoryScreen(mc.player));
                    if (c.screen.equals("creative-page")) {
                        var creative = (CreativeModeInventoryScreen) mc.screen;
                        var arrow =
                                creative.children().stream()
                                        .filter(Button.class::isInstance)
                                        .map(Button.class::cast)
                                        .filter(b -> b.getMessage().getString().equals("<"))
                                        .findFirst()
                                        .orElseThrow();
                        ClientConfig.JOURNAL_BUTTON_X.set(arrow.getX() - 3);
                        ClientConfig.JOURNAL_BUTTON_Y.set(arrow.getY() - 3);
                    }
                    if (mc.screen instanceof InventoryScreen inv
                            && inv.getRecipeBookComponent().isVisible()
                                    != c.screen.equals("book")) {
                        inv.children().stream()
                                .filter(ImageButton.class::isInstance)
                                .map(ImageButton.class::cast)
                                .findFirst()
                                .orElseThrow()
                                .onPress();
                    }
                }
                arranged = true;
                frames = 0;
                return;
            }
            if (clicked) {
                if (!c.screen.equals("hud"))
                    require(
                            mc.screen instanceof JournalScreen,
                            "Mouse click failed to open journal");
                JournalScene.write("result.txt", "PASS " + c.id());
                if (++index >= cases.size()) {
                    JournalScene.write("result.txt", "COMPLETE");
                    done = true;
                    mc.stop();
                    return;
                }
                requested = arranged = clicked = false;
                age = 0;
            }
        } catch (Throwable t) {
            fail(t);
        }
    }

    static boolean overlaps(int x, int y, int w, int h, int bx, int by, int bw, int bh) {
        return x < bx + bw && x + w > bx && y < by + bh && y + h > by;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hud(RenderGuiEvent.Post event) {
        if (done || !arranged || clicked || !current().screen.equals("hud")) return;
        var mc = Minecraft.getInstance();
        Case c = current();
        if (mc.screen != null || ++frames < 5) return;
        try {
            int w = event.getGuiGraphics().guiWidth(), h = event.getGuiGraphics().guiHeight();
            var r = JournalLayout.hud(w, h, 150, 26);
            require(r != null, "HUD missing");
            int
                    good =
                            (int)
                                    mc.player.getActiveEffects().stream()
                                            .map(MobEffectInstance::getEffect)
                                            .filter(e -> e.isBeneficial())
                                            .count(),
                    bad = c.count - good;
            for (int k = 0; k < good; k++)
                require(
                        !overlaps(r.x(), r.y(), r.width(), r.height(), w - 25 * (k + 1), 1, 24, 24),
                        "HUD intersects beneficial effect");
            for (int k = 0; k < bad; k++)
                require(
                        !overlaps(
                                r.x(), r.y(), r.width(), r.height(), w - 25 * (k + 1), 27, 24, 24),
                        "HUD intersects harmful effect");
            require(
                    !overlaps(r.x(), r.y(), r.width(), r.height(), w / 2 - 92, h - 65, 184, 65),
                    "HUD overlaps bars");
            require(
                    !overlaps(r.x(), r.y(), r.width(), r.height(), w / 2 - 8, h / 2 - 8, 16, 16),
                    "HUD overlaps crosshair");
            if (c.corner == LEFT)
                require(r.x() == 3 && r.y() == 3, "Default top-left changed unexpectedly");
            if (c.corner == LOW)
                require(r.x() == 12 && r.y() == h - 26 - 3 - 7, "Requested offset lost");
            capture(event.getGuiGraphics(), w, h, r.x(), r.y(), r.width(), r.height());
            clicked = true;
        } catch (Throwable t) {
            fail(t);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void inventory(ScreenEvent.Render.Post event) {
        if (done
                || !arranged
                || clicked
                || current().screen.equals("hud")
                || !(event.getScreen() instanceof AbstractContainerScreen<?> inv)
                || ++frames < 5) return;
        Case c = current();
        try {
            var btn =
                    inv.children().stream()
                            .filter(JournalButton.class::isInstance)
                            .map(JournalButton.class::cast)
                            .findFirst()
                            .orElseThrow();
            require(btn.visible, "Inventory button hidden");
            int x = btn.getX(), y = btn.getY(), w = btn.getWidth(), h = btn.getHeight();
            require(
                    x >= 0 && y >= 0 && x + w <= inv.width && y + h <= inv.height,
                    "Off-screen journal button");
            int side = inv.getGuiLeft() + inv.getXSize() + 2, space = inv.width - side;
            if (c.count > 0 && space >= 32)
                require(
                        !overlaps(
                                x,
                                y,
                                w,
                                h,
                                side,
                                inv.getGuiTop(),
                                space >= 120 ? 120 : 32,
                                32 + (c.count - 1) * (c.count > 5 ? 132 / (c.count - 1) : 33)),
                        "Inventory effect panel overlap");
            if (c.screen.equals("book")) {
                require(
                        ((InventoryScreen) inv).getRecipeBookComponent().isVisible(),
                        "Recipe book closed");
                require((inv.width < 379) == c.narrow, "Incorrect narrow viewport " + inv.width);
            }
            if (c.screen.equals("inventory-hotbar")) {
                require(
                        inv.width == 320 && inv.height == 240,
                        "Expected 320x240 GUI, got " + inv.width + "x" + inv.height);
                require(
                        !overlaps(x, y, w, h, inv.width / 2 - 91, inv.height - 22, 182, 22),
                        "Inventory journal over background hotbar");
            }
            if (c.screen.equals("creative-page")) {
                var arrows =
                        inv.children().stream()
                                .filter(Button.class::isInstance)
                                .map(Button.class::cast)
                                .filter(b -> b.getMessage().getString().matches("[<>]"))
                                .toList();
                require(arrows.size() == 2, "Forge page arrows missing");
                for (var arrow : arrows)
                    require(
                            !overlaps(
                                    x,
                                    y,
                                    w,
                                    h,
                                    arrow.getX(),
                                    arrow.getY(),
                                    arrow.getWidth(),
                                    arrow.getHeight()),
                            "Journal overlapped Forge page arrow "
                                    + arrow.getMessage().getString());
                var next =
                        arrows.stream()
                                .filter(b -> b.getMessage().getString().equals(">"))
                                .findFirst()
                                .orElseThrow();
                var creative = (CreativeModeInventoryScreen) inv;
                var previous = creative.getCurrentPage();
                inv.mouseClicked(next.getX() + 10, next.getY() + 10, 0);
                require(creative.getCurrentPage() != previous, "Next page arrow failed");
            }
            capture(event.getGuiGraphics(), inv.width, inv.height, x, y, w, h);
            int mx = x + w / 2, my = y + h / 2;
            boolean intercepted =
                    MinecraftForge.EVENT_BUS.post(
                            new ScreenEvent.MouseButtonPressed.Pre(inv, mx, my, 0));
            if (!intercepted) inv.mouseClicked(mx, my, 0);
            clicked = true;
        } catch (Throwable t) {
            fail(t);
        }
    }

    static void capture(
            net.minecraft.client.gui.GuiGraphics g, int sw, int sh, int x, int y, int w, int h) {
        var mc = Minecraft.getInstance();
        g.flush();
        Screenshot.grab(
                mc.gameDirectory, current().id() + ".png", mc.getMainRenderTarget(), msg -> {});
        JournalScene.write(
                "rects.tsv",
                String.join(
                        "\t",
                        current().id(),
                        "" + sw,
                        "" + sh,
                        "" + x,
                        "" + y,
                        "" + w,
                        "" + h,
                        "" + mc.getWindow().getWidth(),
                        "" + mc.getWindow().getHeight()));
    }
}
