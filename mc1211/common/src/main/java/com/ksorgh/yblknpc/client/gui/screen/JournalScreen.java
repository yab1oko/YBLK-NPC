package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.api.journal.JournalEntry;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.ClientJournal;
import com.ksorgh.yblknpc.client.ClientQuests;
import com.ksorgh.yblknpc.client.QuestTracker;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.quest.QuestState;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The player's journal. Quests: open and completed quests with their objectives and progress, rewards and who gave
 * them; a quest can be tracked on the screen (the tracker itself can be switched off here) or abandoned. Entries of
 * addons (deliveries and the like) are listed with the quests and tracked the same way. Factions: the
 * factions the player has met, with their reputation, its tier and what that means, and whom they are allied or at
 * war with.
 */
public class JournalScreen extends UiScreen {
    private enum Tab { QUESTS, FACTIONS }

    private static Tab tab = Tab.QUESTS;
    private static boolean showCompleted;
    @Nullable
    private static String selectedQuest;
    @Nullable
    private static String selectedFaction;
    private int seenVersion;
    private int seenJournalVersion;

    /** A row of the Quests tab: a quest, or an addon's journal entry. */
    private sealed interface Item permits QuestItem, EntryItem {
        String id();

        Component title();
    }

    private record QuestItem(Quest quest) implements Item {
        @Override
        public String id() {
            return quest.id;
        }

        @Override
        public Component title() {
            return Component.literal(quest.displayTitle());
        }
    }

    private record EntryItem(JournalEntry entry) implements Item {
        @Override
        public String id() {
            return entry.id();
        }

        @Override
        public Component title() {
            return entry.title();
        }
    }

    public JournalScreen() {
        super(Lang.gui("journal.title"), null);
    }

    @Override
    protected void build() {
        seenVersion = ClientFactions.version();
        seenJournalVersion = ClientJournal.version();
        int w = Math.min(480, width - 20);
        int h = Math.min(300, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;

        int tabWidth = 80;
        int tx = px + w - 8 - tabWidth * 2 - 4;
        panel.add(new UiButton(Lang.gui("journal.tab.quests"), () -> switchTab(Tab.QUESTS)).selected(() -> tab == Tab.QUESTS)
                .style(UiButton.Style.SECONDARY)).setBounds(tx, py + 4, tabWidth, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("journal.tab.factions"), () -> switchTab(Tab.FACTIONS)).selected(() -> tab == Tab.FACTIONS)
                .style(UiButton.Style.SECONDARY)).setBounds(tx + tabWidth + 4, py + 4, tabWidth, Theme.CONTROL_HEIGHT);
        if (tab == Tab.QUESTS) {
            buildQuests(panel, px, py, w, h, top);
        } else {
            buildFactions(panel, px, py, w, h, top);
        }
    }

    // ---- quests ------------------------------------------------------------------------------------------------

    private void buildQuests(UiPanel panel, int px, int py, int w, int h, int top) {
        int listWidth = Math.min(170, w / 3 + 10);
        int half = (listWidth - 4) / 2;
        panel.add(new UiButton(Lang.gui("quest.log.open"), () -> switchQuests(false)).selected(() -> !showCompleted).style(UiButton.Style.SECONDARY))
                .setBounds(px + 8, top, half, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("quest.log.completed"), () -> switchQuests(true)).selected(() -> showCompleted).style(UiButton.Style.SECONDARY))
                .setBounds(px + 12 + half, top, listWidth - half - 4, Theme.CONTROL_HEIGHT);

