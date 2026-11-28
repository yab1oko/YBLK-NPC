package com.ksorgh.yblknpc.client.gui.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.locale.Language;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Drawing primitives of the interface: anti-jagged rounded shapes built from real-pixel geometry,
 * a global alpha multiplier for fade animations, and text helpers.
 */
public final class UiRender {
    private static final FloatArrayList ALPHA_STACK = new FloatArrayList();
    private static float alpha = 1.0F;

    private UiRender() {
    }

    // ---- alpha -----------------------------------------------------------------------------------------------

    public static void pushAlpha(float factor) {
        ALPHA_STACK.add(alpha);
        alpha *= Mth.clamp(factor, 0.0F, 1.0F);
    }

    public static void popAlpha() {
        alpha = ALPHA_STACK.isEmpty() ? 1.0F : ALPHA_STACK.removeFloat(ALPHA_STACK.size() - 1);
    }

    public static float alpha() {
        return alpha;
    }

    /** Applies the global alpha multiplier to a color. */
    public static int fade(int argb) {
        if (alpha >= 1.0F) {
            return argb;
        }
        int a = Math.round((argb >>> 24) * alpha);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int withAlpha(int argb, float factor) {
        int a = Math.round((argb >>> 24) * Mth.clamp(factor, 0.0F, 1.0F));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int lerpColor(int from, int to, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int a = (int) Mth.lerp(t, from >>> 24, to >>> 24);
        int r = (int) Mth.lerp(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, from & 0xFF, to & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    // ---- shapes ----------------------------------------------------------------------------------------------

    // ---- whole pixels ----------------------------------------------------------------------------------------

    /**
     * In pixel-perfect themes a coordinate moved onto the nearest whole GUI pixel, taking the current translation
     * into account; otherwise unchanged. Textures, text and edges then line up with the game's own pixels.
     */
    public static float snapX(GuiGraphics g, float x) {
        if (!Theme.pixelPerfect()) {
            return x;
        }
        Matrix4f m = g.pose().last().pose();
        float scale = m.m00() == 0.0F ? 1.0F : m.m00();
        return (Math.round(x * scale + m.m30()) - m.m30()) / scale;
    }

    public static float snapY(GuiGraphics g, float y) {
        if (!Theme.pixelPerfect()) {
            return y;
        }
        Matrix4f m = g.pose().last().pose();
        float scale = m.m11() == 0.0F ? 1.0F : m.m11();
        return (Math.round(y * scale + m.m31()) - m.m31()) / scale;
    }

    public static void rect(GuiGraphics g, float x, float y, float w, float h, int color) {
        rectFaded(g, x, y, w, h, fade(color));
    }

    /** {@link #rect} for a color the global alpha was already applied to. */
    private static void rectFaded(GuiGraphics g, float x, float y, float w, float h, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        if (Theme.pixelPerfect()) {
            float x2 = snapX(g, x + w), y2 = snapY(g, y + h);
            x = snapX(g, x);
            y = snapY(g, y);
            w = x2 - x;
            h = y2 - y;
            if (w <= 0 || h <= 0) {
                return;
            }
        }
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        quad(vc, m, x, y, x + w, y, x + w, y + h, x, y + h, color);
        g.flush();
    }

    /** Horizontal gradient from {@code left} to {@code right}. */
    public static void gradientH(GuiGraphics g, float x, float y, float w, float h, int left, int right) {
        left = fade(left);
        right = fade(right);
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        vertex(vc, m, x + w, y + h, right);
        vertex(vc, m, x + w, y, right);
        vertex(vc, m, x, y, left);
        vertex(vc, m, x, y + h, left);
        g.flush();
    }

    /** Vertical gradient from {@code top} to {@code bottom}. */
    public static void gradientV(GuiGraphics g, float x, float y, float w, float h, int top, int bottom) {
        top = fade(top);
        bottom = fade(bottom);
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        vertex(vc, m, x + w, y + h, bottom);
        vertex(vc, m, x + w, y, top);
        vertex(vc, m, x, y, top);
        vertex(vc, m, x, y + h, bottom);
        g.flush();
    }

    public static void roundedRect(GuiGraphics g, float x, float y, float w, float h, float radius, int color) {
        color = fade(color);
        radius *= Theme.cornerScale();
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float r = Math.max(0.0F, Math.min(radius, Math.min(w, h) / 2.0F));
        if (r <= 0.0F) {
            rectFaded(g, x, y, w, h, color);
            return;
        }
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        quad(vc, m, x + r, y, x + w - r, y, x + w - r, y + h, x + r, y + h, color);
        quad(vc, m, x, y + r, x + r, y + r, x + r, y + h - r, x, y + h - r, color);
        quad(vc, m, x + w - r, y + r, x + w, y + r, x + w, y + h - r, x + w - r, y + h - r, color);
        int segments = segments(r);
        corner(vc, m, x + r, y + r, r, 180.0F, segments, color);
        corner(vc, m, x + w - r, y + r, r, 270.0F, segments, color);
        corner(vc, m, x + w - r, y + h - r, r, 0.0F, segments, color);
        corner(vc, m, x + r, y + h - r, r, 90.0F, segments, color);
        g.flush();
    }

    /** A rounded outline of the given thickness drawn inside the bounds. */
    public static void roundedBorder(GuiGraphics g, float x, float y, float w, float h, float radius, float thickness, int color) {
        color = fade(color);
        radius *= Theme.cornerScale();
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        if (radius <= 0.0F) {
            // Square outline: four rectangles, which stay on whole pixels in pixel-perfect themes.
            float t = thickness;
            rectFaded(g, x, y, w, t, color);
            rectFaded(g, x, y + h - t, w, t, color);
            rectFaded(g, x, y + t, t, h - t * 2, color);
            rectFaded(g, x + w - t, y + t, t, h - t * 2, color);
            return;
        }
        float r = Math.max(thickness, Math.min(radius, Math.min(w, h) / 2.0F));
        float t = thickness;
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        quad(vc, m, x + r, y, x + w - r, y, x + w - r, y + t, x + r, y + t, color);
        quad(vc, m, x + r, y + h - t, x + w - r, y + h - t, x + w - r, y + h, x + r, y + h, color);
        quad(vc, m, x, y + r, x + t, y + r, x + t, y + h - r, x, y + h - r, color);
        quad(vc, m, x + w - t, y + r, x + w, y + r, x + w, y + h - r, x + w - t, y + h - r, color);
        int segments = segments(r);
        arc(vc, m, x + r, y + r, r, r - t, 180.0F, segments, color);
        arc(vc, m, x + w - r, y + r, r, r - t, 270.0F, segments, color);
        arc(vc, m, x + w - r, y + h - r, r, r - t, 0.0F, segments, color);
        arc(vc, m, x + r, y + h - r, r, r - t, 90.0F, segments, color);
        g.flush();
    }

    /** Rounded panel with a 1px border. */
    public static void panel(GuiGraphics g, float x, float y, float w, float h, float radius, int fill, int border) {
        roundedRect(g, x, y, w, h, radius, fill);
        if ((border >>> 24) != 0) {
            roundedBorder(g, x, y, w, h, radius, 1.0F, border);
        }
    }

    /** Soft shadow made of stacked translucent rings around the bounds. */
    public static void shadow(GuiGraphics g, float x, float y, float w, float h, float radius, int size, int color) {
        int steps = Math.max(1, size);
        for (int i = steps; i >= 1; i--) {
            float f = 1.0F - (i - 1) / (float) steps;
            int c = withAlpha(color, f * f / steps * 2.2F);
            roundedBorder(g, x - i, y - i + 1, w + i * 2, h + i * 2, radius + i, 1.0F, c);
        }
    }

    /** A straight line of the given thickness between two points. */
    public static void line(GuiGraphics g, float x1, float y1, float x2, float y2, float thickness, int color) {
        color = fade(color);
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if ((color >>> 24) == 0 || length < 0.01F) {
            return;
        }
        float nx = -dy / length * thickness / 2.0F;
        float ny = dx / length * thickness / 2.0F;
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        quad(vc, m, x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color);
        g.flush();
    }

    public static void circle(GuiGraphics g, float cx, float cy, float radius, int color) {
        roundedRect(g, cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, radius, color);
    }

    private static int segments(float radius) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        return Mth.clamp((int) Math.ceil(radius * scale / 1.5), 3, 24);
    }

    private static void corner(VertexConsumer vc, Matrix4f m, float cx, float cy, float r, float startDeg,
                               int segments, int color) {
        float step = 90.0F / segments;
        for (int i = 0; i < segments; i++) {
            float a0 = (startDeg + step * i) * Mth.DEG_TO_RAD;
            float a1 = (startDeg + step * (i + 1)) * Mth.DEG_TO_RAD;
            float x0 = cx + Mth.cos(a0) * r, y0 = cy + Mth.sin(a0) * r;
            float x1 = cx + Mth.cos(a1) * r, y1 = cy + Mth.sin(a1) * r;
            quad(vc, m, cx, cy, x0, y0, x1, y1, x1, y1, color);
        }
    }

    private static void arc(VertexConsumer vc, Matrix4f m, float cx, float cy, float outer, float inner, float startDeg,
                            int segments, int color) {
        float step = 90.0F / segments;
        inner = Math.max(0.0F, inner);
        for (int i = 0; i < segments; i++) {
            float a0 = (startDeg + step * i) * Mth.DEG_TO_RAD;
            float a1 = (startDeg + step * (i + 1)) * Mth.DEG_TO_RAD;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, m, cx + c0 * outer, cy + s0 * outer, cx + c1 * outer, cy + s1 * outer,
                    cx + c1 * inner, cy + s1 * inner, cx + c0 * inner, cy + s0 * inner, color);
        }
    }

    /** Emits a quad with the winding the GUI render type does not cull, whatever order the corners come in. */
    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1,
                             float x2, float y2, float x3, float y3, int color) {
        float area = (x0 * y1 - x1 * y0) + (x1 * y2 - x2 * y1) + (x2 * y3 - x3 * y2) + (x3 * y0 - x0 * y3);
        if (area > 0.0F) {
            vertex(vc, m, x0, y0, color);
            vertex(vc, m, x3, y3, color);
            vertex(vc, m, x2, y2, color);
            vertex(vc, m, x1, y1, color);
        } else {
            vertex(vc, m, x0, y0, color);
            vertex(vc, m, x1, y1, color);
            vertex(vc, m, x2, y2, color);
            vertex(vc, m, x3, y3, color);
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, int color) {
        vc.vertex(m, x, y, 0.0F)
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, color >>> 24)
                .endVertex();
    }

    // ---- text ------------------------------------------------------------------------------------------------

    public static void text(GuiGraphics g, Font font, Component text, float x, float y, int color) {
        text(g, font, text.getVisualOrderText(), x, y, color);
    }

    public static void text(GuiGraphics g, Font font, FormattedCharSequence text, float x, float y, int color) {
        color = fade(color);
        // Fonts treat alpha below 4 as opaque, so nearly invisible text is skipped instead.
        if ((color >>> 24) < 5) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(snapX(g, x), snapY(g, y), 0);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    public static void textShadowed(GuiGraphics g, Font font, FormattedCharSequence text, float x, float y, int color) {
        color = fade(color);
        if ((color >>> 24) < 5) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(snapX(g, x), snapY(g, y), 0);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    /** Text inside a field, dropdown or list: the theme's field color, with a shadow where the theme wants one. */
    public static void fieldText(GuiGraphics g, Font font, FormattedCharSequence text, float x, float y, int color) {
        if (Theme.fieldTextShadow()) {
            textShadowed(g, font, text, x, y, color);
        } else {
            text(g, font, text, x, y, color);
        }
    }

    public static void fieldText(GuiGraphics g, Font font, Component text, float x, float y, int color) {
        fieldText(g, font, text.getVisualOrderText(), x, y, color);
    }

    public static void textCentered(GuiGraphics g, Font font, Component text, float centerX, float y, int color) {
        FormattedCharSequence seq = text.getVisualOrderText();
        text(g, font, seq, centerX - font.width(seq) / 2.0F, y, color);
    }

    public static void textRight(GuiGraphics g, Font font, Component text, float right, float y, int color) {
        FormattedCharSequence seq = text.getVisualOrderText();
        text(g, font, seq, right - font.width(seq), y, color);
    }

    /** The text cut to the width with an ellipsis when it does not fit. */
    public static FormattedCharSequence ellipsize(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text.getVisualOrderText();
        }
        int ellipsis = font.width("…");
        FormattedText cut = font.substrByWidth(text, Math.max(0, maxWidth - ellipsis));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, FormattedText.of("…")));
    }

    // ---- clipping --------------------------------------------------------------------------------------------

    /** Scissor in GUI coordinates; follows the current pose translation and scale, unlike the raw scissor. */
    public static void pushScissor(GuiGraphics g, float x, float y, float w, float h) {
        Matrix4f m = g.pose().last().pose();
        Vector3f a = m.transformPosition(new Vector3f(x, y, 0.0F));
        Vector3f b = m.transformPosition(new Vector3f(x + w, y + h, 0.0F));
        g.enableScissor(Mth.floor(Math.min(a.x, b.x)), Mth.floor(Math.min(a.y, b.y)),
                Mth.ceil(Math.max(a.x, b.x)), Mth.ceil(Math.max(a.y, b.y)));
    }

    public static void popScissor(GuiGraphics g) {
        g.disableScissor();
    }
}
