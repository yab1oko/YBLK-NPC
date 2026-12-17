package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-owned tier rewards. Potion ownership is transient; short leases also expire after a server restart. */
public final class ReputationBonuses {
    private static final int EFFECT_TICKS = 45;
    private static final Map<ServerPlayer, Map<net.minecraft.core.Holder<MobEffect>, MobEffectInstance>> OWNED = new WeakHashMap<>();
    private static MobEffectInstance applying;

    private ReputationBonuses() {}

    public static ReputationRules.Bonus current(ServerPlayer player, String id) {
        FactionManager manager = FactionManager.get(player.server);
        return manager.getOrNeutral(id).bonus(Reputation.tier(player, id));
    }

    private static java.util.function.Consumer<ServerPlayer> onRefresh = player -> {};
    public static void onRefresh(java.util.function.Consumer<ServerPlayer> listener) { onRefresh = listener; }

    public static void refresh(ServerPlayer player) {
        updateEffects(player);
        onRefresh.accept(player);
    }

    public static void effectAdded(ServerPlayer player, MobEffectInstance effect) {
        if (effect == applying) return;
        var owned = OWNED.get(player);
        if (owned != null) owned.remove(effect.getEffect());
    }

    public static void updateEffects(ServerPlayer player) {
        Map<net.minecraft.core.Holder<MobEffect>, Integer> wanted = new HashMap<>();
        FactionManager manager = FactionManager.get(player.server);
        for (Faction faction : manager.all()) {
            if (!faction.hasEffects()) continue;
            var bonus = faction.bonus(Reputation.tier(player, faction.id()));
            if (!bonus.effect) continue;
            var id = ResourceLocation.tryParse(bonus.effectId);
            var effect = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(id).orElse(null);
            if (effect != null && !effect.value().isInstantenous()) wanted.merge(effect, bonus.amplifier, Math::max);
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
            net.minecraft.core.Holder<MobEffect> effect = entry.getKey();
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

    public static void defendPlayer(ServerPlayer player, Mob attacker) {
        if (player.isSpectator() || player.isCreative()) return;
        var manager = FactionManager.get(player.server);
        if (manager.all().stream().noneMatch(Faction::hasGuardBonus)) return;
        for (NpcEntity npc : player.level().getEntitiesOfClass(NpcEntity.class, player.getBoundingBox().inflate(64))) {
            if (!npc.combat().enabled || npc.behavior().aiDisabled || npc.getTarget() != null || npc == attacker
                    || !((npc.role().type == com.ksorgh.yblknpc.role.RoleTypes.GUARD || npc.hire() != null && npc.hire().order == com.ksorgh.yblknpc.role.HireState.Order.GUARD) ? npc.role().guardPlayers : npc.combat().defendAllies)) continue;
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
