package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.data.CombatRoleData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import java.util.UUID;

public final class NpcCombatRoles {
    private static final UUID ARMOR=UUID.fromString("73a6c894-7bea-4e88-bd50-fbc2a40c9257");
    private NpcCombatRoles(){ }
    public static void configure(NpcEntity npc){
        configure(npc,true);
    }
    public static void restore(NpcEntity npc){configure(npc,false);}
    private static void configure(NpcEntity npc,boolean switching){
        var data=npc.combat().role;var armor=npc.getAttribute(Attributes.ARMOR);if(armor!=null){armor.removeModifier(ARMOR);if(data.kind!=CombatRoleData.Kind.NONE&&data.armorBonus>0)armor.addTransientModifier(new AttributeModifier(ARMOR,"YBLK combat role armor",data.armorBonus,AttributeModifier.Operation.ADDITION));}
        if(data.kind==CombatRoleData.Kind.TANK&&data.shield&&npc.getOffhandItem().isEmpty())npc.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        if(switching&&data.kind==CombatRoleData.Kind.RANGED&&com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons.find(npc.getMainHandItem())==null)replaceWeapon(npc,Items.BOW);
        if(switching&&(data.kind==CombatRoleData.Kind.TANK||data.kind==CombatRoleData.Kind.MELEE)&&com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons.find(npc.getMainHandItem())!=null)replaceWeapon(npc,Items.IRON_SWORD);
        if(npc.getMainHandItem().isEmpty())switch(data.kind){case TANK,MELEE->npc.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));case RANGED->npc.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));case MAGE->npc.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BLAZE_ROD));default->{}}
    }
    private static void replaceWeapon(NpcEntity npc,Item item){var previous=npc.getMainHandItem();if(!previous.isEmpty()){var rest=npc.inventory().add(previous.copy());if(!rest.isEmpty()&&!npc.level().isClientSide)npc.spawnAtLocation(rest);}npc.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));}
    public static boolean canHeal(NpcEntity npc,LivingEntity target){if(target==npc)return true;if(NpcTargeting.isAlly(npc,target))return true;return target instanceof ServerPlayer player&&!player.isSpectator()&&!FactionManager.get(player.server).getOrNeutral(npc.factionId()).isHostileTo(Reputation.tier(player,npc.factionId()));}
}
