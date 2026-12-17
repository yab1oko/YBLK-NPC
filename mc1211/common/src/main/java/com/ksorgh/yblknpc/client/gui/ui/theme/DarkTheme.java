package com.ksorgh.yblknpc.client.gui.ui.theme;

import com.ksorgh.yblknpc.client.gui.ui.Theme;

/** The default look: translucent dark panels with rounded corners. */
public class DarkTheme implements UiTheme {
    @Override
    public String id() {
        return "dark";
    }

    @Override
    public void applyPalette(Theme.Palette p) {
        p.screenDim = 0x88000000;
        p.panelRgb = 0x121419;
        p.panelRaisedRgb = 0x1A1D24;
        p.panelBorder = 0x22FFFFFF;
        p.header = 0x10FFFFFF;
        p.surface = 0x1CFFFFFF;
        p.surfaceHover = 0x30FFFFFF;
        p.surfaceActive = 0x44FFFFFF;
        p.surfaceBorder = 0x18FFFFFF;
        p.field = 0x55000000;
        p.fieldHover = 0x70000000;
        p.separator = 0x18FFFFFF;
        p.shadow = 0x60000000;
        p.scrollbar = 0x50FFFFFF;
        p.text = 0xFFE9ECF1;
        p.textDim = 0xFF9BA3AF;
        p.textMuted = 0xFF5E6672;
        p.textOnAccent = 0xFFFFFFFF;
        p.danger = 0xFFE5534B;
        p.success = 0xFF3FB950;
        p.warning = 0xFFD29922;
        p.tooltip = 0xF2181B21;
        p.tooltipText = 0xFFE9ECF1;
        p.tooltipDim = 0xFF9BA3AF;
        p.knob = 0xFFFFFFFF;
    }
}
