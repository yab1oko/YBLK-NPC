package com.ksorgh.yblknpc.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.network.ModNetwork;
import com.ksorgh.yblknpc.network.SpeechPacket;

/** NPCs saying lines aloud: a speech bubble for nearby players, or a chat line for those who turned bubbles off. */
public final class NpcSpeech {
    public static final double RANGE = 16.0;

    private NpcSpeech() {
    }

    public static void say(NpcEntity npc, Component text) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        // Long lines stay longer: two seconds plus about a second per twelve characters.
        int ticks = Math.min(20 * 30, 40 + text.getString().length() * 20 / 12);
        SpeechPacket packet = new SpeechPacket(npc.getId(), text, ticks);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(npc) < RANGE * RANGE) {
                ModNetwork.sendTo(player, packet);
            }
        }
    }
}