        List<Item> items = new ArrayList<>();
        ClientQuests.list(showCompleted).forEach(quest -> items.add(new QuestItem(quest)));
        ClientJournal.list(showCompleted).forEach(entry -> items.add(new EntryItem(entry)));
        if (selectedQuest == null || items.stream().noneMatch(item -> item.id().equals(selectedQuest))) {
            Quest tracked = ClientQuests.tracked();
            JournalEntry trackedEntry = ClientJournal.tracked();
            String trackedId = tracked != null ? tracked.id : trackedEntry != null ? trackedEntry.id() : null;
            selectedQuest = !showCompleted && trackedId != null ? trackedId : items.isEmpty() ? null : items.get(0).id();
        }
        UiList<Item> list = new UiList<>(Item::title)
                .secondary(JournalScreen::secondary)
                .color(item -> item instanceof QuestItem q ? ClientQuests.state(q.quest().id) == QuestState.READY ? Theme.SUCCESS : Theme.FIELD_TEXT
                        : ((EntryItem) item).entry().state() == JournalEntry.State.FAILED ? Theme.DANGER : Theme.FIELD_TEXT)
                .rowHeight(24)
                .selected(() -> find(items, selectedQuest))
                .onSelect(item -> {
                    selectedQuest = item.id();
                    rebuild();
                })
                .emptyText(Lang.gui(showCompleted ? "quest.log.none_completed" : "quest.log.none_open"));
        list.setItems(items);
        int listTop = top + Theme.CONTROL_HEIGHT + 6;
        int hudY = py + h - Theme.CONTROL_HEIGHT - 8;
        panel.add(list).setBounds(px + 8, listTop, listWidth, hudY - listTop - 4);
        boolean hud = ClientFactions.player().questHud();
        panel.add(new UiButton(Lang.gui(hud ? "journal.hud.on" : "journal.hud.off"), () -> setQuestHud(!hud))
                .selected(() -> ClientFactions.player().questHud()).style(UiButton.Style.SECONDARY))
                .tooltip(Lang.gui("journal.hud"), Lang.gui("journal.hud.tooltip"))
                .setBounds(px + 8, hudY, listWidth, Theme.CONTROL_HEIGHT);

        Item selected = find(items, selectedQuest);
        if (selected instanceof EntryItem entryItem) {
            buildEntry(panel, entryItem.entry(), px + listWidth + 16, py, w - listWidth - 24, h, top);
            return;
        }
        Quest quest = selected instanceof QuestItem questItem ? questItem.quest() : null;
        if (quest == null) {
            return;
        }
        int dx = px + listWidth + 16;
        int dw = w - listWidth - 24;
        panel.add(new UiLabel(Component.literal(quest.displayTitle())).color(Theme.WARNING)).setBounds(dx, top + 2, dw, 10);
        QuestState state = ClientQuests.state(quest.id);
        String giver = ClientQuests.giver(quest.id);
        Component status = state != QuestState.READY ? stateName(state)
                : quest.turnIn() == Quest.TurnIn.NPC && quest.recipient.isBlank() && !giver.isEmpty()
                    ? Lang.gui("quest.return.named", giver) : quest.returnLabel();
        panel.add(new UiLabel(status).color(state == QuestState.READY ? Theme.SUCCESS : Theme.TEXT_MUTED)).setBounds(dx, top + 14, dw, 10);
        int detailsTop = top + 28;
        if (!giver.isEmpty()) {
            panel.add(new UiLabel(Lang.gui("journal.quest.giver", giver)).color(Theme.TEXT_DIM)).setBounds(dx, top + 26, dw, 10);
            detailsTop += 12;
        }

        boolean open = ClientQuests.isOpen(quest.id);
        int buttonsY = py + h - Theme.CONTROL_HEIGHT - 8;
        UiScrollPanel body = panel.add(new UiScrollPanel());
        body.setBounds(dx - 4, detailsTop, dw + 4, (open ? buttonsY - 4 : py + h - 8) - detailsTop);
        QuestView.build(body, quest, open ? ClientQuests.progress(quest) : null, dx, detailsTop + 2, dw - 10);

