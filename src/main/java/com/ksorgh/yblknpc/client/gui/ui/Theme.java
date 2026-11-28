package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.common.ForgeConfigSpec;
import com.ksorgh.yblknpc.client.gui.ui.theme.DarkTheme;
import com.ksorgh.yblknpc.client.gui.ui.theme.LightTheme;
import com.ksorgh.yblknpc.client.gui.ui.theme.UiTheme;
import com.ksorgh.yblknpc.client.gui.ui.theme.VanillaTheme;
import com.ksorgh.yblknpc.config.ClientConfig;

import java.util.List;

/**
 * Shared colors and metrics of the YBLK NPC interface. Colors are ARGB and come from the selected {@link UiTheme};
 * they change when the theme is switched (screens rebuild themselves then, see {@link #version()}).
 */
public final class Theme {
    public static final int RADIUS = 4;
    public static final int RADIUS_SMALL = 3;
    public static final int PADDING = 8;
    public static final int GAP = 4;
    public static final int ROW_HEIGHT = 20;
    public static final int CONTROL_HEIGHT = 16;

    public static final List<UiTheme> THEMES = List.of(new DarkTheme(), new VanillaTheme(), new LightTheme());

    public static int SCREEN_DIM;
    public static int PANEL_BORDER;
    public static int HEADER;
    public static int SURFACE;
    public static int SURFACE_HOVER;
    public static int SURFACE_ACTIVE;
    public static int SURFACE_BORDER;
    public static int FIELD;
    public static int FIELD_HOVER;
    public static int SEPARATOR;
    public static int SHADOW;
    public static int SCROLLBAR;
    public static int TEXT;
    public static int TEXT_DIM;
    public static int TEXT_MUTED;
    /** Text on accent-colored fills (primary buttons, selections). */
    public static int TEXT_ON_ACCENT;
    public static int DANGER;
    public static int SUCCESS;
    public static int WARNING;
    public static int TOOLTIP;
    public static int TOOLTIP_TEXT;
    public static int TOOLTIP_DIM;
    /** Knobs of toggles and sliders. */
    public static int KNOB;
    /** Text on selected tabs and selected buttons. */
    public static int TEXT_SELECTED;
    /** Text inside fields, dropdowns and lists, and their placeholders. */
    public static int FIELD_TEXT;
    public static int FIELD_TEXT_MUTED;
    public static int FIELD_TEXT_DIM;

    /** The values a theme fills in. */
    public static final class Palette {
        public int screenDim, panelRgb, panelRaisedRgb, panelBorder, header, surface, surfaceHover, surfaceActive,
                surfaceBorder, field, fieldHover, separator, shadow, scrollbar, text, textDim, textMuted, textOnAccent,
                danger, success, warning, tooltip, tooltipText, tooltipDim, knob, textSelected = 0xFFFFFFFF;
        /** 0 uses {@link #text} / {@link #textMuted}. */
        public int fieldText, fieldTextMuted, fieldTextDim;
    }

    private static final int DEFAULT_ACCENT = 0xFF4C8DFF;
    private static String cachedAccentSource;
    private static int cachedAccent = DEFAULT_ACCENT;
    private static UiTheme current;
    private static int panelRgb;
    private static int panelRaisedRgb;
    private static int fieldRgb;
    private static int version;

    static {
        apply(THEMES.get(0));
    }

    private Theme() {
    }

    /** The selected theme, switching the palette when the config changed. */
    public static UiTheme current() {
        String id = config(ClientConfig.THEME, "dark");
        if (!current.id().equals(id)) {
            apply(byId(id));
        }
        return current;
    }

    public static UiTheme byId(String id) {
        for (UiTheme theme : THEMES) {
            if (theme.id().equals(id)) {
                return theme;
            }
        }
        return THEMES.get(0);
    }

    /** Selects a theme now and remembers it in the client config. */
    public static void select(UiTheme theme) {
        try {
            ClientConfig.THEME.set(theme.id());
            ClientConfig.THEME.save();
        } catch (IllegalStateException ignored) {
            // The config is not loaded yet; the theme still changes for this session.
        }
        apply(theme);
    }

    private static void apply(UiTheme theme) {
        Palette p = new Palette();
        theme.applyPalette(p);
        current = theme;
        SCREEN_DIM = p.screenDim;
        panelRgb = p.panelRgb;
        panelRaisedRgb = p.panelRaisedRgb;
        PANEL_BORDER = p.panelBorder;
        HEADER = p.header;
        SURFACE = p.surface;
        SURFACE_HOVER = p.surfaceHover;
        SURFACE_ACTIVE = p.surfaceActive;
        SURFACE_BORDER = p.surfaceBorder;
        FIELD = p.field;
        FIELD_HOVER = p.fieldHover;
        SEPARATOR = p.separator;
        SHADOW = p.shadow;
        SCROLLBAR = p.scrollbar;
        TEXT = p.text;
        TEXT_DIM = p.textDim;
        TEXT_MUTED = p.textMuted;
        TEXT_ON_ACCENT = p.textOnAccent;
        DANGER = p.danger;
        SUCCESS = p.success;
        WARNING = p.warning;
        TOOLTIP = p.tooltip;
        TOOLTIP_TEXT = p.tooltipText;
        TOOLTIP_DIM = p.tooltipDim;
        KNOB = p.knob;
        TEXT_SELECTED = p.textSelected;
        FIELD_TEXT = p.fieldText != 0 ? p.fieldText : p.text;
        FIELD_TEXT_MUTED = p.fieldTextMuted != 0 ? p.fieldTextMuted : p.textMuted;
        FIELD_TEXT_DIM = p.fieldTextDim != 0 ? p.fieldTextDim : p.textDim;
        fieldRgb = p.field & 0xFFFFFF;
        version++;
    }

