package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.network.AttackAnimationPacket;
import com.ksorgh.yblknpc.network.CustomSoundPacket;
import com.ksorgh.yblknpc.network.NbtChunkPacket;
import com.ksorgh.yblknpc.network.NpcActionPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

final class NpcRegressionChecks {
    private NpcRegressionChecks() {}

    static void combatReturnToPost(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        var enemy = h.spawn(EntityType.COW, 2, 2, 3);
        enemy.setNoAi(true);
        var post = npc.blockPosition().west();
        var settings = npc.behavior().copy();
        settings.movement = BehaviorData.Movement.STAND;
        settings.home = post;
        npc.setBehavior(settings);
        npc.combat().returnToPost = true;
        npc.setTarget(enemy);
        npc.setTarget(null);
        h.assertTrue(post.equals(npc.behavior().home), "Combat changed the assigned post");
        npc.combat().returnToPost = false;
        npc.setTarget(enemy);
        npc.setTarget(null);
        h.assertTrue(npc.blockPosition().equals(npc.behavior().home), "NPC ignored stay after combat");
        h.assertTrue(!npc.canResumeRoutineMovement(), "NPC reversed immediately after losing its target");
        h.runAtTickTime(10, () -> {
            h.assertTrue(npc.canResumeRoutineMovement(), "NPC remained in combat after losing its target");
            h.succeed();
        });
    }

    static void dialoguePackets(GameTestHelper h, FriendlyByteBuf buffer) {
        var voice = new CustomSoundPacket("file:captain.ogg",
                net.minecraft.sounds.SoundSource.VOICE, 0.75f, 1, 1050, 0, 3.25, -5, "dialogue", false);
        var gesture = new AttackAnimationPacket(1050, "test:swing", false, true, 12, 0.5F);
        var command = new NpcActionPacket(1050, "editor");
        command.data().putString("Name", "Капитан");
        var data = new byte[NbtChunkPacket.MAX_CHUNK];
        new java.util.Random(19).nextBytes(data);
        voice.encode(buffer);
        gesture.encode(buffer);
        command.encode(buffer);
        new NbtChunkPacket("dialog", 7, 0, 2, data).encode(buffer);
        h.assertTrue(voice.equals(CustomSoundPacket.decode(buffer)), "Voice changed");
        h.assertTrue(gesture.equals(AttackAnimationPacket.decode(buffer)), "Animation changed");
        h.assertTrue(command.equals(NpcActionPacket.decode(buffer)), "Editor command changed");
        var decoded = NbtChunkPacket.decode(buffer);
        h.assertTrue(decoded.channel().equals("dialog") && decoded.transferId() == 7 && decoded.index() == 0
                && decoded.total() == 2 && java.util.Arrays.equals(decoded.data(), data) && !buffer.isReadable(), "NBT chunk changed");
    }

    static void fixedLookAndReenable(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        var behavior = npc.behavior().copy();
        behavior.aiDisabled = true;
        behavior.lookYaw = -72;
        behavior.lookPitch = 31;
        npc.setBehavior(behavior);
        h.runAtTickTime(5, () -> {
            h.assertTrue(npc.goals().getAvailableGoals().isEmpty(), "AI off retained goals");
            h.assertTrue(Math.abs(npc.getYHeadRot() + 72) < .01 && Math.abs(npc.getXRot() - 31) < .01,
                    "Fixed gaze changed");
            behavior.aiDisabled = false;
            behavior.lookAtPlayers = false;
            npc.setBehavior(behavior);
            h.assertTrue(!npc.goals().getAvailableGoals().isEmpty(), "AI did not resume");
            h.assertTrue(npc.goals().getAvailableGoals().stream().noneMatch(g ->
                    g.getGoal() instanceof net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
                    || g.getGoal() instanceof com.ksorgh.yblknpc.dialog.DialogLookGoal), "Look toggle ignored");
            behavior.lookAtPlayers = true;
            npc.setBehavior(behavior);
            h.assertTrue(npc.goals().getAvailableGoals().stream().anyMatch(g ->
                    g.getGoal() instanceof com.ksorgh.yblknpc.dialog.DialogLookGoal), "Dialog gaze missing");
            h.succeed();
        });
    }

    static void modelEyesAndFlight(GameTestHelper h) {
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        var look = npc.appearance().copy();
        look.mob.enabled = true;
        look.mob.height = 1.6f;
        look.mob.eyeHeight = .65f;
        look.scale = 1.5f;
        look.mob.flying = true;
        npc.setAppearance(look);
        h.assertTrue(Math.abs(npc.getEyeHeight() - .975f) < .001, "Model ignored custom eye height");
        float hp = npc.getHealth();
        npc.causeFallDamage(9, 1, npc.damageSources().fall());
        h.assertTrue(npc.getHealth() == hp, "Flying NPC took fall damage");
        h.succeed();
    }

    static void pickupFilterAndReload(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        var settings = npc.inventorySettings().copy();
        settings.pickupItems = true;
        settings.filters.add("minecraft:diamond");
        settings.filterMode = com.ksorgh.yblknpc.data.InventoryData.FilterMode.WHITELIST;
        npc.setInventorySettings(settings);
        var copy = ModEntities.NPC.get().create(h.getLevel());
        copy.load(npc.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        h.assertTrue(copy.canPickUpLoot() && copy.wantsToPickUp(new ItemStack(Items.DIAMOND))
                && !copy.wantsToPickUp(new ItemStack(Items.IRON_SWORD)), "Pickup filter lost on reload");
        var gem = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), npc.getX(), npc.getY(), npc.getZ(),
                new ItemStack(Items.DIAMOND, 3));
        gem.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        gem.setNoPickUpDelay();
        h.getLevel().addFreshEntity(gem);
        h.succeedWhen(() -> h.assertTrue(gem.isRemoved() && npc.inventory().countItem(Items.DIAMOND) == 3,
                "Picked up items missing or duplicated"));
    }

    static void eatingRestoresHandAndHealth(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        npc.setHealth(6);
        npc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        npc.inventory().setItem(0, new ItemStack(Items.BREAD));
        h.assertTrue(npc.itemUser().consumeFromInventory(0), "Cannot start eating");
        h.succeedWhen(() -> h.assertTrue(!npc.itemUser().isConsuming() && npc.getMainHandItem().is(Items.IRON_SWORD)
                && npc.inventory().getItem(0).isEmpty() && npc.getHealth() == 11, "Food healing or hand restore failed"));
    }

    static void swordAttack(GameTestHelper h,net.minecraft.world.item.Item sword,int distance) {
        for(int x=0;x<distance+4;x++) for(int z=0;z<5;z++) h.setBlock(x,1,z,Blocks.STONE);
        var attacker=h.spawn(ModEntities.NPC.get(),1,2,2);
        var target=h.spawn(net.minecraft.world.entity.EntityType.COW,distance+1,2,2);
        target.setNoAi(true);
        attacker.setYRot(-90);
        attacker.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(sword));
        if(Boolean.getBoolean("yblk_npc.testBetterCombat")) {
            h.assertTrue(CompatHooks.betterCombat(attacker),"Better Combat sword attacks were not loaded");
            h.assertTrue(CompatHooks.betterCombatRange(attacker)>=2.5,"sword lost its vanilla reach");
        }
        float hp=target.getHealth();
        attacker.setTarget(target);
        h.succeedWhen(()->h.assertTrue(target.getHealth()<hp,"sword missed at "+distance+" blocks"));
    }
}
