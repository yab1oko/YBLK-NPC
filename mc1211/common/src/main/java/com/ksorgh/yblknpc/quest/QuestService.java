package com.ksorgh.yblknpc.quest;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.item.Item;
import com.ksorgh.yblknpc.config.ServerConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Compare;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.action.Placeholders;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.script.ScriptEvents;
import com.ksorgh.yblknpc.util.Lang;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Player progress through quests, kept in the player's data under the quest id:
 * {@code State}, {@code Progress} (per objective), {@code Completions}, {@code LastCompleted} and {@code Giver}.
 */
public final class QuestService {
    public static final String CHANNEL_LOG = "quest_log";
    public static final String CHANNEL_OFFER = "quest_offer";
    public static final String CHANNEL_ACCEPT = "quest_accept";
    public static final String CHANNEL_ABANDON = "quest_abandon";
    public static final String CHANNEL_TRACK = "quest_track";
    /** Shows or hides the quest tracker on the player's screen. */
    public static final String CHANNEL_HUD = "quest_hud";
    /** Chains of auto-completing quests are cut off here. */
    private static final int MAX_DEPTH = 8;
    private static int depth;

    private QuestService() {
    }

    public static void init() {
        QuestRewardChoices.init();
        NbtTransfer.registerServer(CHANNEL_ACCEPT, (player, tag) -> {
            Entity entity = player.serverLevel().getEntity(tag.getInt("Npc"));
            String id = tag.getString("Quest");
            Quest quest = QuestManager.get(player.server).quest(id);
            if (entity instanceof NpcEntity npc && quest != null && npc.distanceToSqr(player) < 100.0
                    && npc.questLink().quests.contains(id)) {
                start(player, quest, npc);
            }
        });
        NbtTransfer.registerServer(CHANNEL_ABANDON, (player, tag) -> abandon(player, tag.getString("Quest")));
        NbtTransfer.registerServer(CHANNEL_HUD, (player, tag) -> PlayerNpcData.get(player).setQuestHud(tag.getBoolean("Show")));
        NbtTransfer.registerServer(CHANNEL_TRACK, (player, tag) -> {
            String id = tag.getString("Quest");
            PlayerNpcData data = PlayerNpcData.get(player);
            data.setTrackedQuest(id.isEmpty() || data.quests().contains(id, Tag.TAG_COMPOUND) || ExternalJournal.isActive(player, id) ? id : "");
        });

        Conditions.register(ConditionType.of("quest_state", List.of(Param.of("Quest", Param.Kind.QUEST), Param.of("State", Param.Kind.QUEST_STATE)),
                (cfg, ctx) -> ctx.player() != null && state(ctx.player(), cfg.getString("Quest")) == QuestState.byId(cfg.getString("State"))));
        Conditions.register(ConditionType.of("quest_available", List.of(Param.of("Quest", Param.Kind.QUEST)), (cfg, ctx) -> {
            Quest quest = ctx.player() != null ? QuestManager.get(ctx.level().getServer()).quest(cfg.getString("Quest")) : null;
            return quest != null && canStart(ctx.player(), quest, ctx.npc());
        }));
        Conditions.register(ConditionType.of("quest_completions", List.of(Param.of("Quest", Param.Kind.QUEST), Param.of("Compare", Param.Kind.COMPARE),
                Param.integer("Value", 1)), (cfg, ctx) -> ctx.player() != null
                && Compare.byId(cfg.getString("Compare")).test(completions(ctx.player(), cfg.getString("Quest")), cfg.getDouble("Value"))));
        Conditions.register(ConditionType.of("quest_cooldown", List.of(Param.of("Quest", Param.Kind.QUEST)), (cfg, ctx) -> {
            Quest quest = ctx.player() != null ? QuestManager.get(ctx.level().getServer()).quest(cfg.getString("Quest")) : null;
            return quest != null && cooldownLeft(ctx.player(), quest) > 0;
        }));
        Actions.register(ActionType.of("start_quest", List.of(Param.of("Quest", Param.Kind.QUEST)), (cfg, ctx) -> {
            Quest quest = QuestManager.get(ctx.level().getServer()).quest(cfg.getString("Quest"));
            if (ctx.player() != null && quest != null && !start(ctx.player(), quest, ctx.npc())) {
                explainCannotStart(ctx.player(), quest, ctx.npc());
            }
        }));
        // "Turn in quest": the objectives are checked, delivered items taken, rewards given and the quest completed.
        Actions.register(ActionType.of("complete_quest", List.of(Param.of("Quest", Param.Kind.QUEST)), (cfg, ctx) -> {
            ServerPlayer player = ctx.player();
            Quest quest = player != null ? QuestManager.get(player.server).quest(cfg.getString("Quest")) : null;
            if (quest != null && !turnIn(player, quest.id, ctx.npc()) && state(player, quest.id) == QuestState.ACTIVE) {
                player.sendSystemMessage(Lang.msg("quest.not_ready", quest.displayTitle()).withStyle(ChatFormatting.YELLOW));
            }
            if(quest!=null&&quest.choiceCount>0&&state(player,quest.id)==QuestState.READY)ctx.closeDialog();
        }));
        Actions.register(ActionType.of("quest_progress", List.of(Param.of("Quest", Param.Kind.QUEST), Param.integer("Objective", 1),
                Param.integer("Amount", 1)), (cfg, ctx) -> {
            if (ctx.player() != null) {
                addProgress(ctx.player(), cfg.getString("Quest"), cfg.getInt("Objective") - 1, cfg.getInt("Amount"));
            }
        }));
        Actions.register(ActionType.of("reset_quest", List.of(Param.of("Quest", Param.Kind.QUEST)), (cfg, ctx) -> {
            if (ctx.player() != null) {
                reset(ctx.player(), cfg.getString("Quest"));
            }
        }));
    }

