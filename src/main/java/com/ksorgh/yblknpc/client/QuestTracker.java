package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import com.ksorgh.yblknpc.api.journal.JournalEntry;
import com.ksorgh.yblknpc.client.gui.JournalLayout;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestState;
import com.ksorgh.yblknpc.quest.QuestTexts;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** HUD overlay with the tracked quest's objectives, or the tracked journal entry of an addon. */
public final class QuestTracker {
    private static final int WIDTH = 150;
    // Fixed colors: the tracker always sits on its own dark box over the world, whatever the interface theme.
    private static final int TITLE = 0xFFFFD25A;
    private static final int TEXT = 0xFFD8D8D8;
    private static final int DONE = 0xFF7CDB7C;
    private static final int URGENT = 0xFFFF6B5E;
    private static final int MAX_ENTRY_LINES = 3;

    private QuestTracker() {
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null
                || !Theme.config(ClientConfig.QUEST_TRACKER, true) || !ClientFactions.player().questHud()) {
            return;
        }
        Quest quest = ClientQuests.tracked();
        if (quest == null) {
            JournalEntry entry = ClientJournal.tracked();
            if (entry != null) {
                renderEntry(mc, g, entry, screenWidth, screenHeight);
            }
            return;
        }
        Font font = mc.font;
        float scale = Theme.config(ClientConfig.QUEST_TRACKER_SCALE, 1.0).floatValue();
        int[] progress = ClientQuests.progress(quest);
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (ClientQuests.state(quest.id) == QuestState.READY) {
            String giver = ClientQuests.giver(quest.id);
            add(font, lines, colors, giver.isEmpty() ? Lang.gui("quest.tracker.ready") : Lang.gui("quest.log.return_to", giver), DONE);
        } else {
            for (int i = 0; i < quest.objectives.size(); i++) {
                Quest.Objective objective = quest.objectives.get(i);
                int required = objective.required();
                boolean done = progress[i] >= required;
                Component text = Component.literal(done ? "✔ " : "• ").append(QuestTexts.objective(objective));
                if (required > 1) {
                    text = Component.empty().append(text).append(Component.literal(" " + Math.min(progress[i], required) + "/" + required));
                }
                add(font, lines, colors, text, done ? DONE : TEXT);
            }
        }
        drawPanel(g, font, Component.literal(quest.displayTitle()), lines, colors, scale, screenWidth, screenHeight);
    }

    /** An addon's entry: its description, the time left and how far the target is. */
    private static void renderEntry(Minecraft mc, GuiGraphics g, JournalEntry entry, int screenWidth, int screenHeight) {
        Font font = mc.font;
        float scale = Theme.config(ClientConfig.QUEST_TRACKER_SCALE, 1.0).floatValue();
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        // A short summary: the description's first lines (the journal shows all of it).
        List<FormattedCharSequence> description = font.split(entry.description(), WIDTH - 12);
        for (int i = 0; i < description.size() && i < MAX_ENTRY_LINES; i++) {
            boolean cut = i == MAX_ENTRY_LINES - 1 && description.size() > MAX_ENTRY_LINES;
            lines.add(cut ? UiRender.ellipsize(font, Component.literal(text(description.get(i)) + "…"), WIDTH - 12) : description.get(i));
            colors.add(TEXT);
        }
        if (mc.level != null && entry.deadline() != JournalEntry.NO_DEADLINE) {
            long seconds = entry.ticksLeft(mc.level.getGameTime()) / 20L;
            add(font, lines, colors, Lang.gui("journal.entry.time_left", timer(seconds)), seconds < 60 ? URGENT : TEXT);
        }
        Component distance = distance(mc, entry);
        if (distance != null) {
            add(font, lines, colors, distance, TEXT);
        }
        drawPanel(g, font, entry.title(), lines, colors, scale, screenWidth, screenHeight);
    }

    private static void drawPanel(GuiGraphics g, Font font, Component title, List<FormattedCharSequence> lines,
                                  List<Integer> colors, float scale, int screenWidth, int screenHeight) {
        // Prefer all lines at the configured scale. On cramped screens the journal still contains the full entry.
        int shown = Math.min(lines.size(), Math.max(0, (int)((screenHeight / scale - 16) / 10)));
        JournalLayout.Rect box = null;
        while (shown >= 0 && box == null) {
            int width = (int)Math.ceil(WIDTH * scale);
            box = JournalLayout.hud(screenWidth, screenHeight, width, (int)Math.ceil((16 + shown * 10) * scale));
            if (box == null) {
                if (shown > 0) shown--;
                else if (scale > 0.5F) scale = Math.max(0.5F, scale - 0.25F);
                else return;
            }
        }
        if (box == null) return;
        int height = 16 + shown * 10;
        g.pose().pushPose();
        g.pose().translate(box.x(), box.y(), 0);
        g.pose().scale(scale, scale, 1.0F);
        UiRender.roundedRect(g, 0, 0, WIDTH, height, Theme.RADIUS, 0x90101216);
        UiRender.roundedRect(g, 0, 4, 2, 8, 1, TITLE);
        UiRender.text(g, font, UiRender.ellipsize(font, title, WIDTH - 12), 6, 4, TITLE);
        for (int i = 0; i < shown; i++) {
            UiRender.text(g, font, lines.get(i), 6, 15 + i * 10, colors.get(i));
        }
        g.pose().popPose();
    }

    private static String text(FormattedCharSequence line) {
        StringBuilder builder = new StringBuilder();
        line.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString().stripTrailing();
    }

    /** "3:07", or "1:02:07" for an hour and more. */
    public static String timer(long seconds) {
        long s = Math.max(0L, seconds);
        return s >= 3600L ? String.format("%d:%02d:%02d", s / 3600L, s / 60L % 60L, s % 60L) : String.format("%d:%02d", s / 60L, s % 60L);
    }

    /** "Target: 120 m" in the same dimension, "Target: in another world" elsewhere; null without a target. */
    @org.jetbrains.annotations.Nullable
    public static Component distance(Minecraft mc, JournalEntry entry) {
        if (entry.target() == null || entry.dimension() == null || mc.player == null) {
            return null;
        }
        if (!mc.player.level().dimension().equals(entry.dimension())) {
            return Lang.gui("journal.entry.elsewhere");
        }
        double dx = entry.target().getX() + 0.5 - mc.player.getX();
        double dz = entry.target().getZ() + 0.5 - mc.player.getZ();
        return Lang.gui("journal.entry.distance", (int) Math.sqrt(dx * dx + dz * dz));
    }

    private static void add(Font font, List<FormattedCharSequence> lines, List<Integer> colors, Component text, int color) {
        for (FormattedCharSequence line : font.split(text, WIDTH - 12)) {
            lines.add(line);
            colors.add(color);
        }
    }
}
