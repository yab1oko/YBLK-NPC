package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.ai.combat.ranged.CrossbowWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_npc")
@PrefixGameTestTemplate(false)
public final class R4GameTests {
    @GameTest(template="r4")
    public static void combatReturnToPost(GameTestHelper h) {
        NpcRegressionChecks.combatReturnToPost(h);
    }

    @GameTest(template="r4")
    public static void dialoguePackets(GameTestHelper h) {
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            var line = new com.ksorgh.yblknpc.network.SpeechPacket(1050,
                    net.minecraft.network.chat.Component.literal("Капитан").withStyle(net.minecraft.ChatFormatting.GOLD), 72);
            line.encode(buffer);
            h.assertTrue(line.equals(com.ksorgh.yblknpc.network.SpeechPacket.decode(buffer)), "Styled speech changed");
            NpcRegressionChecks.dialoguePackets(h,buffer);
        } finally {
            buffer.release();
        }
        h.succeed();
    }

    @GameTest(template="r4")
    public static void fixedLookAndReenable(GameTestHelper h) {
        NpcRegressionChecks.fixedLookAndReenable(h);
    }

    @GameTest(template="r4")
    public static void modelEyesAndFlight(GameTestHelper h) {
        NpcRegressionChecks.modelEyesAndFlight(h);
    }

    @GameTest(template="r4")
    public static void pickupFilterAndReload(GameTestHelper h) {
        NpcRegressionChecks.pickupFilterAndReload(h);
    }

    @GameTest(template="r4")
    public static void eatingRestoresHandAndHealth(GameTestHelper h) {
        NpcRegressionChecks.eatingRestoresHandAndHealth(h);
    }

    @GameTest(template="r4",timeoutTicks=320)
    public static void swordPursuit(GameTestHelper h) {
        NpcRegressionChecks.swordAttack(h,Items.WOODEN_SWORD,19);
    }

    @GameTest(template="r4",timeoutTicks=100)
    public static void swordMelee(GameTestHelper h) {
        NpcRegressionChecks.swordAttack(h,Items.IRON_SWORD,2);
    }

    private static net.minecraft.server.level.ServerPlayer questPlayer(GameTestHelper h) {
        return net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"QuestTester"));
    }

    @GameTest(template="r4")
    public static void questCommands(GameTestHelper h) throws Exception {
        com.ksorgh.yblknpc.quest.QuestRegressionChecks.commands(h,questPlayer(h));
    }

    @GameTest(template="r4")
    public static void questItemCosts(GameTestHelper h) {
        com.ksorgh.yblknpc.quest.QuestRegressionChecks.itemCosts(h,questPlayer(h));
    }

    @GameTest(template="r4")
    public static void boardInteractions(GameTestHelper h) {
        com.ksorgh.yblknpc.role.BoardChecks.run(h);
    }

    @GameTest(template="r4")
    public static void potionConsumption(GameTestHelper h) {
        var npc = h.spawn(ModEntities.NPC.get(),2,2,2);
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

    @GameTest(template="r4",timeoutTicks=170)
    public static void recruiterPurchase(GameTestHelper h) {
        for(int x=0;x<12;x++) for(int z=0;z<5;z++) h.setBlock(x,1,z,Blocks.STONE);
        var npc=h.spawn(ModEntities.NPC.get(),4,2,2);
        var template=com.ksorgh.yblknpc.spawn.NpcTemplates.get(h.getLevel().getServer()).add(npc,"R4 guard","R4");
        var role=npc.role().copy();
        role.type=com.ksorgh.yblknpc.role.RoleTypes.RECRUITER;
        role.recruitTab="R4"; role.hirePrice=2; role.recruitCooldown=0; role.recruitOwnerLimit=1;
        npc.setRole(role);
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RecruitQA"));
        p.setPos(npc.position());
        var buy=new net.minecraft.nbt.CompoundTag();
        buy.putInt("Npc",npc.getId()); buy.putString("Template",template.id);
        var wallet=com.ksorgh.yblknpc.data.PlayerNpcData.get(p);
        wallet.setMoney(0);
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.NpcSquads.owned(p).isEmpty(),"unpaid recruit");
        wallet.setMoney(6);
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        var units=com.ksorgh.yblknpc.role.NpcSquads.owned(p);
        h.assertTrue(units.size()==1 && wallet.money()==4,"purchase or ownership failed");
        com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
        h.assertTrue(wallet.money()==4 && com.ksorgh.yblknpc.role.NpcSquads.owned(p).size()==1,"cap bypassed");
        var other=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RecruitQB"));
        other.setPos(npc.position());
        role.recruitFaction="neutral";
        role.recruitReputation=9999;
        npc.setRole(role);
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.NpcSquads.owned(other).isEmpty(),"reputation gate bypassed");
        role.recruitFaction=""; role.recruitDaily=1; role.recruitCooldown=100;
        npc.setRole(role);
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.NpcSquads.owned(other).size()==1,"other player blocked by first player cap");
        com.ksorgh.yblknpc.role.NpcSquads.owned(other).get(0).discard();
        com.ksorgh.yblknpc.data.PlayerNpcData.get(other).setMoney(2);
        com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
        h.assertTrue(com.ksorgh.yblknpc.role.NpcSquads.owned(other).isEmpty(),"cooldown bypassed");
        role.recruitDaily=0; role.recruitCooldown=0; npc.setRole(role);
        com.ksorgh.yblknpc.role.RoleService.tick(units.get(0));
        h.assertTrue(units.get(0).hire()!=null,"companion lost contract on role tick");
        units.get(0).kill();
        h.runAfterDelay(30,()->{
            com.ksorgh.yblknpc.role.Recruiter.buy(p,buy);
            h.assertTrue(wallet.money()==2 && com.ksorgh.yblknpc.role.NpcSquads.owned(p).size()==1,"death did not release slot");
            role.recruitDaily=1; npc.setRole(role);
            h.runAfterDelay(100,()->{
                com.ksorgh.yblknpc.role.Recruiter.buy(other,buy);
                h.assertTrue(com.ksorgh.yblknpc.role.NpcSquads.owned(other).isEmpty(),"daily limit bypassed");
                h.succeed();
            });
        });
    }

    @GameTest(template="r4")
    public static void dirtCorridor(GameTestHelper h) {
        for (int x = 1; x <= 21; x++) h.setBlock(x, 1, 2, Blocks.DIRT_PATH);
        var npc = h.spawn(ModEntities.NPC.get(), 1, 2, 2);
        var start = h.absolutePos(new BlockPos(1, 2, 2));
        npc.setPos(start.getX()+0.5, start.getY()-0.0625, start.getZ()+0.5);
        Vec3 end = npc.position().add(20, 0.0625, 0);
        h.assertTrue(new FlatWalkSegment(npc).allows(end), "20-block dirt path rejected");
        h.setBlock(10, 1, 2, Blocks.AIR);
        h.assertTrue(!new FlatWalkSegment(npc).allows(end), "gap incorrectly accepted");
        h.succeed();
    }

    @GameTest(template="r4", timeoutTicks=500)
    public static void routeWaitModes(GameTestHelper h) {
        for (int x=0;x<23;x++) for(int z=0;z<5;z++) h.setBlock(x,1,z,Blocks.DIRT_PATH);
        var modes=new BehaviorData.PathMode[]{BehaviorData.PathMode.ONCE,BehaviorData.PathMode.LOOP,BehaviorData.PathMode.PING_PONG};
        boolean[] done=new boolean[3];
        for(int i=0;i<modes.length;i++){
            int lane=i+1, slot=i;
            var npc=h.spawn(ModEntities.NPC.get(),1,2,lane);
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

    @GameTest(template="r4", timeoutTicks=450)
    public static void walkTwentyBlocks(GameTestHelper h) {
        walk(h, false);
    }

    @GameTest(template="r4", timeoutTicks=450)
    public static void walkPastCorner(GameTestHelper h) {
        walk(h, true);
    }

    private static void walk(GameTestHelper h, boolean obstacle) {
        for (int x = 0; x < 23; x++)
            for (int z = 0; z < 5; z++) h.setBlock(x, 1, z, Blocks.DIRT_PATH);
        var npc = h.spawn(ModEntities.NPC.get(), 1, 2, 2);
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
    @GameTest(template="r4", timeoutTicks=140)
    public static void twoBolts(GameTestHelper h) {
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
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
}
