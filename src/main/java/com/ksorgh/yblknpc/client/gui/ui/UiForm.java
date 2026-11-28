package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import com.ksorgh.yblknpc.util.Lang;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Lays out settings as rows of "label | control" from top to bottom. Every row takes its label from
 * {@code gui.yblk_npc.<base>.<key>} and its tooltip from the same key plus {@code .tooltip}, so each setting is
 * translated and explained in one place. Forms of addons use their own keys instead ({@link #keys}).
 */
public final class UiForm {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> REPORTED = new HashSet<>();

    /** A setting row as seen by the settings search. */
    public record Entry(Component label, @Nullable Component tooltip, int y, int height,@Nullable UiContainer target) {
        public Entry(Component label,@Nullable Component tooltip,int y,int height){this(label,tooltip,y,height,null);}
    }

    /** When set, every labelled row and section a form creates is reported here (used to index settings). */
    @Nullable
    public static Consumer<Entry> recorder;

    private final UiContainer target;
    private final String base;
    private final int x;
    private final int width;
    private int cursorY;
    private float labelRatio = 0.45F;
    /** Full translation key prefix used instead of {@code gui.yblk_npc.<base>.} when set. */
    @Nullable
    private String keyPrefix;
    private Runnable changed = () -> {
    };

    public UiForm(UiContainer target, String base, int x, int y, int width) {
        this.target = target;
        this.base = base;
        this.x = x;
        this.width = width;
        this.cursorY = y;
    }

    public UiForm labelRatio(float ratio) {
        this.labelRatio = ratio;
        return this;
    }

    /** Takes labels from {@code <prefix><key>} (and tooltips from {@code <prefix><key>.tooltip}), e.g. an addon's keys. */
    public UiForm keys(String prefix) {
        this.keyPrefix = prefix;
        return this;
    }

    /** Runs after any value set through this form's helpers, e.g. to mark the edited data dirty. */
    public UiForm onChange(Runnable changed) {
        this.changed = changed;
        return this;
    }

    public Runnable changed() {
        return changed;
    }

    private <T> Consumer<T> notify(Consumer<T> setter) {
        return value -> {
            setter.accept(value);
            changed.run();
        };
    }

    public int y() {
        return cursorY;
    }

    public int x() {
        return x;
    }

    public int width() {
        return width;
    }

    public void gap(int pixels) {
        cursorY += pixels;
    }

    public Component label(String key) {
        return keyPrefix != null ? checkedKey(keyPrefix + key) : checked(base + "." + key);
    }

    public Component tooltip(String key) {
        return keyPrefix != null ? checkedKey(keyPrefix + key + ".tooltip") : checked(base + "." + key + ".tooltip");
    }

    /** In development, reports keys missing from the language file once, so gaps are noticed while testing. */
    public static Component checked(String path) {
        String full = Lang.key("gui", path);
        if (!FMLEnvironment.production && !I18n.exists(full) && REPORTED.add(full)) {
            LOGGER.warn("Missing translation: {}", full);
        }
        return Lang.gui(path);
    }

    /** The same check for a full translation key. */
    public static Component checkedKey(String key) {
        if (!FMLEnvironment.production && !I18n.exists(key) && REPORTED.add(key)) {
            LOGGER.warn("Missing translation: {}", key);
        }
        return Component.translatable(key);
    }

    /** Section header with an accent line. */
    public void section(String key) {
        section(label(key));
    }

    public void section(Component text) {
        if (cursorY > 0) {
            cursorY += 4;
        }
        if (recorder != null) {
            recorder.accept(new Entry(text, null, cursorY, 14,target));
        }
        target.add(new SectionHeader(text)).setBounds(x, cursorY, width, 14);
        cursorY += 18;
    }

    /** Free-standing wrapped hint text. */
    public UiLabel hint(Component text) {
        UiLabel label = new UiLabel(text).color(Theme.TEXT_DIM).wrap();
        label.setBounds(x, cursorY, width, 10);
        label.setBounds(x, cursorY, width, label.wrappedHeight());
        target.add(label);
        cursorY += label.getHeight() + 4;
        return label;
    }

    /** Adds a labelled row with the given control. */
    public <E extends UiElement> E row(String key, E control) {
        return row(key, control, Theme.ROW_HEIGHT);
    }

    public <E extends UiElement> E row(String key, E control, int rowHeight) {
        return row(label(key), tooltip(key), control, rowHeight);
    }

    /** A labelled row with a label that does not come from a key of this form. */
    public <E extends UiElement> E row(Component text, Component tip, E control, int rowHeight) {
        if (recorder != null) {
            recorder.accept(new Entry(text, tip, cursorY, rowHeight,target));
        }
        int labelWidth = Math.round(width * labelRatio);
        UiLabel label = new UiLabel(text).color(Theme.TEXT_DIM);
        label.tooltip(text, tip);
        label.setBounds(x, cursorY, labelWidth - 4, rowHeight);
        target.add(label);
        int controlHeight = Math.min(Theme.CONTROL_HEIGHT, rowHeight);
        control.setBounds(x + labelWidth, cursorY + (rowHeight - controlHeight) / 2, width - labelWidth, controlHeight);
        if (control.getTooltip() == null) {
            control.tooltip(text, tip);
        }
        target.add(control);
        cursorY += rowHeight;
        return control;
    }

    /** A control spanning the full width, without a label. */
    public <E extends UiElement> E full(E control, int height) {
        recordControl(control, cursorY, height);
        control.setBounds(x, cursorY, width, height);
        target.add(control);
        cursorY += height + 4;
        return control;
    }

    private void recordControl(UiElement control, int y, int height) {
        if (recorder == null) return;
        if (control instanceof UiButton button) recorder.accept(new Entry(button.label(), null, y, height,target));
        if (control instanceof UiContainer container) {
            for (UiElement child : container.children()) recordControl(child, y, height);
        }
    }

    public UiToggle toggle(String key, BooleanSupplier getter, Consumer<Boolean> setter) {
        return row(key, new UiToggle(getter, notify(setter)));
    }

    public UiSlider slider(String key, double min, double max, double step, DoubleSupplier getter, DoubleConsumer setter,
                           DoubleFunction<Component> formatter) {
        return row(key, new UiSlider(min, max, step, getter, value -> {
            setter.accept(value);
            changed.run();
        }, formatter));
    }

    public UiNumberField number(String key, double min, double max, double step, DoubleSupplier getter, DoubleConsumer setter) {
        return row(key, new UiNumberField(label(key), min, max, step, false, getter, value -> {
            setter.accept(value);
            changed.run();
        }));
    }

    public UiNumberField integer(String key, int min, int max, IntSupplier getter, IntConsumer setter) {
        return row(key, new UiNumberField(label(key), min, max, 1, true, getter::getAsInt, value -> {
            setter.accept((int) value);
            changed.run();
        }));
    }

    public UiTextField text(String key, Supplier<String> getter, Consumer<String> setter) {
        UiTextField field = new UiTextField(label(key));
        field.setValue(getter.get());
        field.onChange(notify(setter));
        return row(key, field);
    }

    public <T> UiDropdown<T> dropdown(String key, Supplier<List<T>> options, Function<T, Component> label,
                                      Supplier<T> getter, Consumer<T> setter) {
        return row(key, new UiDropdown<>(options, label, getter, notify(setter)));
    }

    /** Dropdown over enum constants, labelled by {@code gui.yblk_npc.<base>.<key>.<constant>}. */
    public <T extends Enum<T>> UiDropdown<T> choice(String key, Class<T> type, Supplier<T> getter, Consumer<T> setter) {
        List<T> values = List.of(type.getEnumConstants());
        return dropdown(key, () -> values, value -> keyPrefix != null
                        ? Component.translatable(keyPrefix + key + "." + value.name().toLowerCase(java.util.Locale.ROOT))
                        : Lang.gui(base + "." + key + "." + value.name().toLowerCase(java.util.Locale.ROOT)),
                getter, setter);
    }

    public UiColorPicker color(String key, IntSupplier getter, IntConsumer setter) {
        return row(key, new UiColorPicker(getter, value -> {
            setter.accept(value);
            changed.run();
        }));
    }

    public UiButton button(String key, Runnable action) {
        return row(key, new UiButton(label(key + ".button"), action));
    }

    public UiItemSlot item(String key, Supplier<ItemStack> getter, Consumer<ItemStack> setter) {
        UiItemSlot slot = new UiItemSlot(getter, notify(setter));
        int labelWidth = Math.round(width * labelRatio);
        Component tip = tooltip(key);
        if (recorder != null) {
            recorder.accept(new Entry(label(key), tip, cursorY, UiItemSlot.SIZE + 2,target));
        }
        UiLabel label = new UiLabel(label(key)).color(Theme.TEXT_DIM);
        label.tooltip(label(key), tip);
        label.setBounds(x, cursorY, labelWidth - 4, UiItemSlot.SIZE + 2);
        target.add(label);
        slot.setBounds(x + labelWidth, cursorY + 1, UiItemSlot.SIZE, UiItemSlot.SIZE);
        slot.tooltip(() -> List.of(tip));
        target.add(slot);
        cursorY += UiItemSlot.SIZE + 4;
        return slot;
    }

    private static final class SectionHeader extends UiElement {
        private final Component text;

        SectionHeader(Component text) {
            this.text = text;
        }

        @Override
        protected void draw(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.text(g, font(), text, x, y + 3, Theme.accent());
            int textEnd = x + font().width(text) + 6;
            UiRender.rect(g, textEnd, y + 7, right() - textEnd, 1, Theme.SEPARATOR);
        }
    }
}
