package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.network.NbtTransfer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import com.ksorgh.yblknpc.data.PlayerNpcData;

public final class TransferProbe {
    static CompoundTag payload() {
        byte[] bytes = new byte[90000];
        new java.util.Random(42).nextBytes(bytes);
        var result = new CompoundTag();
        result.putByteArray("Payload", bytes);
        return result;
    }
    public static void server() {
        NbtTransfer.registerServer("qa_talk", (player, tag) -> {
            var tree = new com.ksorgh.yblknpc.dialog.DialogTree("qa_conversation", "QA");
            var first = new com.ksorgh.yblknpc.dialog.DialogTree.Node("first");
            first.text.base = "First line";
            var reply = new com.ksorgh.yblknpc.dialog.DialogTree.Option();
            reply.text.base = "Continue";
            reply.next = "second";
            first.options.add(reply);
            var second = new com.ksorgh.yblknpc.dialog.DialogTree.Node("second");
            second.text.base = "Second line";
            tree.start = first.id;
            tree.nodes.put(first.id, first);
            tree.nodes.put(second.id, second);
            com.ksorgh.yblknpc.dialog.DialogManager.save(player.server,tree);
            var speaker = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(player.level());
            speaker.setPos(player.position().add(0,0,1));
            speaker.setNoAi(true);
            speaker.dialog().entries.add(new com.ksorgh.yblknpc.data.DialogLinkData.Entry(tree.id, ""));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            player.serverLevel().addFreshEntity(speaker);
            speaker.interact(player,net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        NbtTransfer.registerServer("qa_open_editor", (player, tag) -> {
            var npc = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(player.level());
            npc.setPos(player.position().add(1,0,0));
            npc.setNoAi(true);
            player.serverLevel().addFreshEntity(npc);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var wand = com.ksorgh.yblknpc.registry.ModItems.NPC_WAND.get();
            var stack = wand.getDefaultInstance();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack);
            wand.interactLivingEntity(stack,player,npc,net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        NbtTransfer.registerServer("qa_open_trade", (player, tag) -> {
            var level = player.serverLevel();
            var trader = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(level);
            trader.setPos(player.position().add(1, 0, 0));
            trader.setNoAi(true);
            var offer = new com.ksorgh.yblknpc.data.TradeData.Offer();
            offer.result = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD);
            offer.price = 3;
            offer.maxUses = 1;
            trader.trades().offers.add(offer);
            level.addFreshEntity(trader);
            player.getInventory().clearContent();
            trader.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        NbtTransfer.registerServer("qa_roundtrip", (player,tag) -> {
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat")) {
                CombatProbe.check(player.serverLevel(), player.position());
                CombatProbe.spawnDuel(player);
            }
            if (!payload().equals(tag)) throw new AssertionError("Corrupt upload");
            PlayerNpcData data = PlayerNpcData.get(player);
            data.setReputation("qa", 37);
            data.setMoney(512);
            var bank = new ListTag();
            bank.add(StringTag.valueOf("server-only"));
            data.setBank("qa", bank);
            CompoundTag save = player.saveWithoutId(new CompoundTag());
            var stored = save.getCompound("fabric:attachments").getCompound("yblk_npc:player_data");
            if (!stored.equals(data.save())) throw new AssertionError("Player attachment missing from save");
            if (data.clientTag().contains("Banks")) throw new AssertionError("Bank included in network data");
            NbtTransfer.sendToPlayer(player,"qa_roundtrip",tag);
        });
    }
}