        if (open) {
            int bw = (dw - 4) / 2;
            if(state==QuestState.READY&&quest.choiceCount>0&&!quest.boardOnly()&&quest.recipient.isBlank()){panel.add(new UiButton(Lang.gui("quest_rewards.choose"),()->{var request=new CompoundTag();request.putString("Quest",quest.id);NbtTransfer.sendToServer(com.ksorgh.yblknpc.quest.QuestRewardChoices.REQUEST,request);}).style(UiButton.Style.PRIMARY)).setBounds(dx,buttonsY-Theme.CONTROL_HEIGHT-4,dw,Theme.CONTROL_HEIGHT);body.setBounds(dx-4,detailsTop,dw+4,buttonsY-Theme.CONTROL_HEIGHT-10-detailsTop);}
            boolean tracked = quest.id.equals(ClientFactions.player().trackedQuest());
            panel.add(new UiButton(Lang.gui(tracked ? "quest.log.untrack" : "quest.log.track"), () -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("Quest", tracked ? "" : quest.id);
                NbtTransfer.sendToServer(QuestService.CHANNEL_TRACK, tag);
                ClientFactions.player().setTrackedQuest(tracked ? "" : quest.id);
                rebuild();
            }).style(tracked ? UiButton.Style.SECONDARY : UiButton.Style.PRIMARY)).tooltip(Lang.gui("quest.log.track.tooltip"))
                    .setBounds(dx, buttonsY, bw, Theme.CONTROL_HEIGHT);
            panel.add(new UiButton(Lang.gui("quest.log.abandon"), () -> UiDialog.open(ui, Lang.gui("quest.log.abandon"),
                    Lang.gui("quest.log.abandon.confirm", quest.displayTitle()), List.of(
                            new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                            }),
                            new UiDialog.Choice(Lang.gui("quest.log.abandon"), UiButton.Style.DANGER, () -> {
                                CompoundTag tag = new CompoundTag();
                                tag.putString("Quest", quest.id);
                                NbtTransfer.sendToServer(QuestService.CHANNEL_ABANDON, tag);
                            })))).style(UiButton.Style.DANGER)).setEnabled(quest.abandonable)
                    .setBounds(dx + bw + 4, buttonsY, dw - bw - 4, Theme.CONTROL_HEIGHT);
        }
    }

    private static Component secondary(Item item) {
        if (item instanceof QuestItem q) {
            Quest quest = q.quest();
            return quest.category.isBlank() ? stateName(ClientQuests.state(quest.id))
                    : Component.literal(quest.category + " · ").append(stateName(ClientQuests.state(quest.id)));
        }
        return entryState(((EntryItem) item).entry());
    }

    @org.jetbrains.annotations.Nullable
    private static Item find(List<Item> items, @org.jetbrains.annotations.Nullable String id) {
        if (id == null) {
            return null;
        }
        for (Item item : items) {
            if (item.id().equals(id)) {
                return item;
            }
        }
        return null;
    }

    private static Component entryState(JournalEntry entry) {
        return switch (entry.state()) {
            case ACTIVE -> stateName(QuestState.ACTIVE);
            case COMPLETED -> stateName(QuestState.COMPLETED);
            case FAILED -> Lang.gui("journal.entry.failed");
        };
    }

    /** An addon's entry: who gave it, what to do, the time left and the target; it can be tracked like a quest. */
    private void buildEntry(UiPanel panel, JournalEntry entry, int dx, int py, int dw, int h, int top) {
        panel.add(new UiLabel(entry.title()).color(Theme.WARNING)).setBounds(dx, top + 2, dw, 10);
        int stateColor = entry.state() == JournalEntry.State.FAILED ? Theme.DANGER
                : entry.state() == JournalEntry.State.COMPLETED ? Theme.SUCCESS : Theme.TEXT_MUTED;
        panel.add(new UiLabel(entryState(entry)).color(stateColor)).setBounds(dx, top + 14, dw, 10);
        int detailsTop = top + 28;
        if (!entry.giver().isEmpty()) {
            panel.add(new UiLabel(Lang.gui("journal.quest.giver", entry.giver())).color(Theme.TEXT_DIM)).setBounds(dx, top + 26, dw, 10);
            detailsTop += 12;
        }
        boolean active = entry.isActive();
        int buttonsY = py + h - Theme.CONTROL_HEIGHT - 8;
        UiScrollPanel body = panel.add(new UiScrollPanel());
        body.setBounds(dx - 4, detailsTop, dw + 4, (active ? buttonsY - 4 : py + h - 8) - detailsTop);
        int y = detailsTop + 2;
        UiLabel description = new UiLabel(entry.description()).color(Theme.TEXT).wrap();
        description.setBounds(dx, y, dw - 10, 10);
        description.setBounds(dx, y, dw - 10, description.wrappedHeight());
        body.add(description);
        y += description.getHeight() + 6;
        if (active && entry.deadline() != JournalEntry.NO_DEADLINE) {
            body.add(new UiLabel(() -> {
                Minecraft mc = Minecraft.getInstance();
                long seconds = mc.level != null ? entry.ticksLeft(mc.level.getGameTime()) / 20L : 0L;
                return Lang.gui("journal.entry.time_left", QuestTracker.timer(seconds))
                        .withStyle(style -> style.withColor((seconds < 60 ? Theme.DANGER : Theme.TEXT) & 0xFFFFFF));
            })).setBounds(dx, y, dw - 10, 10);
            y += 12;
        }
        if (entry.target() != null && entry.dimension() != null) {
            String where = entry.target().getX() + " " + entry.target().getY() + " " + entry.target().getZ() + "  "
                    + entry.dimension().location().toString().replace("minecraft:", "");
            body.add(new UiLabel(Lang.gui("journal.entry.target", where)).color(Theme.TEXT_DIM)).setBounds(dx, y, dw - 10, 10);
            y += 12;
            if (active) {
                body.add(new UiLabel(() -> {
                    Component distance = QuestTracker.distance(Minecraft.getInstance(), entry);
                    return distance != null ? distance : Component.empty();
                }).color(Theme.TEXT_DIM)).setBounds(dx, y, dw - 10, 10);
            }
        }
        if (active) {
            int bw = (dw - 4) / 2;
            boolean tracked = entry.id().equals(ClientFactions.player().trackedQuest());
            panel.add(new UiButton(Lang.gui(tracked ? "quest.log.untrack" : "quest.log.track"), () -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("Quest", tracked ? "" : entry.id());
                NbtTransfer.sendToServer(QuestService.CHANNEL_TRACK, tag);
                ClientFactions.player().setTrackedQuest(tracked ? "" : entry.id());
                rebuild();
            }).style(tracked ? UiButton.Style.SECONDARY : UiButton.Style.PRIMARY)).tooltip(Lang.gui("quest.log.track.tooltip"))
                    .setBounds(dx, buttonsY, bw, Theme.CONTROL_HEIGHT);
            panel.add(new UiButton(Lang.gui("quest.log.abandon"), () -> {
            }).style(UiButton.Style.DANGER)).setEnabled(false).tooltip(Lang.gui("journal.entry.no_abandon"))
                    .setBounds(dx + bw + 4, buttonsY, dw - bw - 4, Theme.CONTROL_HEIGHT);
        }
    }

    private void switchQuests(boolean completed) {
        if (showCompleted != completed) {
            showCompleted = completed;
            selectedQuest = null;
            rebuild();
        }
    }

    /** The on-screen tracker, saved with the player. */
    private void setQuestHud(boolean show) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Show", show);
        NbtTransfer.sendToServer(QuestService.CHANNEL_HUD, tag);
        ClientFactions.player().setQuestHud(show);
        rebuild();
    }

    private static Component stateName(QuestState state) {
        return Lang.gui("quest.state." + state.id());
    }

    // ---- factions ----------------------------------------------------------------------------------------------

    /** Factions the player has met, without the neutral default. */
    private static List<Faction> knownFactions() {
        return ClientFactions.player().knownFactions().stream()
                .map(ClientFactions::get)
                .filter(faction -> faction != null && !Faction.NEUTRAL.equals(faction.id()))
                .toList();
    }

    private void buildFactions(UiPanel panel, int px, int py, int w, int h, int top) {
        int listWidth = Math.min(170, w / 3 + 10);
        List<Faction> factions = knownFactions();
        if (selectedFaction == null || factions.stream().noneMatch(faction -> faction.id().equals(selectedFaction))) {
            selectedFaction = factions.isEmpty() ? null : factions.get(0).id();
        }
        UiList<Faction> list = new UiList<Faction>(Faction::displayName)
                .secondary(faction -> ReputationTier.of(ClientFactions.reputation(faction.id()), faction.thresholds(ClientFactions.rules())).displayName())
                .color(faction -> Theme.readable(0xFF000000 | faction.color))
                .rowHeight(24)
                .selected(() -> selectedFaction == null ? null : ClientFactions.get(selectedFaction))
                .onSelect(faction -> {
                    selectedFaction = faction.id();
                    rebuild();
                })
                .emptyText(Lang.gui("journal.factions.none"));
        list.setItems(factions);
        panel.add(list).setBounds(px + 8, top, listWidth, py + h - top - 8);

        Faction faction = selectedFaction != null ? ClientFactions.get(selectedFaction) : null;
        if (faction == null) {
            return;
        }
        int dx = px + listWidth + 16;
        int dw = w - listWidth - 24;
        int reputation = ClientFactions.reputation(faction.id());
        int[] limits = faction.thresholds(ClientFactions.rules());
        ReputationTier tier = ReputationTier.of(reputation, limits);
        panel.add(new UiLabel(faction.displayName()).color(Theme.readableOnPanel(0xFF000000 | faction.color))).setBounds(dx, top + 2, dw, 10);
        panel.add(new UiLabel(Lang.gui("journal.faction.reputation", reputation)).color(Theme.TEXT)).setBounds(dx, top + 18, dw, 10);
        panel.add(new UiLabel(Lang.gui("journal.faction.tier", tier.displayName()))
                .color(Theme.readableOnPanel(0xFF000000 | tier.color()))).setBounds(dx, top + 30, dw, 10);
        panel.add(new ReputationBar(reputation, tier, limits)).setBounds(dx, top + 44, dw - 4, 8);
        ReputationTier next = tier.ordinal() + 1 < ReputationTier.values().length ? ReputationTier.values()[tier.ordinal() + 1] : null;
        Component toNext = next != null ? Lang.gui("journal.faction.next", next.minimum(limits) - reputation, next.displayName())
                : Lang.gui("journal.faction.top");
        panel.add(new UiLabel(toNext).color(Theme.TEXT_MUTED)).setBounds(dx, top + 56, dw, 10);

        Component attitude;
        int attitudeColor;
        if (faction.isHostileTo(tier)) {
            attitude = Lang.gui("journal.faction.attitude.hostile");
            attitudeColor = Theme.DANGER;
        } else if (tier.ordinal() >= ReputationTier.FRIENDLY.ordinal()) {
            attitude = Lang.gui("journal.faction.attitude.friendly");
            attitudeColor = Theme.SUCCESS;
        } else {
            attitude = Lang.gui("journal.faction.attitude.neutral");
            attitudeColor = Theme.TEXT_DIM;
        }
        panel.add(new UiLabel(attitude).color(attitudeColor).wrap()).setBounds(dx, top + 72, dw, 20);

        UiScrollPanel body = panel.add(new UiScrollPanel());
        int bodyTop = top + 96;
        body.setBounds(dx - 4, bodyTop, dw + 4, py + h - 8 - bodyTop);
        int y = bodyTop + 2;
        body.add(new UiLabel(Lang.gui("journal.faction.relations")).color(Theme.accent())).setBounds(dx, y, dw - 10, 10);
        y += 13;
        boolean any = false;
        for (Map.Entry<String, Relation> relation : faction.relations().entrySet()) {
            Faction other = ClientFactions.get(relation.getKey());
            if (other == null || relation.getValue() == Relation.NEUTRAL || !ClientFactions.player().knownFactions().contains(other.id())) {
                continue;
            }
            any = true;
            Component line = Component.empty().append(other.displayName()).append(" — ")
                    .append(Lang.gui("faction.relation." + relation.getValue().getSerializedName()));
            body.add(new UiLabel(line).color(relation.getValue() == Relation.ENEMY ? Theme.DANGER : Theme.SUCCESS)).setBounds(dx + 4, y, dw - 14, 10);
            y += 12;
        }
        if (!any) {
            body.add(new UiLabel(Lang.gui("journal.faction.relations.none")).color(Theme.TEXT_MUTED)).setBounds(dx + 4, y, dw - 14, 10);
        }
    }

    /** How far the reputation has come within its tier. */
    private static final class ReputationBar extends UiElement {
        private final float fraction;
        private final int color;

        ReputationBar(int reputation, ReputationTier tier, int[] limits) {
            ReputationTier[] tiers = ReputationTier.values();
            int min = tier.minimum(limits);
            int max = tier.ordinal() + 1 < tiers.length ? tiers[tier.ordinal() + 1].minimum(limits) : Reputation.MAX;
            fraction = max > min ? Mth.clamp((reputation - min) / (float) (max - min), 0.0F, 1.0F) : 1.0F;
            color = 0xFF000000 | tier.color();
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Theme.drawField(g, x, y, width, height, 0.0F, 0.0F, false);
            UiRender.rect(g, x + 1, y + 1, (width - 2) * fraction, height - 2, color);
        }
    }

    private void switchTab(Tab next) {
        if (tab != next) {
            tab = next;
            rebuild();
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Progress and reputation arrive with the player data, addon entries on their own; refresh when either changed.
        if (seenVersion != ClientFactions.version() || seenJournalVersion != ClientJournal.version()) {
            rebuild();
        }
    }

    /** The quest list changed (a quest was started, finished or edited). */
    public void onLog() {
        rebuild();
    }
}
