package com.ksorgh.yblknpc.platform;

import net.minecraft.server.level.ServerPlayer;

public final class PlayerLanguage {
    private PlayerLanguage() {}
    private static final java.util.Map<ServerPlayer,String> languages = new java.util.WeakHashMap<>();
    public static String get(ServerPlayer player) { return languages.getOrDefault(player,"en_us"); }
    public static void update(ServerPlayer player,String language) { languages.put(player,language); }
}
