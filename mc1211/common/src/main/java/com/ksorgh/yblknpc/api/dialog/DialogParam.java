package com.ksorgh.yblknpc.api.dialog;

import com.ksorgh.yblknpc.action.Param;

/**
 * A setting of an addon's dialog action or condition, edited in the dialog editors. Its value is stored in the
 * action's compound under {@code key}; the editor labels it with the translation key {@code labelKey} and explains it
 * with {@code labelKey + ".tooltip"}.
 *
 * @param defaultValue a String, Boolean, Integer or Double matching the kind
 */
public record DialogParam(String key, Kind kind, Object defaultValue, String labelKey) {
    public enum Kind {
        TEXT(Param.Kind.TEXT), NUMBER(Param.Kind.NUMBER), INTEGER(Param.Kind.INTEGER), BOOLEAN(Param.Kind.BOOLEAN),
        /** An item stack, stored as SNBT text (read it with {@link com.ksorgh.yblknpc.data.NbtUtil#getItem}). */
        ITEM(Param.Kind.ITEM), FACTION(Param.Kind.FACTION), QUEST(Param.Kind.QUEST), DIALOG(Param.Kind.DIALOG),
        SOUND(Param.Kind.SOUND), DIMENSION(Param.Kind.DIMENSION), ENTITY_TYPE(Param.Kind.ENTITY_TYPE);

        private final Param.Kind internal;

        Kind(Param.Kind internal) {
            this.internal = internal;
        }
    }

    public static DialogParam text(String key, String value, String labelKey) {
        return new DialogParam(key, Kind.TEXT, value, labelKey);
    }

    public static DialogParam integer(String key, int value, String labelKey) {
        return new DialogParam(key, Kind.INTEGER, value, labelKey);
    }

    public static DialogParam number(String key, double value, String labelKey) {
        return new DialogParam(key, Kind.NUMBER, value, labelKey);
    }

    public static DialogParam bool(String key, boolean value, String labelKey) {
        return new DialogParam(key, Kind.BOOLEAN, value, labelKey);
    }

    Param toParam() {
        Object value = defaultValue;
        if (value == null) {
            value = Param.of(key, kind.internal).defaultValue();
        }
        return new Param(key, kind.internal, value, labelKey);
    }
}
