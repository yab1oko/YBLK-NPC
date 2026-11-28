package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Numeric text input clamped to a range; the mouse wheel steps the value while the field is focused. */
public class UiNumberField extends UiTextField {
    private static final DecimalFormat FORMAT = new DecimalFormat("0.###", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private final double min;
    private final double max;
    private final double step;
    private final boolean integer;
    private final DoubleSupplier getter;
    private final DoubleConsumer setter;

    public UiNumberField(Component narration, double min, double max, double step, boolean integer,
                         DoubleSupplier getter, DoubleConsumer setter) {
        super(narration);
        this.min = min;
        this.max = max;
        this.step = step;
        this.integer = integer;
        this.getter = getter;
        this.setter = setter;
        filter(text -> text.isEmpty() || text.matches(integer ? "-?\\d*" : "-?\\d*[.,]?\\d*"));
        validator(text -> parse(text) != null);
        onChange(text -> {
            Double value = parse(text);
            if (value != null && value >= min && value <= max) {
                setter.accept(value);
            }
        });
        onCommit(text -> refresh());
        refresh();
    }

    public static String format(double value) {
        return FORMAT.format(value);
    }

    private Double parse(String text) {
        try {
            double value = Double.parseDouble(text.replace(',', '.'));
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Clamps what was typed, stores it and shows the stored value. */
    public void refresh() {
        Double typed = parse(getValue());
        if (typed != null) {
            double clamped = Mth.clamp(integer ? Math.round(typed) : typed, min, max);
            if (clamped != getter.getAsDouble()) {
                setter.accept(clamped);
            }
        }
        setValue(format(getter.getAsDouble()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!isFocused() || !enabled) {
            return false;
        }
        double value = Mth.clamp(getter.getAsDouble() + Math.signum(delta) * step, min, max);
        setter.accept(integer ? Math.round(value) : value);
        setValue(format(getter.getAsDouble()));
        return true;
    }
}
