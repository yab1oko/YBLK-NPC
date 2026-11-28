package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import com.ksorgh.yblknpc.util.Lang;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Color swatch with its hex code; opens a saturation/value square, a hue bar, presets and a hex field. */
public class UiColorPicker extends UiElement {
    private static final int[] PRESETS = {
            0xFFFFFF, 0xAAAAAA, 0x555555, 0xE5534B, 0xF0883E, 0xD29922, 0x3FB950, 0x2EC4B6,
            0x4C8DFF, 0x6E56CF, 0xC961DE, 0xFF7EB6
    };

    private final IntSupplier getter;
    private final IntConsumer setter;

    public UiColorPicker(IntSupplier getter, IntConsumer setter) {
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float h = hoverAnim.get();
        int rgb = getter.getAsInt() & 0xFFFFFF;
        Theme.drawField(g, x, y, width, height, h, 0.0F, false);
        int swatch = height - 6;
        UiRender.roundedRect(g, x + 3, y + 3, swatch, swatch, 2, 0xFF000000 | rgb);
        UiRender.roundedBorder(g, x + 3, y + 3, swatch, swatch, 2, 1.0F, 0x40FFFFFF);
        UiRender.fieldText(g, font(), Component.literal(Theme.formatColor(rgb)), x + swatch + 8, y + (height - 8) / 2.0F + 0.5F,
                enabled ? Theme.FIELD_TEXT : Theme.FIELD_TEXT_MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        playClick();
        UiHost host = host();
        if (host != null) {
            Popup popup = new Popup();
            popup.placeNear(this, 132, 132, host.screenWidth(), host.screenHeight());
            host.openPopup(popup);
        }
        return true;
    }

    /** RGB (0xRRGGBB) to hue, saturation, value in 0..1. */
    static float[] toHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        float hue;
        if (delta == 0.0F) {
            hue = 0.0F;
        } else if (max == r) {
            hue = ((g - b) / delta) % 6.0F;
        } else if (max == g) {
            hue = (b - r) / delta + 2.0F;
        } else {
            hue = (r - g) / delta + 4.0F;
        }
        hue /= 6.0F;
        if (hue < 0.0F) {
            hue += 1.0F;
        }
        return new float[]{hue, max == 0.0F ? 0.0F : delta / max, max};
    }

    private final class Popup extends UiPopup {
        private float hue;
        private float saturation;
        private float value;
        private int dragging; // 0 none, 1 square, 2 hue bar
        private final UiTextField hex;

        Popup() {
            float[] hsv = toHsv(getter.getAsInt());
            hue = hsv[0];
            saturation = hsv[1];
            value = hsv[2];
            hex = add(new UiTextField(Lang.gui("common.color")));
            hex.maxLength(7);
            hex.validator(text -> text.matches("#?[0-9a-fA-F]{6}"));
            hex.onChange(text -> {
                if (text.matches("#?[0-9a-fA-F]{6}")) {
                    int rgb = Theme.parseColor(text.startsWith("#") ? text : "#" + text, 0xFFFFFFFF) & 0xFFFFFF;
                    float[] parsed = toHsv(rgb);
                    hue = parsed[0];
                    saturation = parsed[1];
                    value = parsed[2];
                    setter.accept(rgb);
                }
            });
            hex.setValue(Theme.formatColor(getter.getAsInt()));
        }

        private int squareX() {
            return x + 6;
        }

        private int squareY() {
            return y + 6;
        }

        private int squareSize() {
            return width - 12;
        }

        private int squareHeight() {
            return 72;
        }

        private int hueY() {
            return squareY() + squareHeight() + 5;
        }

        private int presetsY() {
            return hueY() + 13;
        }

        @Override
        protected void layout() {
            hex.setBounds(x + 6, y + height - Theme.CONTROL_HEIGHT - 6, width - 12, Theme.CONTROL_HEIGHT);
        }

