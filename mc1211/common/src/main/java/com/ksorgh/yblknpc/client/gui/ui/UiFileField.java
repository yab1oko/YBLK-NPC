package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A field showing a chosen texture, image or sound; clicking opens the {@link FilePicker}, right-clicking clears
 * the choice. Values are {@link FilePicker.Pick#id()} strings ({@code file:<name>} or a resource id).
 */
public class UiFileField extends UiElement {
    private final FileKind kind;
    private final String subfolder;
    private final Supplier<String> getter;
    private final Consumer<String> setter;
    private final AnimatedFloat hoverAnim = new AnimatedFloat(0.0F, 18.0F);
    private BooleanSupplier builtInFirst = () -> false;
    private Component emptyLabel = Lang.gui("files.default");

    public UiFileField(FileKind kind, String subfolder, Supplier<String> getter, Consumer<String> setter) {
        this.kind = kind;
        this.subfolder = subfolder;
        this.getter = getter;
        this.setter = setter;
    }

    /** Shown while nothing is chosen ("Default" unless set). */
    public UiFileField emptyLabel(Component emptyLabel) {
        this.emptyLabel = emptyLabel;
        return this;
    }

    /** Opens the picker on the built-in tab while nothing is chosen, e.g. when "built-in" was selected as the source. */
    public UiFileField builtInFirst(BooleanSupplier builtInFirst) {
        this.builtInFirst = builtInFirst;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hoverAnim.setTarget(isMouseOver(mouseX, mouseY) ? 1.0F : 0.0F);
        Theme.drawField(g, x, y, width, height, hoverAnim.get(), 0.0F, false);
        Font font = font();
        String value = getter.get();
        Component text;
        if (value == null || value.isEmpty()) {
            text = emptyLabel;
        } else if (FileKind.isFileId(value)) {
            text = Component.literal(FileKind.fileName(value));
        } else {
            // Built-in textures share long folder paths; the file name is what tells them apart.
            text = Component.literal(value.endsWith(".png") ? value.substring(value.lastIndexOf('/') + 1) : value);
        }
        int color = value == null || value.isEmpty() ? Theme.FIELD_TEXT_MUTED : enabled ? Theme.FIELD_TEXT : Theme.FIELD_TEXT_MUTED;
        UiRender.fieldText(g, font, UiRender.ellipsize(font, text, width - 20), x + 5, y + (height - 8) / 2.0F + 0.5F, color);
        UiRender.fieldText(g, font, Component.literal("…"), right() - 10, y + (height - 8) / 2.0F, Theme.FIELD_TEXT_DIM);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 1) {
            setter.accept("");
            return true;
        }
        UiHost host = host();
        if (host != null && button == 0) {
            FilePicker.open(host, kind, subfolder, getter.get(), builtInFirst.getAsBoolean(), pick -> setter.accept(pick.id()));
        }
        return true;
    }

    @Override
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) ? this : null;
    }

    @Override
    public List<Component> getTooltip() {
        List<Component> lines = super.getTooltip();
        List<Component> result = lines != null ? new ArrayList<>(lines) : new ArrayList<>();
        String value = getter.get();
        if (value != null && !value.isEmpty()) {
            result.add(Component.literal(value));
        }
        result.add(Lang.gui("files.field.hint"));
        return result;
    }
}
