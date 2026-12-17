package com.ksorgh.yblknpc.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client copies of the world's id lists (dialogs, quests, scripts) for editor dropdowns. */
public final class ClientIndex {
    private static final Map<String, String> DIALOGS = new LinkedHashMap<>();
    private static final Map<String, String> QUESTS = new LinkedHashMap<>();
    private static final Map<String, String> SCRIPTS = new LinkedHashMap<>();
    private static final Map<String, String> TEMPLATES = new LinkedHashMap<>();
    private static final Map<String, String> TEMPLATE_TABS = new LinkedHashMap<>();
    private static int version;

    private ClientIndex() {
    }

    public static void onDialogs(ListTag list) {
        fill(DIALOGS, list);
    }

    public static void onQuests(ListTag list) {
        fill(QUESTS, list);
    }

    public static void onScripts(ListTag list) {
        fill(SCRIPTS, list);
    }

    public static void onTemplates(ListTag list) {
        fill(TEMPLATES, list);
        TEMPLATE_TABS.clear();
        for (int i = 0; i < list.size(); i++) {
            TEMPLATE_TABS.put(list.getCompound(i).getString("Id"), list.getCompound(i).getString("Tab"));
        }
    }

    /** Reads the lists that come with the editor context. */
    public static void onContext(CompoundTag context) {
        if (context.contains("Dialogs", Tag.TAG_LIST)) {
            onDialogs(context.getList("Dialogs", Tag.TAG_COMPOUND));
        }
        if (context.contains("Quests", Tag.TAG_LIST)) {
            onQuests(context.getList("Quests", Tag.TAG_COMPOUND));
        }
        if (context.contains("Scripts", Tag.TAG_LIST)) {
            onScripts(context.getList("Scripts", Tag.TAG_COMPOUND));
        }
        if (context.contains("Templates", Tag.TAG_LIST)) {
            onTemplates(context.getList("Templates", Tag.TAG_COMPOUND));
        }
    }

    private static void fill(Map<String, String> target, ListTag list) {
        target.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            target.put(entry.getString("Id"), entry.getString("Title"));
        }
        version++;
    }

    public static int version() {
        return version;
    }

    public static List<String> dialogIds() {
        return new ArrayList<>(DIALOGS.keySet());
    }

    public static List<String> questIds() {
        return new ArrayList<>(QUESTS.keySet());
    }

    public static List<String> scriptIds() {
        return new ArrayList<>(SCRIPTS.keySet());
    }

    public static List<String> templateIds() {
        return new ArrayList<>(TEMPLATES.keySet());
    }

    /** The template's display name (without its id). */
    public static String templateName(String id) {
        String name = TEMPLATES.get(id);
        return name == null || name.isBlank() ? id : name;
    }

    public static String templateTab(String id) {
        return TEMPLATE_TABS.getOrDefault(id, "");
    }

    /** Tab names in use, sorted. */
    public static List<String> templateTabs() {
        return TEMPLATE_TABS.values().stream().filter(tab -> !tab.isBlank()).distinct().sorted().toList();
    }

    public static String dialogTitle(String id) {
        return title(DIALOGS, id);
    }

    public static String questTitle(String id) {
        return title(QUESTS, id);
    }

    public static String scriptTitle(String id) {
        return title(SCRIPTS, id);
    }

    private static String title(Map<String, String> map, String id) {
        String title = map.get(id);
        return title == null || title.isBlank() ? id : title + "  [" + id + "]";
    }
}
