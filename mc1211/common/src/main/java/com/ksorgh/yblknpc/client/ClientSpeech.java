package com.ksorgh.yblknpc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.SpeechPacket;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Speech bubbles above NPCs: the last few lines of each, fading out. */
public final class ClientSpeech {
    private static final int MAX_WIDTH = 150;
    private static final int MAX_BUBBLES = 3;
    private static final Map<Integer, Deque<Bubble>> BUBBLES = new HashMap<>();

    private record Bubble(List<FormattedCharSequence> lines, long start, long end) {
    }

    private ClientSpeech() {
    }

    public static void onSpeech(SpeechPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Entity entity = mc.level.getEntity(packet.entity());
        if (!Theme.config(ClientConfig.SPEECH_BUBBLES, true) || entity == null) {
            if (entity != null) {
                mc.gui.getChat().addMessage(Lang.msg("speech.line", entity.getDisplayName(), packet.text()));
            }
            return;
        }
        long now = mc.level.getGameTime();
        Deque<Bubble> bubbles = BUBBLES.computeIfAbsent(packet.entity(), id -> new ArrayDeque<>());
        bubbles.addLast(new Bubble(mc.font.split(packet.text(), MAX_WIDTH), now, now + packet.ticks()));
        while (bubbles.size() > MAX_BUBBLES) {
            bubbles.removeFirst();
        }
    }

    public static void clear() {
        BUBBLES.clear();
    }

    /** Draws the NPC's bubbles above its head (and above its name, if shown). */
    public static void render(NpcEntity npc, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                              EntityRenderDispatcher dispatcher, Font font) {
        Deque<Bubble> bubbles = BUBBLES.get(npc.getId());
        if (bubbles == null || npc.level() == null) {
            return;
        }
        long now = npc.level().getGameTime();
        for (Iterator<Bubble> it = bubbles.iterator(); it.hasNext(); ) {
            if (it.next().end() <= now) {
                it.remove();
            }
        }
        if (bubbles.isEmpty()) {
            BUBBLES.remove(npc.getId());
            return;
        }
        if (dispatcher.distanceToSqr(npc) > 32.0 * 32.0) {
            return;
        }
        poseStack.pushPose();
        boolean nameShown = npc.getNameVisibility() != NameVisibility.NEVER && (npc.shouldShowName() || dispatcher.crosshairPickEntity == npc);
        float nameOffset = nameShown ? 0.3F : 0.0F;
        poseStack.translate(0.0F, (npc.getBbHeight()+0.5F) + nameOffset + 0.05F, 0.0F);
        poseStack.mulPose(dispatcher.cameraOrientation());
        poseStack.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f matrix = poseStack.last().pose();
        float y = 0;
        // Newest bubble at the bottom, older ones stacked above it.
        Bubble[] ordered = bubbles.toArray(new Bubble[0]);
        for (int i = ordered.length - 1; i >= 0; i--) {
            Bubble bubble = ordered[i];
            float age = now + partialTick - bubble.start();
            float left = bubble.end() - now - partialTick;
            float alpha = Mth.clamp(Math.min(age / 4.0F, left / 10.0F), 0.0F, 1.0F);
            int textAlpha = Math.max(4, (int) (alpha * 255.0F)) << 24;
            int background = (int) (alpha * 0.55F * 255.0F) << 24;
            y -= bubble.lines().size() * 10 + 4;
            for (int line = 0; line < bubble.lines().size(); line++) {
                FormattedCharSequence text = bubble.lines().get(line);
                float x = -font.width(text) / 2.0F;
                font.drawInBatch(text, x, y + line * 10, 0xFFFFFF | textAlpha, false, matrix, buffers, Font.DisplayMode.NORMAL,
                        background, LightTexture.FULL_BRIGHT);
            }
        }
        poseStack.popPose();
    }
}