    // ---- state -------------------------------------------------------------------------------------------------

    public static QuestState state(ServerPlayer player, String id) {
        return QuestState.byId(PlayerNpcData.get(player).quests().getCompound(id).getString("State"));
    }

    /** The player's entry for a quest, created (and stored) if missing. */
    private static CompoundTag entry(ServerPlayer player, String id) {
        CompoundTag quests = PlayerNpcData.get(player).quests();
        if (!quests.contains(id, Tag.TAG_COMPOUND)) {
            quests.put(id, new CompoundTag());
        }
        return quests.getCompound(id);
    }

    private static int[] progress(CompoundTag entry, Quest quest) {
        int[] stored = entry.getIntArray("Progress");
        int[] progress = new int[quest.objectives.size()];
        System.arraycopy(stored, 0, progress, 0, Math.min(stored.length, progress.length));
        return progress;
    }

    private static boolean allDone(Quest quest, int[] progress) {
        for (int i = 0; i < quest.objectives.size(); i++) {
            if (progress[i] < quest.objectives.get(i).required()) {
                return false;
            }
        }
        return true;
    }

    /** How many times the player has completed the quest. */
    public static int completions(ServerPlayer player, String id) {
        return PlayerNpcData.get(player).quests().getCompound(id).getInt("Completions");
    }

    /**
     * Milliseconds until a completed repeatable (or daily) quest can be taken again; 0 when it can (or was never
     * completed), and also 0 for quests that can only be done once.
     */
    public static long cooldownLeft(ServerPlayer player, Quest quest) {
        CompoundTag entry = PlayerNpcData.get(player).quests().getCompound(quest.id);
        long cooldown = quest.cooldownMillis();
        if (entry.getInt("Completions") <= 0 || cooldown <= 0 || QuestState.byId(entry.getString("State")) != QuestState.COMPLETED) {
            return 0L;
        }
        return Math.max(0L, cooldown - (System.currentTimeMillis() - entry.getLong("LastCompleted")));
    }

