package com.ksorgh.yblknpc.ai;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import com.ksorgh.yblknpc.platform.StackData;
import com.ksorgh.yblknpc.ai.combat.ranged.CrossbowWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import com.ksorgh.yblknpc.data.BehaviorData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.ksorgh.yblknpc.fabric.FabricNpcRegistry;
import net.minecraft.world.level.block.Blocks;

public final class FabricRouteTests implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void combatReturnToPost(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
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

    @GameTest(template = EMPTY_STRUCTURE)
    public void fixedLookAndReenable(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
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

    @GameTest(template = EMPTY_STRUCTURE)
    public void modelEyesAndFlight(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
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

    @GameTest(template = EMPTY_STRUCTURE)
    public void pickupFilterAndReload(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
        var settings = npc.inventorySettings().copy();
        settings.pickupItems = true;
        settings.filters.add("minecraft:diamond");
        settings.filterMode = com.ksorgh.yblknpc.data.InventoryData.FilterMode.WHITELIST;
        npc.setInventorySettings(settings);
        var copy = FabricNpcRegistry.NPC.create(h.getLevel());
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void eatingRestoresHandAndHealth(GameTestHelper h) {
        h.setBlock(2, 1, 2, Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
        npc.setHealth(6);
        npc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        npc.inventory().setItem(0, new ItemStack(Items.BREAD));
        h.assertTrue(npc.itemUser().consumeFromInventory(0), "Cannot start eating");
        h.succeedWhen(() -> h.assertTrue(!npc.itemUser().isConsuming() && npc.getMainHandItem().is(Items.IRON_SWORD)
                && npc.inventory().getItem(0).isEmpty() && npc.getHealth() == 11, "Food healing or hand restore failed"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedQuestItemComponents(GameTestHelper helper) {
        // Old quest rewards and paper notes were serialized outside vanilla inventories.
        var old = new net.minecraft.nbt.CompoundTag();
        old.putString("id", "minecraft:paper");
        old.putByte("Count", (byte) 3);
        var custom = new net.minecraft.nbt.CompoundTag();
        custom.putString("Quest", "harbour_task");
        custom.putInt("CustomModelData", 2);
        old.put("tag", custom);
        ItemStack upgraded = StackData.load(old);
        ItemStack restored = StackData.load(StackData.save(upgraded));
        helper.assertTrue(restored.is(Items.PAPER) && restored.getCount() == 3, "Legacy paper count");
        helper.assertTrue("harbour_task".equals(StackData.data(restored).getString("Quest")), "Quest ID lost");
        helper.assertTrue(new net.minecraft.world.item.component.CustomModelData(2).equals(
                restored.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA)), "Paper model lost");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dialoguePacketRoundTrip(GameTestHelper helper) {
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            var line = new com.ksorgh.yblknpc.network.SpeechPacket(1050,
                    net.minecraft.network.chat.Component.literal("Капитан").withStyle(net.minecraft.ChatFormatting.GOLD), 72);
            var voice = new com.ksorgh.yblknpc.network.CustomSoundPacket("file:captain.ogg",
                    net.minecraft.sounds.SoundSource.VOICE, 0.75f, 1, 1050, 0, 3.25, -5, "dialogue", false);
            var gesture = new com.ksorgh.yblknpc.network.AttackAnimationPacket(1050, "test:swing", false, true, 12, 0.5F);
            var data = new byte[com.ksorgh.yblknpc.network.NbtChunkPacket.MAX_CHUNK];
            new java.util.Random(19).nextBytes(data);
            line.encode(buffer);
            voice.encode(buffer);
            gesture.encode(buffer);
            new com.ksorgh.yblknpc.network.NbtChunkPacket("dialog", 7, 0, 2, data).encode(buffer);
            helper.assertTrue(line.equals(com.ksorgh.yblknpc.network.SpeechPacket.decode(buffer)), "Styled speech changed");
            helper.assertTrue(voice.equals(com.ksorgh.yblknpc.network.CustomSoundPacket.decode(buffer)), "Voice changed");
            helper.assertTrue(gesture.equals(com.ksorgh.yblknpc.network.AttackAnimationPacket.decode(buffer)), "Animation changed");
            var decoded = com.ksorgh.yblknpc.network.NbtChunkPacket.decode(buffer);
            helper.assertTrue(decoded.channel().equals("dialog") && decoded.transferId() == 7 && decoded.index() == 0
                    && decoded.total() == 2 && java.util.Arrays.equals(decoded.data(), data) && !buffer.isReadable(), "NBT chunk changed");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(template="yblk_npc:r4")
    public void boardInteractions(GameTestHelper h) {
        com.ksorgh.yblknpc.role.BoardChecks.run(h);
    }

    @GameTest(template = "yblk_npc:r4", timeoutTicks = 320)
    public void swordChase(GameTestHelper h) {
        for (int x=0; x<23; x++) for (int z=0; z<5; z++) h.setBlock(x,1,z,Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC,1,2,2);
        var victim = h.spawn(EntityType.COW,20,2,2);
        victim.setNoAi(true);
        npc.setYRot(-90);
        npc.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.4);
        npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new ItemStack(Items.WOODEN_SWORD));
        npc.setTarget(victim);
        double[] last = {npc.getX()}, peak = {0}, total = {0};
        int[] samples = {0};
        for (int t=1; t<320; t++) h.runAtTickTime(t, () -> {
            double delta = Math.abs(npc.getX() - last[0]);
            last[0] = npc.getX();
            if (npc.getX() - h.absolutePos(new BlockPos(1,2,2)).getX() > 2 && npc.distanceTo(victim) > 5) {
                peak[0] = Math.max(peak[0],delta);
                total[0] += delta;
                samples[0]++;
            }
            if (victim.getHealth() < victim.getMaxHealth()) {
                System.out.println("Sword pursuit: peak=" + peak[0] + " mean=" + total[0]/samples[0] + " samples=" + samples[0]);
                h.assertTrue(samples[0] > 15 && peak[0] < 0.31,"Sword pursuit exceeds normal running pace");
                h.succeed();
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void clearActiveRoute(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC, 1, 2, 1);
        var route = npc.behavior().copy();
        route.movement = BehaviorData.Movement.PATH;
        var destination = npc.blockPosition().east(5);
        route.waypoints.add(new BehaviorData.Waypoint(destination, 0));
        npc.setBehavior(route);

        var goal = new NpcPathGoal(npc);
        var selector = new net.minecraft.world.entity.ai.goal.GoalSelector(h.getLevel()::getProfiler);
        selector.addGoal(1, goal);
        selector.tick();
        h.assertTrue(selector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getGoal() == goal), "Patrol did not start");

        route.waypoints.clear();
        npc.setBehavior(route);
        selector.tickRunningGoals(false);
        h.assertTrue(!goal.canContinueToUse() && npc.getNavigation().isDone(), "Cleared patrol still active");
        selector.tick();
        route.waypoints.add(new BehaviorData.Waypoint(destination, 0));
        npc.setBehavior(route);
        h.assertTrue(goal.canUse(), "Replacement patrol could not start");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void corpseAndRespawn(GameTestHelper h) {
        for(int x=0;x<6;x++) for(int z=0;z<6;z++) h.setBlock(x,1,z,Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC,2,2,2);
        npc.spawnData().corpse=true;
        npc.spawnData().corpseItems=com.ksorgh.yblknpc.data.SpawnData.CorpseItems.CORPSE;
        npc.spawnData().respawnDelay=120;
        npc.spawnData().respawnAt=com.ksorgh.yblknpc.data.SpawnData.RespawnAt.DEATH_POINT;
        npc.drops().dropInventory=true;
        npc.inventory().setItem(0,new ItemStack(Items.AMETHYST_SHARD,5));
        var uuid=npc.getUUID();
        var level=h.getLevel();
        npc.hurt(npc.damageSources().generic(),100);
        var bodies=level.getEntitiesOfClass(com.ksorgh.yblknpc.entity.CorpseEntity.class,npc.getBoundingBox().inflate(2));
        h.assertTrue(bodies.size()==1 && !bodies.get(0).saveWithoutId(new net.minecraft.nbt.CompoundTag()).getList("Items",10).isEmpty(),"Corpse did not retain loot");
        h.runAfterDelay(30,() -> {
            int count=com.ksorgh.yblknpc.spawn.NpcRespawns.respawnNow(level.getServer(),java.util.List.of(uuid));
            h.assertTrue(count==1 && level.getEntity(uuid) instanceof com.ksorgh.yblknpc.entity.NpcEntity restored && restored.isAlive()
                    && restored.respawnsUsed()==1 && restored.inventory().getItem(0).getCount()==5,"NPC respawn snapshot lost");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks=180)
    public void spawnerUsesTemplate(GameTestHelper h) {
        for(int x=0;x<7;x++) for(int z=0;z<7;z++) h.setBlock(x,1,z,Blocks.STONE);
        var npc=h.spawn(FabricNpcRegistry.NPC,1,2,1);
        var template=com.ksorgh.yblknpc.spawn.NpcTemplates.get(h.getLevel().getServer()).add(npc,"QA patrol","QA");
        h.setBlock(3,2,3,com.ksorgh.yblknpc.registry.ModBlockEntities.BLOCK);
        var spawner=(com.ksorgh.yblknpc.spawn.NpcSpawnerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(3,2,3)));
        spawner.template=template.id; spawner.activationRange=0; spawner.radius=2; spawner.maxAlive=1;
        h.succeedWhen(() -> h.assertTrue(spawner.spawned().size()==1 && spawner.getBlockPos().equals(spawner.spawned().get(0).spawner()), "Spawner did not create a linked NPC"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bossPhaseSurvivesReload(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC,2,2,1);
        var combat = npc.combat().copy();
        combat.boss.enabled = true;
        var phase = new com.ksorgh.yblknpc.data.BossData.Phase();
        phase.threshold = 60;
        phase.maxHealth = 100;
        phase.attackDamage = 12;
        combat.boss.phases.add(phase);
        npc.setCombat(combat);
        npc.setHealth(npc.getMaxHealth()*0.5F);
        npc.boss().tick();
        h.assertTrue(npc.boss().phaseCount()==1 && npc.getMaxHealth()==100 && npc.getHealth()==50, "Phase failed to preserve health ratio");
        var copy = FabricNpcRegistry.NPC.create(h.getLevel());
        copy.load(npc.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        copy.boss().tick();
        h.assertTrue(copy.boss().phaseCount()==1 && copy.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==12, "Phase repeated or attributes lost after reload");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void questAndScript(GameTestHelper h) {
        var player = net.fabricmc.fabric.api.entity.FakePlayer.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"QuestQA"));
        var npc = h.spawn(FabricNpcRegistry.NPC,2,2,1);
        player.moveTo(npc.position());
        var quest = new com.ksorgh.yblknpc.quest.Quest("qa_kill");
        var objective = new com.ksorgh.yblknpc.quest.Quest.Objective();
        objective.target = "minecraft:cow";
        quest.objectives.add(objective);
        quest.rewardItems.add(new ItemStack(Items.EMERALD,3));
        com.ksorgh.yblknpc.quest.QuestManager.get(player.server).put(quest);
        h.assertTrue(com.ksorgh.yblknpc.quest.QuestService.start(player,quest,npc),"Quest did not start");
        var cow = h.spawn(EntityType.COW,2,2,3);
        cow.hurt(cow.damageSources().playerAttack(player),100);
        h.assertTrue(com.ksorgh.yblknpc.quest.QuestService.turnIn(player,quest.id,npc),"Kill did not unlock turn-in");
        h.assertTrue(player.getInventory().countItem(Items.EMERALD)==3 && !com.ksorgh.yblknpc.quest.QuestService.turnIn(player,quest.id,npc),"Missing or duplicate quest reward");
        var rule = new com.ksorgh.yblknpc.script.ScriptRule();
        rule.event = com.ksorgh.yblknpc.script.ScriptEventType.INTERACT;
        var action = new net.minecraft.nbt.CompoundTag(); action.putString("Type","give_item");
        com.ksorgh.yblknpc.data.NbtUtil.putItem(action,"Item",new ItemStack(Items.PAPER,2));
        rule.actions.add(action);
        npc.scripts().rules.add(rule);
        npc.interact(player,InteractionHand.MAIN_HAND);
        h.assertTrue(player.getInventory().countItem(Items.PAPER)==2,"Interaction script did not give item");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void killerGetsDrops(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 1);
        var player = net.fabricmc.fabric.api.entity.FakePlayer.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LootQA"));
        var drops = npc.drops();
        drops.dropInventory = true;
        drops.dropEquipment = true;
        drops.giveToKiller = true;
        var entry = new com.ksorgh.yblknpc.data.DropsData.Entry();
        entry.item = new ItemStack(Items.DIAMOND);
        entry.min = 2; entry.max = 2; entry.playerKillOnly = true;
        drops.entries.add(entry);
        npc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        npc.inventory().setItem(0, new ItemStack(Items.APPLE, 3));
        npc.hurt(npc.damageSources().playerAttack(player), 100);
        var inv = player.getInventory();
        h.assertTrue(!npc.isAlive() && inv.countItem(Items.DIAMOND) == 2 && inv.countItem(Items.STICK) == 1
                && inv.countItem(Items.APPLE) == 3, "Missing or duplicate custom, equipped or inventory drops");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bankAndTransport(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 1);
        var player = net.fabricmc.fabric.api.entity.FakePlayer.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ServicesQA"));
        player.setPos(npc.position());
        var wallet = com.ksorgh.yblknpc.data.PlayerNpcData.get(player);
        npc.role().type = com.ksorgh.yblknpc.role.RoleTypes.BANK;
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, com.ksorgh.yblknpc.economy.Currency.stack(7));
        npc.interact(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wallet.money() == 7 && player.getMainHandItem().isEmpty(), "Bank deposit failed");
        player.setShiftKeyDown(false);
        var destination = new com.ksorgh.yblknpc.data.RoleData.Destination();
        destination.x = npc.getX() + 3; destination.y = npc.getY(); destination.z = npc.getZ();
        destination.price = 8;
        npc.role().type = com.ksorgh.yblknpc.role.RoleTypes.TRANSPORTER;
        npc.role().destinations.add(destination);
        var request = new net.minecraft.nbt.CompoundTag();
        request.putInt("Npc", npc.getId()); request.putInt("Index", 0);
        com.ksorgh.yblknpc.role.NpcServices.travel(player, request);
        h.assertTrue(wallet.money() == 7 && player.distanceToSqr(npc) == 0, "Unpaid travel");
        destination.price = 5;
        com.ksorgh.yblknpc.role.NpcServices.travel(player, request);
        h.assertTrue(wallet.money() == 2 && Math.abs(player.getX() - destination.x) < 0.001, "Paid travel failed");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void healer(GameTestHelper h) {
        h.setBlock(2, 1, 1, Blocks.STONE);
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 1);
        npc.role().type = com.ksorgh.yblknpc.role.RoleTypes.HEALER;
        npc.role().healInterval = 1;
        npc.role().healAmount = 4;
        npc.setHealth(7);
        h.succeedWhen(() -> h.assertTrue(npc.getHealth() == 11, "Healer did not restore four health"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void statsPersistenceAndDamage(GameTestHelper helper) {
        var npc = helper.spawn(FabricNpcRegistry.NPC, 2, 2, 1);
        var stats = com.ksorgh.yblknpc.data.StatsData.capture(npc);
        stats.maxHealth = 25000;
        stats.refillHealth = true;
        stats.immovable = true;
        stats.nameVisibility = com.ksorgh.yblknpc.entity.NameVisibility.NEVER;
        stats.resistances.add(new com.ksorgh.yblknpc.data.StatsData.Resistance("minecraft:generic", 0.25F));
        stats.apply(npc);
        helper.assertTrue(npc.getHealth() == 25000 && npc.getMaxHealth() == 25000, "High max health was clipped");
        npc.hurt(npc.damageSources().generic(), 40);
        helper.assertTrue(npc.getHealth() == 24990, "Resistance multiplier failed");
        var save = npc.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var copy = FabricNpcRegistry.NPC.create(helper.getLevel());
        copy.load(save);
        helper.assertTrue(copy.isImmovable() && !copy.shouldShowName() && copy.getNameVisibility() == stats.nameVisibility
                && copy.resistances().size() == 1 && copy.getHealth() == 24990, "Stats changed on reload");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void armedNpcAttacks(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        }
        var npc = helper.spawn(FabricNpcRegistry.NPC, 2, 2, 1);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.COW, 2, 2, 3);
        victim.setNoAi(true);
        npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        float startingHealth = victim.getHealth();
        npc.setTarget(victim);
        helper.succeedWhen(() -> helper.assertTrue(victim.getHealth() < startingHealth, "armed NPC must damage its target"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void checkPathSurface(GameTestHelper helper) {
        for (int x=0; x<=6; x++) helper.setBlock(x,1,2,Blocks.DIRT_PATH);
        var walker=helper.spawn(FabricNpcRegistry.NPC,1,2,2);
        var start=helper.absolutePos(new BlockPos(1,2,2));
        walker.setPos(start.getX()+0.5,start.getY()-0.0625,start.getZ()+0.5);
        var end=walker.position().add(5,0.0625,0);
        helper.assertTrue(new FlatWalkSegment(walker).allows(end),"level path must be traversable");
        helper.setBlock(4,1,2,Blocks.AIR);
        helper.assertTrue(!new FlatWalkSegment(walker).allows(end),"gap must break the shortcut");
        helper.succeed();
    }
    @GameTest(template="yblk_npc:r4", timeoutTicks=500)
    public void routeWaitModes(GameTestHelper h) {
        for (int x=0;x<23;x++) for(int z=0;z<5;z++) h.setBlock(x,1,z,Blocks.DIRT_PATH);
        var modes=new BehaviorData.PathMode[]{BehaviorData.PathMode.ONCE,BehaviorData.PathMode.LOOP,BehaviorData.PathMode.PING_PONG};
        boolean[] done=new boolean[3];
        for(int i=0;i<modes.length;i++){
            int lane=i+1, slot=i;
            var npc=h.spawn(FabricNpcRegistry.NPC,1,2,lane);
            var start=h.absolutePos(new BlockPos(1,2,lane));
            npc.behavior().movement=BehaviorData.Movement.PATH;
            npc.behavior().pathMode=modes[i];
            npc.behavior().waypoints.add(new BehaviorData.Waypoint(start.east(4),0));
            npc.behavior().waypoints.add(new BehaviorData.Waypoint(start.east(8),12));
            npc.behavior().waypoints.add(new BehaviorData.Waypoint(start.east(12),0));
            long[] waitStart={-1}; boolean[] waited={false};
            for(int t=1;t<490;t++) h.runAtTickTime(t,()->{
                if(done[slot]) return;
                var state=npc.pathState();
                if(state.index==1 && state.waitLeft>=0 && waitStart[0]<0) waitStart[0]=h.getLevel().getGameTime();
                if(!waited[0] && state.index==2) {
                    long held=h.getLevel().getGameTime()-waitStart[0];
                    h.assertTrue(waitStart[0]>=0 && held==12,"wrong wait "+held+" for "+modes[slot]);
                    waited[0]=true;
                }
                if(waited[0] && (state.finished || state.index!=(2))) done[slot]=true;
                if(done[0] && done[1] && done[2]) h.succeed();
            });
        }
    }

    @GameTest(template="yblk_npc:r4", timeoutTicks=450)
    public void walkTwentyBlocks(GameTestHelper h) {
        walk(h, false);
    }

    @GameTest(template="yblk_npc:r4", timeoutTicks=450)
    public void walkPastCorner(GameTestHelper h) {
        walk(h, true);
    }

    private static void walk(GameTestHelper h, boolean obstacle) {
        for (int x = 0; x < 23; x++)
            for (int z = 0; z < 5; z++) h.setBlock(x, 1, z, Blocks.DIRT_PATH);
        var npc = h.spawn(FabricNpcRegistry.NPC, 1, 2, 2);
        var start = h.absolutePos(new BlockPos(1, 2, 2));
        npc.setPos(start.getX()+0.5, start.getY()-0.0625, start.getZ()+0.5);
        if (obstacle) {
            for (int y = 2; y <= 4; y++) {
                h.setBlock(11, y, 2, Blocks.STONE);
                h.setBlock(11, y, 3, Blocks.STONE);
            }
        }
        npc.behavior().movement = BehaviorData.Movement.PATH;
        npc.behavior().pathMode = BehaviorData.PathMode.ONCE;
        npc.behavior().waypoints.add(new BehaviorData.Waypoint(start.east(20), 0));
        var speeds = new java.util.ArrayList<Double>();
        double[] prev = {npc.getX(), npc.getZ()};
        int[] firstAttempts = {-1};
        for (int tick = 1; tick < 445; tick++) {
            h.runAtTickTime(tick, () -> {
                double progress = npc.getX() - start.getX() - 0.5;
                double speed = Math.hypot(npc.getX()-prev[0], npc.getZ()-prev[1]);
                prev[0] = npc.getX();
                prev[1] = npc.getZ();
                if (progress >= 2 && progress <= 17) {
                    if (firstAttempts[0] < 0) firstAttempts[0] = npc.pathRequests().attempts();
                    speeds.add(speed);
                    if (obstacle && speed < 0.05 && speeds.size()%5 == 0) {
                        var nav = npc.getNavigation().getPath();
                        System.out.println("R4 corner x="+progress+" z="+(npc.getZ()-start.getZ())+" speed="+speed+
                                " collision="+npc.horizontalCollision+" node="+(nav==null?-1:nav.getNextNodeIndex()));
                    }
                    if (!obstacle) h.assertTrue(npc.pathRequests().attempts() == firstAttempts[0], "mid-route repath");
                }
                if (npc.pathState().finished) {
                    h.assertTrue(progress > 18 && !speeds.isEmpty(), "missed endpoint");
                    var sorted = speeds.stream().sorted().toList();
                    double cruise = sorted.get(sorted.size()/2);
                    int slow = 0, longest = 0;
                    for (double v : speeds) {
                        slow = v < 0.4 * cruise ? slow+1 : 0;
                        longest = Math.max(longest,slow);
                    }
                    System.out.println("R4 route obstacle="+obstacle+" cruise="+cruise+" min="+sorted.get(0)+" slowTicks="+longest+" attemptsSinceEntry="+(npc.pathRequests().attempts()-firstAttempts[0]));
                    h.assertTrue(cruise > 0 && (obstacle || longest <= 2), "mid-route pause");
                    h.succeed();
                }
            });
        }
    }
    @GameTest(template="yblk_npc:r4")
    public void potionConsumption(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC,2,2,2);
        var inventory = npc.inventory();
        inventory.setItem(0,new ItemStack(Items.POTION,1));
        var user = npc.itemUser();
        for (boolean unlimited : new boolean[]{false,true}) {
            npc.inventorySettings().unlimitedPotions=unlimited;
            npc.rangedState().nextShot=npc.level().getGameTime()+5;
            h.assertTrue(!user.consumeFromInventory(0),"potion bypassed attack delay");
            npc.rangedState().nextShot=0;
            int before=inventory.getItem(0).getCount();
            h.assertTrue(user.consumeFromInventory(0),"ready potion refused");
            h.assertTrue(inventory.getItem(0).getCount()==before-(unlimited?0:1),"incorrect potion cost");
            npc.stopUsingItem();
            user.tick();
            h.assertTrue(inventory.getItem(0).getCount()==1,"interruption duplicated or lost a potion");
        }
        h.succeed();
    }

    @GameTest(template="yblk_npc:r4", timeoutTicks=140)
    public void twoBolts(GameTestHelper h) {
        var npc = h.spawn(FabricNpcRegistry.NPC, 2, 2, 2);
        var target = h.spawn(EntityType.IRON_GOLEM, 9, 2, 2);
        npc.setNoAi(true);
        target.setNoAi(true);
        npc.setTarget(target);
        npc.inventorySettings().infiniteAmmo = false;
        var bow = new ItemStack(Items.CROSSBOW);
        npc.setItemInHand(InteractionHand.MAIN_HAND, bow);
        npc.inventory().setItem(0, new ItemStack(Items.ARROW, 2));
        var weapon = new CrossbowWeapon();
        var state = new RangedState();
        int[] shots = {0};
        long[] lastShot = {-1};
        for (int tick = 1; tick < 135; tick++) {
            h.runAtTickTime(tick, () -> {
                long previous = state.nextShot;
                if (weapon.isUsable(npc, bow)) weapon.tick(npc, bow, target, state, true);
                if (state.nextShot > previous) {
                    h.assertTrue(!h.getLevel().getEntitiesOfClass(AbstractArrow.class, npc.getBoundingBox().inflate(3),
                            arrow -> arrow.getOwner() == npc).isEmpty(), "shot without a projectile");
                    if (lastShot[0] >= 0) {
                        long spacing = npc.level().getGameTime()-lastShot[0];
                        h.assertTrue(spacing >= npc.combat().rangedCooldown, "shot cooldown bypassed");
                        System.out.println("R4 crossbow spacing="+spacing+" ammo="+npc.inventory().getItem(0).getCount());
                    }
                    lastShot[0] = npc.level().getGameTime();
                    if (++shots[0] == 2) {
                        h.assertTrue(!weapon.isUsable(npc, bow), "empty crossbow still usable");
                        h.succeed();
                    }
                }
            });
        }
    }
    @GameTest(template="yblk_npc:r4",timeoutTicks=170)
    public void recruiterPurchase(GameTestHelper h) {
        for(int x=0;x<12;x++) for(int z=0;z<5;z++) h.setBlock(x,1,z,Blocks.STONE);
        var npc=h.spawn(FabricNpcRegistry.NPC,4,2,2);
        var template=com.ksorgh.yblknpc.spawn.NpcTemplates.get(h.getLevel().getServer()).add(npc,"R4 guard","R4");
        var role=npc.role().copy();
        role.type=com.ksorgh.yblknpc.role.RoleTypes.RECRUITER;
        role.recruitTab="R4"; role.hirePrice=2; role.recruitCooldown=0; role.recruitOwnerLimit=1;
        npc.setRole(role);
        var p=net.fabricmc.fabric.api.entity.FakePlayer.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RecruitQA"));
        p.setPos(npc.position());
        var buy=new net.minecraft.nbt.CompoundTag();
        buy.putInt("Npc",npc.getId()); buy.putString("Template",template.id);
        var wallet=com.ksorgh.yblknpc.data.PlayerNpcData.get(p);
        wallet.setMoney(0);
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.SquadFormation.owned(p).isEmpty(),"unpaid recruit");
        wallet.setMoney(6);
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        var units=com.ksorgh.yblknpc.role.SquadFormation.owned(p);
        h.assertTrue(units.size()==1 && wallet.money()==4,"purchase or ownership failed");
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        h.assertTrue(wallet.money()==4 && com.ksorgh.yblknpc.role.SquadFormation.owned(p).size()==1,"cap bypassed");
        var other=net.fabricmc.fabric.api.entity.FakePlayer.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RecruitQB"));
        other.setPos(npc.position());
        role.recruitFaction="neutral";
        role.recruitReputation=9999;
        npc.setRole(role);
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.SquadFormation.owned(other).isEmpty(),"reputation gate bypassed");
        role.recruitFaction=""; role.recruitDaily=1; role.recruitCooldown=100;
        npc.setRole(role);
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.SquadFormation.owned(other).size()==1,"other player blocked by first player cap");
        com.ksorgh.yblknpc.role.SquadFormation.owned(other).get(0).discard();
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.SquadFormation.owned(other).isEmpty(),"cooldown bypassed");
        role.recruitDaily=0; role.recruitCooldown=0; npc.setRole(role);
        h.assertTrue(units.get(0).hire()!=null,"companion lost contract on role tick");
        units.get(0).kill();
        h.runAfterDelay(30,()->{
            com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
            h.assertTrue(wallet.money()==2 && com.ksorgh.yblknpc.role.SquadFormation.owned(p).size()==1,"death did not release slot");
            role.recruitDaily=1; npc.setRole(role);
            h.runAfterDelay(100,()->{
                com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
                h.assertTrue(com.ksorgh.yblknpc.role.SquadFormation.owned(other).isEmpty(),"daily limit bypassed");
                h.succeed();
            });
        });
    }

}