    /** Changes whenever the palette changed, so screens holding built colors can rebuild. */
    public static int version() {
        current();
        return version;
    }

    public static float cornerScale() {
        return current.cornerScale();
    }

    /** A color picked by the user (faction colors and the like) made readable on the current panels. */
    public static int readable(int color) {
        current();
        return readableOn(fieldRgb, color);
    }

    /** The same for text right on a panel (labels outside fields and lists). */
    public static int readableOnPanel(int color) {
        current();
        return readableOn(panelRgb, color);
    }

    private static int readableOn(int background, int color) {
        if (luminance(background) > 0.45F && luminance(color) > 0.6F) {
            return UiRender.lerpColor(color, 0xFF000000, 0.45F);
        }
        return color;
    }

    /** Whether text in fields gets a shadow (vanilla text fields have one). */
    public static boolean fieldTextShadow() {
        return current().fieldTextShadow();
    }

    /** Whether everything is drawn on whole pixels, without sliding or scaling animations. */
    public static boolean pixelPerfect() {
        return current().pixelPerfect();
    }

    private static float luminance(int rgb) {
        return (0.299F * ((rgb >> 16) & 0xFF) + 0.587F * ((rgb >> 8) & 0xFF) + 0.114F * (rgb & 0xFF)) / 255.0F;
    }

    /** The accent color as the current theme uses it. */
    public static int accent() {
        return current().accent(configuredAccent());
    }

    /** The accent color chosen in the settings (themes without accents ignore it). */
    public static int configuredAccent() {
        String source = config(ClientConfig.ACCENT_COLOR, "#4C8DFF");
        if (!source.equals(cachedAccentSource)) {
            cachedAccentSource = source;
            cachedAccent = parseColor(source, DEFAULT_ACCENT);
        }
        return cachedAccent;
    }

    /** The accent color with the given alpha (0-255). */
    public static int accent(int alpha) {
        return (alpha << 24) | (accent() & 0xFFFFFF);
    }

    private static int opacity(float extra) {
        if (!current.translucentPanels()) {
            return 0xFF;
        }
        float opacity = (float) (double) config(ClientConfig.PANEL_OPACITY, 0.9);
        return (int) (Math.min(1.0F, opacity + extra) * 255.0F);
    }

    public static int panel() {
        return (opacity(0.0F) << 24) | panelRgb;
    }

    /** Slightly lighter panel used for nested surfaces such as popups and cards. */
    public static int panelRaised() {
        return (opacity(0.05F) << 24) | panelRaisedRgb;
    }

    // ---- drawing through the theme -----------------------------------------------------------------------------

    public static void drawPanel(GuiGraphics g, float x, float y, float w, float h, float radius, int fill, boolean raised) {
        if (!current().drawPanel(g, x, y, w, h, raised)) {
            UiRender.panel(g, x, y, w, h, radius, fill, PANEL_BORDER);
        }
    }

    public static void drawField(GuiGraphics g, float x, float y, float w, float h, float hover, float focus, boolean invalid) {
        if (current().drawField(g, x, y, w, h, hover, focus, invalid)) {
            return;
        }
        UiRender.roundedRect(g, x, y, w, h, RADIUS_SMALL, UiRender.lerpColor(FIELD, FIELD_HOVER, hover));
        int border = invalid ? DANGER : UiRender.lerpColor(SURFACE_BORDER, accent(0xC0), focus);
        UiRender.roundedBorder(g, x, y, w, h, RADIUS_SMALL, 1.0F, border);
    }

    public static void drawTooltip(GuiGraphics g, float x, float y, float w, float h, int border) {
        if (!current().drawTooltip(g, x, y, w, h)) {
            UiRender.shadow(g, x, y, w, h, RADIUS, 5, SHADOW);
            UiRender.panel(g, x, y, w, h, RADIUS, TOOLTIP, border);
        }
    }

    public static boolean animations() {
        return config(ClientConfig.ANIMATIONS, true);
    }

    public static float animationSpeed() {
        return (float) (double) config(ClientConfig.ANIMATION_SPEED, 1.0);
    }

    public static int parseColor(String text, int fallback) {
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (hex.length() != 6) {
            return fallback;
        }
        try {
            return 0xFF000000 | Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String formatColor(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    /** Config values throw before the config file is loaded; the interface must keep working regardless. */
    public static <T> T config(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }
}
