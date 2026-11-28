package com.ksorgh.yblknpc.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Dialog text in several languages: the base text (in the tree's default language) and translations by language
 * code such as {@code ru_ru}. A value starting with {@code #} is a translation key for resource packs instead.
 * Saved as the plain string under its key (so older files stay readable) plus {@code <key>Lang} for translations.
 */
public final class LocalizedText {
    private static final int MAX_LANGUAGES = 16;

    public String base = "";
    public final Map<String, String> translations = new TreeMap<>();

    public LocalizedText() {
    }

    public LocalizedText(String base) {
        this.base = base;
    }

    public static boolean isLanguageCode(String code) {
        return code.matches("[a-z]{2,3}_[a-z0-9]{2,4}");
    }

    /** {@code #some.key} names a translation key; {@code ##} escapes a text that really starts with '#'. */
    @Nullable
    public static String translationKey(String value) {
        return value.length() > 1 && value.charAt(0) == '#' && value.charAt(1) != '#' ? value.substring(1).trim() : null;
    }

    public static String unescape(String value) {
        return value.startsWith("##") ? value.substring(1) : value;
    }

    /** The text to show in a language: its translation, else the base text. */
    public String resolve(@Nullable String language, String defaultLanguage) {
        if (language == null || language.equals(defaultLanguage)) {
            return base;
        }
        String translated = translations.get(language.toLowerCase(Locale.ROOT));
        return translated != null && !translated.isEmpty() ? translated : base;
    }

    /** The text stored for a language as edited (empty when not translated); null means the base text. */
    public String get(@Nullable String language) {
        return language == null ? base : translations.getOrDefault(language, "");
    }

    public void set(@Nullable String language, String value) {
        if (language == null) {
            base = value;
        } else if (value.isEmpty()) {
            translations.remove(language);
        } else if (translations.size() < MAX_LANGUAGES || translations.containsKey(language)) {
            translations.put(language, value);
        }
    }

    public boolean isEmpty() {
        return base.isEmpty() && translations.isEmpty();
    }

    /** Used to guess the language of dialogs written before translations existed. */
    public boolean containsCyrillic() {
        return base.chars().anyMatch(c -> Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CYRILLIC);
    }

    public void save(CompoundTag tag, String key) {
        tag.putString(key, base);
        if (!translations.isEmpty()) {
            CompoundTag languages = new CompoundTag();
            translations.forEach(languages::putString);
            tag.put(key + "Lang", languages);
        }
    }

    public static LocalizedText load(CompoundTag tag, String key, int maxLength) {
        LocalizedText text = new LocalizedText(NbtUtil.getString(tag, key, "", maxLength));
        if (tag.contains(key + "Lang", Tag.TAG_COMPOUND)) {
            CompoundTag languages = tag.getCompound(key + "Lang");
            for (String language : languages.getAllKeys()) {
                if (isLanguageCode(language) && text.translations.size() < MAX_LANGUAGES) {
                    String value = NbtUtil.getString(languages, language, "", maxLength);
                    if (!value.isEmpty()) {
                        text.translations.put(language, value);
                    }
                }
            }
        }
        return text;
    }
}
