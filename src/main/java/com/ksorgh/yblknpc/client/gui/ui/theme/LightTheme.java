package com.ksorgh.yblknpc.client.gui.ui.theme;

import com.ksorgh.yblknpc.client.gui.ui.Theme;

/** Light panels with dark text, otherwise drawn like the dark theme. */
public class LightTheme implements UiTheme {
    @Override
    public String id() {
        return "light";
    }

    @Override
    public void applyPalette(Theme.Palette p) {
        p.screenDim = 0x55000000;
        p.panelRgb = 0xF3F4F6;
        p.panelRaisedRgb = 0xFFFFFF;
        p.panelBorder = 0x26000000;
        p.header = 0x0C000000;
        p.surface = 0x12000000;
        p.surfaceHover = 0x22000000;
        p.surfaceActive = 0x30000000;
        p.surfaceBorder = 0x22000000;
        p.field = 0x10000000;
        p.fieldHover = 0x1C000000;
        p.separator = 0x1A000000;
        p.shadow = 0x30000000;
        p.scrollbar = 0x40000000;
        p.text = 0xFF1F2328;
        p.textDim = 0xFF57606A;
        p.textMuted = 0xFF8C959F;
        p.textOnAccent = 0xFFFFFFFF;
        p.danger = 0xFFCF222E;
        p.success = 0xFF1A7F37;
        p.warning = 0xFF9A6700;
        p.tooltip = 0xF8FFFFFF;
        p.tooltipText = 0xFF1F2328;
        p.tooltipDim = 0xFF57606A;
        p.knob = 0xFFFFFFFF;
        p.textSelected = 0xFF0B1F44;
    }
}
