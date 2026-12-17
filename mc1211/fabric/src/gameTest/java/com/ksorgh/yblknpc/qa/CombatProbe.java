package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.compat.bettercombat.BcAttackSelection;
import com.ksorgh.yblknpc.compat.bettercombat.BcTargetFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class CombatProbe {
    static void spawnDuel(net.minecraft.server.level.ServerPlayer player) {
        var level = player.serverLevel();
        var npc = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(level);
        var target = EntityType.COW.create(level);
        if (npc == null || target == null) throw new AssertionError("Missing duel entity");
        var pos = player.position().add(0, 4, 3);
        npc.moveTo(pos.x, pos.y, pos.z, 0, 0);
        target.moveTo(pos.x, pos.y, pos.z + 1.5, 0, 0);
        npc.setNoGravity(true);
        target.setNoGravity(true);
        target.setNoAi(true);
        target.setInvulnerable(false);
        var appearance = npc.appearance().copy();
        appearance.model = com.ksorgh.yblknpc.data.AppearanceData.Model.IMPORTED;
        appearance.importedModel = "bb_test";
        npc.setAppearance(appearance);
        npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        npc.combat().attackSpeed = 0.45F;
        level.addFreshEntity(npc);
        level.addFreshEntity(target);
        var ids = new net.minecraft.nbt.CompoundTag();
        var swordsman = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(level);
        var opponent = EntityType.COW.create(level);
        swordsman.moveTo(pos.x + 6, pos.y, pos.z, 0, 0);
        opponent.moveTo(pos.x + 6, pos.y, pos.z + 1.2, 0, 0);
        swordsman.setNoGravity(true);
        opponent.setNoGravity(true);
        opponent.setNoAi(true);
        swordsman.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        level.addFreshEntity(swordsman);
        level.addFreshEntity(opponent);
        swordsman.setTarget(opponent);
        ids.putInt("Sword", swordsman.getId());
        ids.putInt("Opponent", opponent.getId());
        ids.putInt("Npc", npc.getId());
        ids.putInt("Victim", target.getId());
        com.ksorgh.yblknpc.network.NbtTransfer.sendToPlayer(player, "qa_duel", ids);
        npc.setTarget(target);
    }

    static void check(ServerLevel level, Vec3 origin) {
        var attacker = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(level);
        var target = EntityType.VILLAGER.create(level);
        if (attacker == null || target == null) throw new AssertionError("Missing combat fixtures");
        attacker.setPos(origin.x, level.getMaxBuildHeight() - 8, origin.z);
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        attacker.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD));
        var first = BcAttackSelection.currentAttack(attacker, 0);
        var second = BcAttackSelection.currentAttack(attacker, 1);
        if (first == null || second == null || first.isOffHand() || !second.isOffHand()) {
            throw new AssertionError("Better Combat did not alternate sword hands");
        }
        double range = first.attributes().attackRange();
        target.setPos(attacker.position().add(0, 0, 1));
        if (!BcTargetFinder.findTargets(attacker, target, first.attack(), range, 0, 0, e -> false).contains(target)) {
            throw new AssertionError("Sword missed nearby target, range=" + range + " target=" + target.getBoundingBox() + " eye=" + attacker.getEyePosition() + " attackable=" + target.isAttackable() + " angle=" + first.attack().angle());
        }
        target.setPos(attacker.position().add(0, 0, range + 3));
        if (BcTargetFinder.findTargets(attacker, target, first.attack(), range, 0, 0, e -> false).contains(target)) {
            throw new AssertionError("Sword hit beyond reach");
        }
        System.out.println("PASS: Better Combat hand selection and melee hitboxes");
    }
}