        private void apply() {
            int rgb = Mth.hsvToRgb(Mth.clamp(hue, 0.0F, 0.9999F), saturation, value) & 0xFFFFFF;
            setter.accept(rgb);
            hex.setValue(Theme.formatColor(rgb));
        }

        @Override
        protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.drawBackground(g, mouseX, mouseY, partialTick);
            int sx = squareX(), sy = squareY(), sw = squareSize(), sh = squareHeight();
            int pure = 0xFF000000 | Mth.hsvToRgb(Mth.clamp(hue, 0.0F, 0.9999F), 1.0F, 1.0F);
            UiRender.gradientH(g, sx, sy, sw, sh, 0xFFFFFFFF, pure);
            UiRender.gradientV(g, sx, sy, sw, sh, 0x00000000, 0xFF000000);
            float px = sx + saturation * sw;
            float py = sy + (1.0F - value) * sh;
            UiRender.roundedBorder(g, px - 3, py - 3, 6, 6, 3, 1.0F, 0xFFFFFFFF);

            int hy = hueY();
            for (int i = 0; i < 6; i++) {
                int from = 0xFF000000 | Mth.hsvToRgb(i / 6.0F, 1.0F, 1.0F);
                int to = 0xFF000000 | Mth.hsvToRgb(Math.min(0.9999F, (i + 1) / 6.0F), 1.0F, 1.0F);
                UiRender.gradientH(g, sx + sw * i / 6.0F, hy, sw / 6.0F, 8, from, to);
            }
            float hx = sx + hue * sw;
            UiRender.roundedRect(g, hx - 1.5F, hy - 1, 3, 10, 1.5F, 0xFFFFFFFF);

            int py2 = presetsY();
            int cell = (sw - (PRESETS.length - 1) * 2) / PRESETS.length;
            for (int i = 0; i < PRESETS.length; i++) {
                float cx = sx + i * (cell + 2);
                UiRender.roundedRect(g, cx, py2, cell, cell, 2, 0xFF000000 | PRESETS[i]);
                if ((getter.getAsInt() & 0xFFFFFF) == PRESETS[i]) {
                    UiRender.roundedBorder(g, cx - 1, py2 - 1, cell + 2, cell + 2, 2, 1.0F, 0xFFFFFFFF);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (super.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            int sx = squareX(), sw = squareSize();
            if (mouseX >= sx && mouseX < sx + sw && mouseY >= squareY() && mouseY < squareY() + squareHeight()) {
                dragging = 1;
            } else if (mouseX >= sx && mouseX < sx + sw && mouseY >= hueY() - 1 && mouseY < hueY() + 9) {
                dragging = 2;
            } else {
                int cell = (sw - (PRESETS.length - 1) * 2) / PRESETS.length;
                int py = presetsY();
                if (mouseY >= py && mouseY < py + cell) {
                    int index = (int) ((mouseX - sx) / (cell + 2));
                    if (index >= 0 && index < PRESETS.length) {
                        float[] hsv = toHsv(PRESETS[index]);
                        hue = hsv[0];
                        saturation = hsv[1];
                        value = hsv[2];
                        setter.accept(PRESETS[index]);
                        hex.setValue(Theme.formatColor(PRESETS[index]));
                        playClick();
                    }
                }
                return true;
            }
            captureMouse();
            drag(mouseX, mouseY);
            return true;
        }

        private void drag(double mouseX, double mouseY) {
            int sx = squareX(), sw = squareSize();
            if (dragging == 1) {
                saturation = (float) Mth.clamp((mouseX - sx) / sw, 0.0, 1.0);
                value = 1.0F - (float) Mth.clamp((mouseY - squareY()) / squareHeight(), 0.0, 1.0);
                apply();
            } else if (dragging == 2) {
                hue = (float) Mth.clamp((mouseX - sx) / sw, 0.0, 1.0);
                apply();
            }
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (dragging != 0) {
                drag(mouseX, mouseY);
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            dragging = 0;
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }
}
