package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.trade.TradeService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-owned tier rewards. Potion ownership is transient; short leases also expire after a server restart. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ReputationBonuses {
    private static final int EFFECT_TICKS = 45;
    private static final Map<ServerPlayer, Map<MobEffect, MobEffectInstance>> OWNED = new WeakHashMap<>();
    private static MobEffectInstance applying;

    private ReputationBonuses() {}

    public static ReputationRules.Bonus current(ServerPlayer player, String id) {
        FactionManager manager = FactionManager.get(player.server);
        return manager.getOrNeutral(id).bonus(Reputation.tier(player, id));
    }

    public static void refresh(ServerPlayer player) {
        updateEffects(player);
        TradeService.refreshReputation(player);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            updateEffects(player);
        }
    }

    /** The next refresh must preserve independently applied potions, beacons and other mods' effects. */
    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getEffectInstance() == applying) return;
        var owned = OWNED.get(player);
        if (owned != null) owned.remove(event.getEffectInstance().getEffect());
    }

    private static void updateEffects(ServerPlayer player) {
        Map<MobEffect, Integer> wanted = new HashMap<>();
        FactionManager manager = FactionManager.get(player.server);
        for (Faction faction : manager.all()) {
            if (!faction.hasEffects()) continue;
            var bonus = faction.bonus(Reputation.tier(player, faction.id()));
            if (!bonus.effect) continue;
            var id = ResourceLocation.tryParse(bonus.effectId);
            var effect = id == null ? null : ForgeRegistries.MOB_EFFECTS.getValue(id);
            if (effect != null && !effect.isInstantenous()) wanted.merge(effect, bonus.amplifier, Math::max);
        }
        var owned = OWNED.get(player);
        if (owned == null && wanted.isEmpty()) return;
        if (owned == null) {
            owned = new HashMap<>();
            OWNED.put(player, owned);
        }
        for (var it = owned.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            MobEffectInstance instance = entry.getValue();
            if (instance != player.getEffect(entry.getKey())) {
                it.remove();
            } else if (!wanted.containsKey(entry.getKey()) || wanted.get(entry.getKey()) != instance.getAmplifier()) {
                it.remove();
                player.removeEffect(entry.getKey());
            }
        }
        for (var entry : wanted.entrySet()) {
            MobEffect effect = entry.getKey();
            var active = player.getEffect(effect);
            if (active != null && (active != owned.get(effect) || active.getDuration() > 25)) continue;
            MobEffectInstance next = new MobEffectInstance(effect, EFFECT_TICKS, entry.getValue(), true, false, true);
            var previous = applying;
            applying = next;
            try {
                if (player.addEffect(next)) owned.put(effect, player.getEffect(effect));
            } finally {
                applying = previous;
            }
        }
        if (owned.isEmpty()) OWNED.remove(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void defendPlayer(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()
                || event.getAmount() <= 0 || !(event.getSource().getEntity() instanceof Mob attacker)) return;
        var manager = FactionManager.get(player.server);
        if (manager.all().stream().noneMatch(Faction::hasGuardBonus)) return;
        for (NpcEntity npc : player.level().getEntitiesOfClass(NpcEntity.class, player.getBoundingBox().inflate(64))) {
            if (!npc.combat().enabled || npc.behavior().aiDisabled || npc.getTarget() != null || npc == attacker
                    || !(RoleService.guards(npc) ? npc.role().guardPlayers : npc.combat().defendAllies)) continue;
            Faction faction = manager.getOrNeutral(npc.factionId());
            var tier = Reputation.tier(player, faction.id());
            var bonus = faction.bonus(tier);
            if (bonus.guard && !faction.isHostileTo(tier) && npc.distanceToSqr(player) <= bonus.guardRadius * bonus.guardRadius
                    && npc.canAttack(attacker) && !NpcTargeting.isAlly(npc, attacker) && npc.getSensing().hasLineOfSight(attacker)) {
                npc.setTarget(attacker);
            }
        }
    }
}