    /** Says why the quest cannot be taken now, instead of nothing happening. */
    public static void explainCannotStart(ServerPlayer player, Quest quest, @Nullable NpcEntity npc) {
        QuestState state = state(player, quest.id);
        Component message;
        if (state == QuestState.ACTIVE || state == QuestState.READY) {
            message = Lang.msg("quest.already_active", quest.displayTitle());
        } else if (completions(player, quest.id) > 0 && quest.cooldownMillis() < 0) {
            message = Lang.msg("quest.already_done", quest.displayTitle());
        } else if (cooldownLeft(player, quest) > 0) {
            message = Lang.msg("quest.cooldown", quest.displayTitle(), Lang.duration(cooldownLeft(player, quest) / 1000L));
        } else {
            message = Lang.msg("quest.cannot_start", quest.displayTitle());
        }
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.YELLOW));
    }

    public static boolean canStart(ServerPlayer player, Quest quest, @Nullable NpcEntity npc) {
        CompoundTag entry = PlayerNpcData.get(player).quests().getCompound(quest.id);
        QuestState state = QuestState.byId(entry.getString("State"));
        if (state == QuestState.ACTIVE || state == QuestState.READY) {
            return false;
        }
        if (entry.getInt("Completions") > 0) {
            long cooldown = quest.cooldownMillis();
            if (cooldown < 0 || System.currentTimeMillis() - entry.getLong("LastCompleted") < cooldown) {
                return false;
            }
        }
        ActionContext context = npc != null ? ActionContext.of(npc, player) : ActionContext.of(player);
        return Conditions.testAll(quest.conditions, context);
    }

    public static boolean start(ServerPlayer player, Quest quest, @Nullable NpcEntity npc) {
        if (!canStart(player, quest, npc)) {
            return false;
        }
        CompoundTag entry = entry(player, quest.id);
        QuestRewardChoices.invalidate(player, quest.id);
        entry.putString("State", QuestState.ACTIVE.id());
        entry.putIntArray("Progress", new int[quest.objectives.size()]);
        entry.putString("Giver", npc != null ? npc.getName().getString() : "");
        if (npc != null) {
            entry.putUUID("GiverId", npc.getUUID());
        } else {
            entry.remove("GiverId");
        }
        PlayerNpcData data = PlayerNpcData.get(player);
        if (data.trackedQuest().isEmpty()) {
            data.setTrackedQuest(quest.id);
        }
        data.markDirty();
        player.sendSystemMessage(Lang.msg("quest.started", quest.displayTitle()).withStyle(ChatFormatting.GOLD));
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
        sendLog(player);
        refresh(player, quest);
        return true;
    }

    /** Re-checks item objectives and moves the quest between "in progress" and "ready". */
    public static void refresh(ServerPlayer player, Quest quest) {
        CompoundTag entry = PlayerNpcData.get(player).quests().getCompound(quest.id);
        QuestState state = QuestState.byId(entry.getString("State"));
        if (state != QuestState.ACTIVE && state != QuestState.READY) {
            return;
        }
        int[] progress = progress(entry, quest);
        boolean changed = false;
        Map<Item, Integer> reserved = null;
        for (int i = 0; i < quest.objectives.size(); i++) {
            Quest.Objective objective = quest.objectives.get(i);
            if (objective.type == Quest.ObjectiveType.ITEM) {
                if (reserved == null) reserved = new IdentityHashMap<>(2);
                int count = itemProgress(player, objective, reserved);
                changed |= count != progress[i];
                progress[i] = count;
            }
        }
        if (changed) {
            entry.putIntArray("Progress", progress);
            PlayerNpcData.get(player).markDirty();
        }
        boolean done = allDone(quest, progress);
        if (done && state == QuestState.ACTIVE) {
            if (quest.autoComplete) {
                finish(player, quest, null);
                return;
            }
            entry.putString("State", QuestState.READY.id());
            PlayerNpcData.get(player).markDirty();
            String giver = !quest.recipient.isBlank() ? quest.recipient : entry.getString("Giver");
            var message = quest.boardOnly() ? Lang.msg("quest.ready_board",quest.displayTitle())
                    : giver.isEmpty() ? Lang.msg("quest.ready",quest.displayTitle())
                    : Lang.msg("quest.ready_at",quest.displayTitle(),giver);
            player.sendSystemMessage(message.withStyle(ChatFormatting.GREEN));
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
        } else if (!done && state == QuestState.READY) {
            entry.putString("State", QuestState.ACTIVE.id());
            PlayerNpcData.get(player).markDirty();
        }
    }

    /** Hands a ready quest in; false if it is not ready or the items to deliver are missing. */
    public static boolean turnIn(ServerPlayer player, String id, @Nullable NpcEntity npc) {
        Quest quest = QuestManager.get(player.server).quest(id);
        if (quest == null || !canReceive(player, quest, npc)) return false;
        refresh(player, quest);
        if (state(player, id) != QuestState.READY) return false;
        finish(player, quest, npc);
        return true;
    }

    /** The operator command may replace a physical recipient. It never skips objectives or payment. */
    public static boolean turnInFromCommand(CommandSourceStack source, ServerPlayer player, Quest quest) {
        if (source.getServer() != player.server || !source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get())) return false;
        int previous = completions(player, quest.id);
        refresh(player, quest);
        if (completions(player, quest.id) > previous) return true;
        if (state(player, quest.id) != QuestState.READY) return false;
        if (quest.choiceCount > 0) {
            QuestRewardChoices.offerFromCommand(player, quest);
            return true;
        }
        finish(player, quest, null);
        return completions(player, quest.id) > previous;
    }

    static boolean canReceive(ServerPlayer player, Quest q, @Nullable NpcEntity npc) {
        if (q.autoComplete) return true;
        if (q.boardOnly() || npc == null || !npc.isAlive() || player.isSpectator() || !player.isAlive()
                || player.level() != npc.level() || npc.distanceToSqr(player) > 64) return false;
        if (!q.recipient.isBlank()) return q.recipient.trim().equalsIgnoreCase(npc.getName().getString());
        var progress = PlayerNpcData.get(player).quests().getCompound(q.id);
        return progress.hasUUID("GiverId") ? npc.getUUID().equals(progress.getUUID("GiverId"))
                : npc.questLink().quests.contains(q.id);
    }

    public static boolean turnInAtBoard(ServerPlayer player, String id, net.minecraft.core.BlockPos board) {
        Quest quest = QuestManager.get(player.server).quest(id);
        if (quest == null || !quest.boardOnly()
                || !com.ksorgh.yblknpc.role.PortOffice.valid(player, board)) return false;
        refresh(player, quest);
        if (state(player, id) != QuestState.READY) return false;
        if (quest.choiceCount > 0) QuestRewardChoices.offerAtBoard(player, quest, board);
        else finish(player, quest, null);
        return true;
    }

    private static void finish(ServerPlayer player, Quest quest, @Nullable NpcEntity npc) {
        if(quest.choiceCount>0){var progress=entry(player,quest.id);progress.putString("State",QuestState.READY.id());PlayerNpcData.get(player).markDirty();QuestRewardChoices.offer(player,quest,npc);sendLog(player);return;}
        finishWithChoices(player,quest,npc,List.of());
    }

    public static void claimRewardChoices(ServerPlayer player,Quest quest,@Nullable NpcEntity npc,int[] selected){
        if (!canReceive(player, quest, npc)) return;
        grantChoices(player, quest, npc, selected);
    }

    static void grantChoices(ServerPlayer player,Quest quest,@Nullable NpcEntity npc,int[] selected) {
        if(state(player,quest.id)!=QuestState.READY||selected.length!=quest.choiceCount||java.util.Arrays.stream(selected).distinct().count()!=selected.length)return;
        java.util.ArrayList<ItemStack> items=new java.util.ArrayList<>();for(int index:selected){if(index<0||index>=quest.choiceRewards.size())return;items.add(quest.choiceRewards.get(index).copy());}finishWithChoices(player,quest,npc,items);
    }

    private static void finishWithChoices(ServerPlayer player,Quest quest,@Nullable NpcEntity npc,List<ItemStack> selectedRewards){
        if (depth >= MAX_DEPTH) {
            return;
        }
        Map<Item, Integer> reserved = new IdentityHashMap<>(2);
        for (Quest.Objective objective : quest.objectives) {
            if (objective.type == Quest.ObjectiveType.ITEM && objective.consume
                    && itemProgress(player, objective, reserved) < objective.required()) {
                player.sendSystemMessage(Lang.msg("quest.missing_items", objective.item.getHoverName(), objective.required())
                        .withStyle(ChatFormatting.RED));
                return;
            }
        }
        for (Quest.Objective objective : quest.objectives) {
            if (objective.type == Quest.ObjectiveType.ITEM && objective.consume) {
                takeItems(player, objective.item, objective.required());
            }
        }
        PlayerNpcData data = PlayerNpcData.get(player);
        CompoundTag entry = entry(player, quest.id);
        entry.putString("State", QuestState.COMPLETED.id());
        if(npc!=null)com.ksorgh.yblknpc.entity.NpcPersonality.remember(npc,player,com.ksorgh.yblknpc.entity.NpcMemory.Event.QUEST_COMPLETED);
        entry.putInt("Completions", entry.getInt("Completions") + 1);
        entry.putLong("LastCompleted", System.currentTimeMillis());
        entry.remove("Progress");
        if (data.trackedQuest().equals(quest.id)) {
            data.setTrackedQuest("");
        }
        data.markDirty();

        java.util.ArrayList<ItemStack> allRewards=new java.util.ArrayList<>(quest.rewardItems);allRewards.addAll(selectedRewards);
        for (ItemStack reward : allRewards) {
            ItemStack stack = reward.copy();
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        if (quest.rewardXp > 0) {
            player.giveExperiencePoints(quest.rewardXp);
        }
        if (quest.rewardMoney > 0) {
            Currency.give(player, quest.rewardMoney);
        }
        ActionContext context = (npc != null ? ActionContext.of(npc, player) : ActionContext.of(player)).with("quest", quest.id);
        player.sendSystemMessage(Lang.msg("quest.completed", quest.displayTitle()).withStyle(ChatFormatting.GOLD));
        if (!quest.completionText.isBlank()) {
            player.sendSystemMessage(Component.literal(Placeholders.apply(quest.completionText, context)));
        }
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.0F);
        depth++;
        try {
            Actions.runAll(quest.rewardActions, context);
            if (npc != null) {
                ScriptEvents.onQuestComplete(npc, player, quest.id);
            }
            Quest next = quest.next.isEmpty() ? null : QuestManager.get(player.server).quest(quest.next);
            if (next != null) {
                start(player, next, npc);
            }
        } finally {
            depth--;
        }
        sendLog(player);
    }

    public static void abandon(ServerPlayer player, String id) {
        Quest quest = QuestManager.get(player.server).quest(id);
        QuestState state = state(player, id);
        if (state != QuestState.ACTIVE && state != QuestState.READY || quest != null && !quest.abandonable) {
            return;
        }
        PlayerNpcData data = PlayerNpcData.get(player);
        CompoundTag entry = entry(player, id);
        QuestRewardChoices.invalidate(player, id);
        if (entry.getInt("Completions") > 0) {
            entry.putString("State", QuestState.COMPLETED.id());
            entry.remove("Progress");
        } else {
            data.quests().remove(id);
        }
        if (data.trackedQuest().equals(id)) {
            data.setTrackedQuest("");
        }
        data.markDirty();
        player.sendSystemMessage(Lang.msg("quest.abandoned", quest != null ? quest.displayTitle() : id).withStyle(ChatFormatting.GRAY));
        sendLog(player);
    }

    /** Forgets everything about the quest for the player, as if it was never taken. */
    public static void reset(ServerPlayer player, String id) {
        PlayerNpcData data = PlayerNpcData.get(player);
        if (data.quests().contains(id)) {
            QuestRewardChoices.invalidate(player, id);
            data.quests().remove(id);
            if (data.trackedQuest().equals(id)) {
                data.setTrackedQuest("");
            }
            data.markDirty();
            sendLog(player);
        }
    }

    public static void addProgress(ServerPlayer player, String id, int objectiveIndex, int amount) {
        Quest quest = QuestManager.get(player.server).quest(id);
        if (quest == null || objectiveIndex < 0 || objectiveIndex >= quest.objectives.size() || state(player, id) != QuestState.ACTIVE) {
            return;
        }
        Quest.Objective objective = quest.objectives.get(objectiveIndex);
        if (objective.type == Quest.ObjectiveType.ITEM) {
            return;
        }
        CompoundTag entry = entry(player, id);
        int[] progress = progress(entry, quest);
        int before = progress[objectiveIndex];
        progress[objectiveIndex] = Math.max(0, Math.min(objective.required(), before + amount));
        if (progress[objectiveIndex] != before) {
            entry.putIntArray("Progress", progress);
            PlayerNpcData.get(player).markDirty();
            if (progress[objectiveIndex] > before && objective.required() > 1) {
                player.displayClientMessage(Lang.msg("quest.progress", QuestTexts.objective(objective),
                        progress[objectiveIndex], objective.required()), true);
            }
            refresh(player, quest);
        }
    }

    // ---- NPC interaction ---------------------------------------------------------------------------------------

    /** Talk objectives about this NPC are done once the player clicks it. */
    public static void onTalk(ServerPlayer player, NpcEntity npc) {
        String name = npc.getName().getString();
        forEachActive(player, (quest, index, objective) -> {
            if (objective.type == Quest.ObjectiveType.TALK && objective.target.equalsIgnoreCase(name)) {
                addProgress(player, quest.id, index, 1);
            }
        });
    }

    /**
     * Turns in a ready quest of this NPC (one from its "Quests" tab, or one it gave), or offers one from its tab;
     * true if either happened. Quests for which {@code handledElsewhere} is true are left alone: the NPC's dialog
     * offers and takes them itself.
     */
    public static boolean interact(ServerPlayer player, NpcEntity npc, Predicate<String> handledElsewhere) {
        QuestManager manager = QuestManager.get(player.server);
        Set<String> own = new LinkedHashSet<>(npc.questLink().quests);
        CompoundTag quests = PlayerNpcData.get(player).quests();
        for (String id : quests.getAllKeys()) {
            CompoundTag entry = quests.getCompound(id);
            Quest linked = manager.quest(id);
            if (linked != null && !linked.recipient.isBlank() && linked.recipient.equalsIgnoreCase(npc.getName().getString())
                    || entry.hasUUID("GiverId") && entry.getUUID("GiverId").equals(npc.getUUID())) {
                own.add(id);
            }
        }
        for (String id : own) {
            if (!handledElsewhere.test(id) && manager.quest(id) != null && state(player, id) == QuestState.READY
                    && turnIn(player, id, npc)) {
                return true;
            }
        }
        for (String id : npc.questLink().quests) {
            Quest quest = manager.quest(id);
            if (quest != null && !handledElsewhere.test(id) && canStart(player, quest, npc)) {
                CompoundTag offer = new CompoundTag();
                offer.putInt("Npc", npc.getId());
                offer.putString("NpcName", npc.getName().getString());
                offer.put("Quest", quest.clientTag());
                NbtTransfer.sendToPlayer(player, CHANNEL_OFFER, offer);
                return true;
            }
        }
        for (String id : npc.questLink().quests) {
            Quest quest = manager.quest(id);
            if (quest != null && !handledElsewhere.test(id) && state(player, id) == QuestState.ACTIVE) {
                player.displayClientMessage(Lang.msg("quest.in_progress", quest.displayTitle()), true);
                break;
            }
        }
        return false;
    }

    // ---- client sync -------------------------------------------------------------------------------------------

    /** Definitions of the quests the player has; progress itself comes with the player data. */
    public static void sendLog(ServerPlayer player) {
        QuestManager manager = QuestManager.get(player.server);
        ListTag list = new ListTag();
        for (String id : PlayerNpcData.get(player).quests().getAllKeys()) {
            Quest quest = manager.quest(id);
            if (quest != null) {
                list.add(quest.clientTag());
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Quests", list);
        NbtTransfer.sendToPlayer(player, CHANNEL_LOG, tag);
    }

    public static void resendLogs(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendLog(player);
        }
    }

    // ---- progress events ---------------------------------------------------------------------------------------

    private interface ObjectiveVisitor {
        void visit(Quest quest, int index, Quest.Objective objective);
    }

    private static void forEachActive(ServerPlayer player, ObjectiveVisitor visitor) {
        CompoundTag quests = PlayerNpcData.get(player).quests();
        QuestManager manager = QuestManager.get(player.server);
        for (String id : Set.copyOf(quests.getAllKeys())) {
            Quest quest = manager.quest(id);
            if (quest == null || QuestState.byId(quests.getCompound(id).getString("State")) != QuestState.ACTIVE) {
                continue;
            }
            for (int i = 0; i < quest.objectives.size(); i++) {
                visitor.visit(quest, i, quest.objectives.get(i));
            }
        }
    }

    // Cancelled deaths (a script kept the NPC alive) never get here.
    public static void onDeath(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
        String name = victim.getName().getString();
        forEachActive(player, (quest, index, objective) -> {
            if (objective.type == Quest.ObjectiveType.KILL
                    && (objective.target.isEmpty() || type != null && objective.target.equals(type.toString()))
                    && (objective.name.isEmpty() || objective.name.equalsIgnoreCase(name))) {
                addProgress(player, quest.id, index, 1);
            }
        });
    }

    public static void onPlayerTick(ServerPlayer player) {
        if (player.tickCount % 20 != 7) {
            return;
        }
        QuestManager manager = QuestManager.get(player.server);
        CompoundTag quests = PlayerNpcData.get(player).quests();
        String dimension = player.level().dimension().location().toString();
        for (String id : Set.copyOf(quests.getAllKeys())) {
            Quest quest = manager.quest(id);
            QuestState state = QuestState.byId(quests.getCompound(id).getString("State"));
            if (quest == null || state != QuestState.ACTIVE && state != QuestState.READY) {
                continue;
            }
            for (int i = 0; i < quest.objectives.size(); i++) {
                Quest.Objective objective = quest.objectives.get(i);
                if (objective.type == Quest.ObjectiveType.LOCATION && state == QuestState.ACTIVE && dimension.equals(objective.dimension)
                        && player.distanceToSqr(objective.x, objective.y, objective.z) <= objective.radius * objective.radius) {
                    addProgress(player, id, i, 1);
                }
            }
            refresh(player, quest);
        }
    }


    // ---- items -------------------------------------------------------------------------------------------------

    /** An item can satisfy multiple inspection rows, but can only be handed over once. */
    private static int itemProgress(ServerPlayer player, Quest.Objective objective, Map<Item, Integer> reserved) {
        Item key = objective.item.getItem();
        int used = objective.consume ? reserved.getOrDefault(key, 0) : 0;
        int available = Math.max(0, countItems(player, objective.item) - used);
        int matched = Math.min(objective.required(), available);
        if (objective.consume) reserved.put(key, used + matched);
        return matched;
    }

    private static int countItems(ServerPlayer player, ItemStack item) {
        if (item.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (List<ItemStack> list : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack stack : list) {
                if (ItemStack.isSameItem(stack, item)) {
                    count += stack.getCount();
                }
            }
        }
        return count;
    }

    private static void takeItems(ServerPlayer player, ItemStack item, int amount) {
        int remaining = amount;
        for (List<ItemStack> list : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack stack : list) {
                if (remaining > 0 && ItemStack.isSameItem(stack, item)) {
                    int taken = Math.min(remaining, stack.getCount());
                    stack.shrink(taken);
                    remaining -= taken;
                }
            }
        }
        player.getInventory().setChanged();
    }
}
