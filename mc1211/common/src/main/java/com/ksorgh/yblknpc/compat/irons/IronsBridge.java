package com.ksorgh.yblknpc.compat.irons;

import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.EventPriority;

public final class IronsBridge {
    public static com.ksorgh.yblknpc.entity.NpcEntity create(net.minecraft.world.entity.EntityType<? extends com.ksorgh.yblknpc.entity.NpcEntity> type,net.minecraft.world.level.Level level){return new SpellcastingNpc(type,level);}
    public static void attributes(net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder builder){SpellcastingNpc.attributes(builder);}
    public static void addGoal(com.ksorgh.yblknpc.entity.NpcEntity npc){if(npc instanceof SpellcastingNpc caster&&npc.magic().enabled)npc.goals().addGoal(com.ksorgh.yblknpc.ai.NpcGoals.PRIORITY_COMBAT,new NpcSpellGoal(caster));}
    public static void init(){NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,IronsBridge::alliedDamage);}
    public static io.redspace.ironsspellbooks.api.spells.AbstractSpell spell(String text){var id=net.minecraft.resources.ResourceLocation.tryParse(text);return id==null?io.redspace.ironsspellbooks.api.registry.SpellRegistry.none():io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(id);}
    public static java.util.List<String> missingSpells(net.minecraft.nbt.CompoundTag tag){var data=new com.ksorgh.yblknpc.data.MagicConfigData();data.load(tag);return data.spells.stream().filter(s->spell(s.id)==io.redspace.ironsspellbooks.api.registry.SpellRegistry.none()).map(s->"Spell: "+s.id).toList();}
    private static void alliedDamage(LivingIncomingDamageEvent event){if(event.getSource().getEntity() instanceof SpellcastingNpc npc&&npc.magic().avoidAllies&&event.getEntity()!=npc&&(NpcTargeting.isAlly(npc,event.getEntity())||event.getEntity() instanceof net.minecraft.server.level.ServerPlayer&&com.ksorgh.yblknpc.ai.combat.NpcCombatRoles.canHeal(npc,event.getEntity())))event.setCanceled(true);}
}
