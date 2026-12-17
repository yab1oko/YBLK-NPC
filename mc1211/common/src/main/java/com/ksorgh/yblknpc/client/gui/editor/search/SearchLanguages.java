package com.ksorgh.yblknpc.client.gui.editor.search;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads both languages from the active resource packs, including addon translations. */
public final class SearchLanguages {
    private final List<Map<String, String>> languages = new ArrayList<>();
    private final List<List<String>> synonyms = new ArrayList<>();

    public SearchLanguages() {
        var resources = Minecraft.getInstance().getResourceManager();
        for (String language : List.of("en_us", "ru_ru")) {
            Map<String, String> values = new LinkedHashMap<>();
            for (String namespace : resources.getNamespaces()) {
                for (var resource : resources.getResourceStack(ResourceLocation.fromNamespaceAndPath(namespace, "lang/" + language + ".json"))) {
                    try (Reader reader = resource.openAsReader()) {
                        JsonObject object = new Gson().fromJson(reader, JsonObject.class);
                        if (object != null) object.entrySet().forEach(entry -> {
                            if (entry.getValue().isJsonPrimitive()) values.put(entry.getKey(), entry.getValue().getAsString());
                        });
                    } catch (Exception exception) {
                        LogUtils.getLogger().debug("Cannot index {} translations from {}", language, namespace, exception);
                    }
                }
            }
            languages.add(values);
        }
        resources.getResource(ResourceLocation.fromNamespaceAndPath("yblk_npc", "search_synonyms.json")).ifPresent(resource -> {
            try (Reader reader = resource.openAsReader()) {
                JsonObject object = new Gson().fromJson(reader, JsonObject.class);
                for (JsonElement group : object.getAsJsonArray("groups")) {
                    List<String> words = new ArrayList<>();
                    group.getAsJsonArray().forEach(word -> words.add(word.getAsString()));
                    synonyms.add(words);
                }
            } catch (Exception exception) {
                LogUtils.getLogger().warn("Cannot read settings search synonyms", exception);
            }
        });
    }

    public List<List<String>> synonyms() { return List.copyOf(synonyms); }

    public Map<String, String> english() { return languages.get(0); }

    public List<String> texts(Component component) {
        List<String> result = new ArrayList<>();
        result.add(component.getString());
        collect(component, result);
        return result;
    }

    private void collect(Component component, List<String> result) {
        if (component.getContents() instanceof TranslatableContents translation) {
            result.add(translation.getKey());
            for (Map<String, String> language : languages) {
                String value = language.get(translation.getKey());
                if (value != null) result.add(value);
            }
            for (Object arg : translation.getArgs()) {
                if (arg instanceof Component child) collect(child, result);
            }
        }
        component.getSiblings().forEach(child -> collect(child, result));
    }

    public static String key(Component component) {
        return component.getContents() instanceof TranslatableContents translation ? translation.getKey() : component.getString();
    }
}
