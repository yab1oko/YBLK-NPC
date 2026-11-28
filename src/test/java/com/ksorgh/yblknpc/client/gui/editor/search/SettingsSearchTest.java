package com.ksorgh.yblknpc.client.gui.editor.search;

import java.util.List;

/** Small regression suite executable without launching Minecraft or initializing any client classes. */
public final class SettingsSearchTest {
    public static void main(String[] args) {
        var search = new SettingsSearch(List.of(
                new SettingsSearch.Document(0, List.of("Скорость передвижения", "Movement speed"), "editor.stats.movement_speed Характеристики Stats"),
                new SettingsSearch.Document(1, List.of("Здоровье", "Max health"), "editor.stats.max_health Характеристики Stats"),
                new SettingsSearch.Document(2, List.of("Размер", "Scale"), "editor.appearance.scale Внешность Appearance"),
                new SettingsSearch.Document(3, List.of("Меткость", "Accuracy"), "editor.combat.accuracy Бой Combat"),
                new SettingsSearch.Document(4, List.of("Скорость атаки", "Attack speed"), "editor.combat.attack_speed Бой Combat")),
                List.of(List.of("hp", "хп", "здоровье", "health"), List.of("размер", "scale", "size"),
                        List.of("меткость", "точность", "accuracy")));
        first(search, "Скорость передвижения", 0);
        first(search, "Movement speed", 0);
        first(search, "передвижения скорость", 0);
        first(search, "скорости передвижения", 0);
        first(search, "movemnet speed", 0);
        first(search, "скроость передвижения", 0);
        first(search, "crjhjcnm", 0);
        first(search, "рудфер", 1);
        first(search, "HP", 1);
        first(search, "size", 2);
        first(search, "точность", 3);
        first(search, "ATTACK---SPEED", 4);
        first(search, "editor.stats.max_health", 1);
        if (search.closest("zzzzzzzzzzzzzz", 3).size() != 3) throw new AssertionError("Closest suggestions");
        if (!search.highlightTerms("crjhjcnm").contains("скорость")) throw new AssertionError("Corrected highlight");
        if (!search.highlightTerms(";bpym").contains("жизнь")) throw new AssertionError("Punctuation layout key");
        if (!search.find("", 10).isEmpty()) throw new AssertionError("Blank query");
        if (!search.find("zzzzzzzzzzzzzz", 10).isEmpty()) throw new AssertionError("Unrelated query");
        if (search.find("speed", 1).size() != 1) throw new AssertionError("Result limit");
        if (!SettingsSearch.normalize("Ёж / ЕЖ").equals("еж еж")) throw new AssertionError("Yo normalization");
        if (SettingsSearch.distance("speed", "speeed") != 1 || SettingsSearch.distance("speed", "sепед") == 0)
            throw new AssertionError("Distance");
        System.out.println("Settings search: 21 regression checks passed");
    }

    private static void first(SettingsSearch search, String query, int id) {
        var results = search.find(query, 10);
        if (results.isEmpty() || results.get(0).id() != id) throw new AssertionError(query + " -> " + results);
    }
}
