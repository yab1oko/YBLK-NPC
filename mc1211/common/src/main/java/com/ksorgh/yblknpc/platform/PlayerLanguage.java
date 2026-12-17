package com.ksorgh.yblknpc.platform;

import net.minecraft.server.level.ServerPlayer;

public final class PlayerLanguage {
    private PlayerLanguage() {}
    public static String get(ServerPlayer player) { return player.getLanguage(); }
}
