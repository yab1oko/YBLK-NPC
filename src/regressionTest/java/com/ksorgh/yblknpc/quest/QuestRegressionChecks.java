package com.ksorgh.yblknpc.quest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class QuestRegressionChecks {
    private QuestRegressionChecks() {}

    public static void commands(GameTestHelper h, ServerPlayer player) throws Exception {
        var quests=QuestManager.get(player.server);
        var q=new Quest("qa_return_command");
        q.setTurnIn(Quest.TurnIn.BOARD);
        q.rewardItems.add(new ItemStack(Items.EMERALD));
        quests.put(q);
        try {
            var dispatcher=player.server.getCommands().getDispatcher();
            var source=player.createCommandSourceStack().withPermission(4);
            var give="npcquest turnin @s "+q.id;
            dispatcher.execute("npcquest start @s "+q.id,source);
            h.assertTrue(QuestService.state(player,q.id)==QuestState.READY,"quest start via command");
            h.assertTrue(!QuestService.turnIn(player,q.id,null),"missing board should block ordinary turn-in");
            h.assertTrue(dispatcher.execute(give,source)==1,"operator turn-in command failed");
            h.assertTrue(QuestService.state(player,q.id)==QuestState.COMPLETED,"operator command ignored");
            h.assertTrue(player.getInventory().countItem(Items.EMERALD)==1,"operator turn-in reward");
            h.assertTrue(dispatcher.execute(give,source)==0,"repeated turn-in reported success");
            h.assertTrue(player.getInventory().countItem(Items.EMERALD)==1,"duplicate reward");

            q.rewardItems.clear();
            q.choiceCount=1;
            q.choiceRewards.add(new ItemStack(Items.DIAMOND));
            QuestService.reset(player,q.id);
            QuestService.start(player,q,null);
            h.assertTrue(!QuestService.turnInFromCommand(source.withPermission(0),player,q),"unprivileged turn-in");
            h.assertTrue(dispatcher.execute(give,source)==1,"operator reward choice");
            var old=choicePacket(player);
            QuestService.reset(player,q.id);
            QuestService.start(player,q,null);
            var choose=QuestRewardChoices.class.getDeclaredMethod("choose",ServerPlayer.class,net.minecraft.nbt.CompoundTag.class);
            choose.setAccessible(true);
            choose.invoke(null,player,old);
            h.assertTrue(player.getInventory().countItem(Items.DIAMOND)==0,"old offer accepted after reset");
            h.assertTrue(dispatcher.execute(give,source)==1,"new operator reward choice");
            var valid=choicePacket(player);
            choose.invoke(null,player,valid);
            choose.invoke(null,player,valid);
            h.assertTrue(player.getInventory().countItem(Items.DIAMOND)==1,"operator choice replay");

        } finally {
            quests.remove(q.id);
        }
        h.succeed();
    }

    private static net.minecraft.nbt.CompoundTag choicePacket(ServerPlayer player) throws Exception {
        var field=QuestRewardChoices.class.getDeclaredField("PENDING");
        field.setAccessible(true);
        var pending=((java.util.Map<?,?>)field.get(null)).get(player.getUUID());
        var token=pending.getClass().getDeclaredMethod("token");
        token.setAccessible(true);
        var packet=new net.minecraft.nbt.CompoundTag();
        packet.putUUID("Token",(java.util.UUID)token.invoke(pending));
        packet.putIntArray("Selected",new int[]{0});
        return packet;
    }

    public static void itemCosts(GameTestHelper h, ServerPlayer player) {
        var quests=QuestManager.get(player.server);
        var q=new Quest("qa_two_item_rows");
        q.autoComplete=true;
        for(int count:new int[]{2,3}) {
            var goal=new Quest.Objective();
            goal.type=Quest.ObjectiveType.ITEM;
            goal.item=new ItemStack(Items.OAK_LOG);
            goal.count=count;
            goal.consume=true;
            q.objectives.add(goal);
        }
        q.rewardItems.add(new ItemStack(Items.EMERALD));
        quests.put(q);
        try {
            player.getInventory().add(new ItemStack(Items.OAK_LOG,3));
            h.assertTrue(QuestService.start(player,q,null),"duplicate item quest did not start");
            h.assertTrue(QuestService.state(player,q.id)==QuestState.ACTIVE,"same stack paid two deliveries");
            h.assertTrue(player.getInventory().countItem(Items.OAK_LOG)==3,"partial charge before ready");
            player.getInventory().offhand.set(0,new ItemStack(Items.OAK_LOG,2));
            QuestService.refresh(player,q);
            h.assertTrue(QuestService.state(player,q.id)==QuestState.COMPLETED,"offhand delivery not counted");
            h.assertTrue(player.getInventory().countItem(Items.OAK_LOG)==0,"incomplete payment");
            h.assertTrue(player.getInventory().countItem(Items.EMERALD)==1,"wrong reward");
        } finally {
            quests.remove(q.id);
        }
        h.succeed();
    }
}
