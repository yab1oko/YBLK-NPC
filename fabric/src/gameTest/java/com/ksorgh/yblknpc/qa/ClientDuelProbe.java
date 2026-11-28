package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.client.model.ClientModels;
import com.ksorgh.yblknpc.client.model.ModelAnimationPlayer;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;

final class ClientDuelProbe {
    private static int serial;
    private static List<Float> first;
    private static boolean moved, damaged;

    private static boolean swordDamage, swordAnimation;
    static boolean swordObserved(Minecraft client, int attacker, int enemy) {
        if (!(client.level.getEntity(attacker) instanceof NpcEntity npc)) return false;
        if (client.level.getEntity(enemy) instanceof LivingEntity victim && victim.getHealth() < victim.getMaxHealth()) swordDamage = true;
        try {
            var layers = com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge.class.getDeclaredField("ANIMATORS");
            layers.setAccessible(true);
            swordAnimation |= ((java.util.Map<?,?>)layers.get(null)).containsKey(npc);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        return swordDamage && swordAnimation;
    }
    static boolean observed(Minecraft client, int npcId, int victimId) {
        if (!(client.level.getEntity(npcId) instanceof NpcEntity npc)) return false;
        if (client.level.getEntity(victimId) instanceof LivingEntity victim && victim.getHealth() < victim.getMaxHealth()) damaged = true;
        var pack = ClientModels.pack(npc.appearance().importedModel);
        if (pack == null) return false;
        var selection = ModelAnimationPlayer.select(npc, pack.model(), 0);
        if (selection.state() == ModelAnimationData.State.ATTACK && "animation.test.attack".equals(selection.name())) {
            var positions = GeckoModelProbe.frame(npc, pack);
            if (serial != selection.serial()) {
                serial = selection.serial();
                first = positions;
            } else if (first != null && !positions.isEmpty() && !first.equals(positions)) moved = true;
        }
        if (!moved || !damaged) return false;
        System.out.println("PASS: tracked NPC dealt damage and animated GeckoLib mesh on client during synchronized attack");
        return true;
    }
}
