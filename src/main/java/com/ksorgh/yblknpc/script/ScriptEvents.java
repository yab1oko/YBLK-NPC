package com.ksorgh.yblknpc.script;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.data.ScriptData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.script.api.ScriptApiImpl;

import java.util.List;

/** Entry points through which game events reach NPC scripts. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ScriptEvents {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Scripts may trigger events of their own (a command that hurts the NPC…); nesting stops here. */
    private static final int MAX_DEPTH = 8;
    private static int depth;

    private ScriptEvents() {
    }

    /** Runs the NPC's script for an event; true if the script cancelled the game's default reaction. */
    public static boolean fire(ScriptEventType type, ActionContext context) {
        NpcEntity npc = context.npc();
        if (npc == null || depth >= MAX_DEPTH) {
            return false;
        }
        ScriptData script = npc.scripts();
        if (script.rules.isEmpty() && script.source.isEmpty()) {
            return false;
        }
        depth++;
        try {
            ScriptBackends.get(script.backend).handle(ScriptApiImpl.environment(context, type), script, npc.scriptRuntime());
        } catch (RuntimeException e) {
            LOGGER.warn("Script of NPC {} failed on {}", npc.getName().getString(), type.id(), e);
        } finally {
            depth--;
        }
        return context.isCancelled();
    }

    public static boolean onInteract(NpcEntity npc, ServerPlayer player) {
        return fire(ScriptEventType.INTERACT, ActionContext.of(npc, player));
    }

    /** Called once a second; runs the timer rules whose interval has come round. */
    public static void tick(NpcEntity npc) {
        List<ScriptRule> rules = npc.scripts().rules;
        int seconds = npc.tickCount / 20;
        for (int i = 0; i < rules.size(); i++) {
            ScriptRule rule = rules.get(i);
            if (rule.enabled && rule.event == ScriptEventType.TIMER && seconds % rule.interval == 0) {
                Player nearest = npc.level().getNearestPlayer(npc, 32.0);
                ServerPlayer player = nearest instanceof ServerPlayer serverPlayer && !serverPlayer.isSpectator() ? serverPlayer : null;
                fire(ScriptEventType.TIMER, ActionContext.of(npc, player).with("rule", i));
            }
        }
    }

    public static void onTrade(NpcEntity npc, ServerPlayer player, int offerIndex) {
        fire(ScriptEventType.TRADE, ActionContext.of(npc, player).with("offer", offerIndex + 1));
    }

    public static void onDialogOption(NpcEntity npc, ServerPlayer player, String dialog, String node, int option) {
        fire(ScriptEventType.DIALOG_OPTION, ActionContext.of(npc, player)
                .with("dialog", dialog).with("node", node).with("option", option + 1));
    }

    public static void onQuestComplete(NpcEntity npc, ServerPlayer player, String quest) {
        fire(ScriptEventType.QUEST_COMPLETE, ActionContext.of(npc, player).with("quest", quest));
    }

    @Nullable
    private static ServerPlayer player(@Nullable Object entity) {
        return entity instanceof ServerPlayer player ? player : null;
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof NpcEntity npc && !npc.level().isClientSide) {
            ActionContext context = ActionContext.of(npc, player(event.getSource().getEntity()))
                    .with("damage", Math.round(event.getAmount() * 10.0F) / 10.0F)
                    .with("source", event.getSource().getMsgId());
            if (fire(ScriptEventType.DAMAGED, context)) {
                event.setCanceled(true);
            }
        }
    }

    // Runs before reputation and loot handlers, so a cancelled death changes nothing else.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) {
            return;
        }
        if (victim instanceof NpcEntity npc) {
            ActionContext context = ActionContext.of(npc, player(event.getSource().getEntity()))
                    .with("source", event.getSource().getMsgId());
            if (fire(ScriptEventType.DEATH, context)) {
                event.setCanceled(true);
                npc.setHealth(1.0F);
                return;
            }
        }
        if (event.getSource().getEntity() instanceof NpcEntity killer) {
            fire(ScriptEventType.KILL, ActionContext.of(killer, player(victim))
                    .with("victim", victim.getName().getString())
                    .with("victim_type", String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(victim.getType()))));
        }
    }
}
