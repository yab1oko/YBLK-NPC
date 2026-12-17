package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.quest.QuestState;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public final class BoardChecks {
    private static ServerPlayer editor(ServerLevel level) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"BoardTester"),net.minecraft.server.level.ClientInformation.createDefault());
        p.connection=new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),p,net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false));
        p.setGameMode(GameType.CREATIVE);
        return p;
    }

    public static void run(GameTestHelper h) {
        var level=h.getLevel();
        var board=(NoticeBoardBlock)BuiltInRegistries.BLOCK.get(YblkNpc.id("notice_board"));
        var item=(BlockItem)board.asItem();
        var pos=h.absolutePos(new BlockPos(4,20,2));
        var player=editor(level);
        var other=editor(level);
        // The GameTest server can reuse its saved world after a failed run.
        var manager=QuestManager.get(level.getServer());
        var testIds=java.util.List.of("notice_return_board","notice_return_npc","notice_board_choice");
        testIds.forEach(manager::remove);
        long day=level.getDayTime();
        for(Direction face:Direction.Plane.HORIZONTAL) {
            var step=face.getClockWise();
            var paper=pos.above().relative(step);
            var origin=Vec3.atCenterOf(pos.relative(face,3));
            player.moveTo(origin.x,origin.y,origin.z,face.getOpposite().toYRot(),0);
            other.moveTo(origin);
            var hit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
            level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(paper,Blocks.STONE.defaultBlockState(),3);
            var ctx=new BlockPlaceContext(player,InteractionHand.MAIN_HAND,new ItemStack(item),hit);
            h.assertTrue(board.getStateForPlacement(ctx)==null && level.isEmptyBlock(pos),"obstructed placement");
            level.removeBlock(paper,false);
            h.assertTrue(item.place(ctx).consumesAction(),"placement");
            for(int i=0;i<6;i++) {
                var cell=pos.relative(step,i%3-1).above(i/3);
                var state=level.getBlockState(cell);
                h.assertTrue(state.is(board) && state.getValue(NoticeBoardBlock.PART)==i,"orientation "+face);
                h.assertTrue(state.getValue(NoticeBoardBlock.POSTED)==(i>=3),"initial papers");
            }
            player.setGameMode(GameType.SURVIVAL);
            var layout=BoardPaper.LAYOUTS[level.getBlockState(pos).getValue(NoticeBoardBlock.LAYOUT)];
            var slip=layout[5];
            var front=Vec3.atCenterOf(pos).relative(face,3/16d);
            var point=front.relative(step,(slip.x()-24)/16d).add(0,(slip.y()-8)/16d,0);
            var tap=new BlockHitResult(point,face,BlockPos.containing(point),false);
            for(int i=3;i<6;i++) {
                var sheet=layout[i];
                var center=front.relative(step,(sheet.x()-24)/16d).add(0,(sheet.y()-8)/16d,0);
                var actual=BlockPos.containing(center);
                h.assertTrue(NoticeBoardBlock.paperAt(level,level.getBlockState(actual),pos,
                    new BlockHitResult(center,face,actual,false))==5-i,"rotated paper "+i+" "+face);
            }
            for(var variant:BoardPaper.LAYOUTS)for(var sheet:variant) {
                h.assertTrue(sheet.contains(sheet.x(),sheet.y()),"paper center");
                h.assertTrue(!sheet.contains(sheet.x()+sheet.width(),sheet.y()),"outside paper");
                if(sheet.model()==2) {
                    h.assertTrue(!sheet.contains(sheet.x()+sheet.width()*.48,sheet.y()+sheet.height()*.48),
                        "torn corner should expose wood");
                }
            }
            var state=level.getBlockState(paper);
            String id=BoardQuests.posted(level,pos).get(0).id;
            for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            board.useWithoutItem(state,level,paper,player,tap);
            h.assertTrue(level.getBlockState(paper).getValue(NoticeBoardBlock.POSTED),"full inventory lost offer");
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            board.useWithoutItem(state,level,paper,player,tap);
            player.setShiftKeyDown(false);
            var border=new BlockHitResult(front.relative(step,1.45).add(0,1.38,0),face,paper,false);
            board.useWithoutItem(state,level,paper,player,border);
            h.assertTrue(player.getMainHandItem().isEmpty() && level.getBlockState(paper).getValue(NoticeBoardBlock.POSTED),
                "preview or frame took a note");
            board.useWithoutItem(state,level,paper,player,tap);
            var note=player.getMainHandItem();
            h.assertTrue(note.getItem() instanceof QuestNoteItem && com.ksorgh.yblknpc.platform.StackData.data(note).getString("Quest").equals(id),"wrong note");
            h.assertTrue(new net.minecraft.world.item.component.CustomModelData(slip.model()).equals(note.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA)),
                "paper style must survive pickup");
            h.assertTrue(QuestService.state(player,id)==QuestState.ACTIVE,"journal missing");
            h.assertTrue(!level.getBlockState(paper).getValue(NoticeBoardBlock.POSTED)
                && level.getBlockState(pos.above()).getValue(NoticeBoardBlock.POSTED),"wrong paper removed");
            var saved=PortOffice.get(level).save(new CompoundTag());
            var reloaded=PortOffice.load(saved);
            h.assertTrue(reloaded.claimed(level,pos,id),"lost claim on reload");
            var request=new CompoundTag();
            request.putString("Id",id);
            request.putString("Op","accept");
            h.assertTrue(PortOffice.act(other,pos,request).equals("invalid"),"stale menu");
            h.assertTrue(PortOffice.act(other,paper,request).equals("invalid"),"non-anchor accepted");
            var another=BoardQuests.posted(level,pos).get(1);
            request.putString("Id",another.id);
            h.assertTrue(PortOffice.act(other,pos,request).equals("accepted")
                && !level.getBlockState(pos.above()).getValue(NoticeBoardBlock.POSTED),"menu did not update board");
            level.setDayTime(day+24000);
            h.assertTrue(!reloaded.claimed(level,pos,id),"permanent lock after reload");
            NoticeBoardBlock.refresh(level,pos);
            h.assertTrue(level.getBlockState(paper).getValue(NoticeBoardBlock.POSTED),"daily refill");
            level.setDayTime(day);
            level.removeBlock(paper,false);
            for(int i=0;i<6;i++)h.assertTrue(level.isEmptyBlock(pos.relative(step,i%3-1).above(i/3)),"orphaned cell");
            player=editor(level);
            other=editor(level);
        }
        level.setBlock(pos,board.defaultBlockState(),18);
        player.moveTo(Vec3.atCenterOf(pos).add(0,0,2));
        player.setGameMode(GameType.SURVIVAL);
        var npc=(com.ksorgh.yblknpc.entity.NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(YblkNpc.id("npc")).create(level);
        npc.moveTo(player.position());
        npc.setCustomName(net.minecraft.network.chat.Component.literal("Clerk"));
        level.addFreshEntity(npc);
        var onBoard=new Quest("notice_return_board");
        onBoard.setTurnIn(Quest.TurnIn.BOARD);
        manager.put(onBoard);
        h.assertTrue(Quest.load(onBoard.save()).boardOnly(),"board setting lost");
        h.assertTrue(QuestService.start(player,onBoard,npc),"start at NPC");
        h.assertTrue(!QuestService.turnIn(player,onBoard.id,npc) && !QuestService.turnIn(player,onBoard.id,null),"board bypass");
        var req=new CompoundTag();
        req.putString("Id",onBoard.id);req.putString("Op","turn_in");
        h.assertTrue(PortOffice.act(player,pos,req).equals("reward"),"NPC quest return to board");
        var q=new Quest("notice_return_npc");
        q.category="board";
        h.assertTrue(Quest.load(q.save()).boardOnly(),"legacy board default");
        q.setTurnIn(Quest.TurnIn.NPC);
        q.recipient="Clerk";
        q=Quest.load(q.save());
        manager.put(q);
        req.putString("Id",q.id);req.putString("Op","accept");
        h.assertTrue(PortOffice.act(player,pos,req).equals("accepted"),"board to NPC");
        req.putString("Op","turn_in");
        h.assertTrue(PortOffice.act(player,pos,req).equals("wrong_place"),"NPC bypass");
        npc.setCustomName(net.minecraft.network.chat.Component.literal("Somebody else"));
        h.assertTrue(!QuestService.turnIn(player,q.id,npc),"wrong recipient");
        npc.setCustomName(net.minecraft.network.chat.Component.literal("Clerk"));
        h.assertTrue(QuestService.interact(player,npc,id->false) && QuestService.completions(player,q.id)==1,"named NPC claim");
        var choice=new Quest("notice_board_choice");
        choice.setTurnIn(Quest.TurnIn.BOARD);
        choice.choiceCount=1;
        choice.choiceRewards.add(new ItemStack(Items.DIAMOND));
        manager.put(choice);
        h.assertTrue(QuestService.start(player,choice,npc),"start choice quest");
        req.putString("Id",choice.id);
        int before=player.getInventory().countItem(Items.DIAMOND);
        QuestService.claimRewardChoices(player,choice,npc,new int[]{0});
        h.assertTrue(player.getInventory().countItem(Items.DIAMOND)==before,"NPC choice bypass");
        h.assertTrue("choosing".equals(PortOffice.act(player,pos,req)),"board choices");
        try {
            var service=com.ksorgh.yblknpc.quest.QuestRewardChoices.class;
            var field=service.getDeclaredField("PENDING");
            field.setAccessible(true);
            var pending=(java.util.Map<?,?>)field.get(null);
            var offer=pending.get(player.getUUID());
            var accessor=offer.getClass().getDeclaredMethod("token");
            accessor.setAccessible(true);
            var claim=service.getDeclaredMethod("choose",ServerPlayer.class,CompoundTag.class);
            claim.setAccessible(true);
            var packet=new CompoundTag();
            packet.putUUID("Token",(UUID)accessor.invoke(offer));
            packet.putIntArray("Selected",new int[]{0});
            var origin=player.position();
            player.moveTo(origin.add(24,0,0));
            claim.invoke(null,player,packet);
            h.assertTrue(player.getInventory().countItem(Items.DIAMOND)==before,"choice after leaving board");
            player.moveTo(origin);
            h.assertTrue("choosing".equals(PortOffice.act(player,pos,req)),"reopen choices");
            packet.putUUID("Token",(UUID)accessor.invoke(pending.get(player.getUUID())));
            claim.invoke(null,player,packet);
            claim.invoke(null,player,packet);
            h.assertTrue(player.getInventory().countItem(Items.DIAMOND)==before+1,"choice replay");
        } catch (ReflectiveOperationException ex) {throw new AssertionError(ex);}
        var config=new BoardSettings(true,true,1,45,0,0,java.util.Map.of(q.id,100)).save();
        h.assertTrue(!BoardSettings.apply(player,pos,config),"survival cannot edit");
        var builder=editor(level);
        builder.moveTo(Vec3.atCenterOf(pos).add(0,0,-2));
        h.assertTrue(BoardSettings.apply(builder,pos,config),"creative editor");
        var office=PortOffice.get(level);
        h.assertTrue(!BoardSettings.apply(builder,pos,config),"stale save");
        var saved=PortOffice.load(office.save(new CompoundTag()));
        h.assertTrue(saved.settings(pos).equals(office.settings(pos)) && saved.settings(pos).personal()
                && saved.settings(pos.above()).equals(BoardSettings.DEFAULT),"board settings per position");
        var only=BoardQuests.posted(level,pos);
        h.assertTrue(only.size()==1 && only.get(0)==q,"wrong custom rotation");
        var guest=editor(level);
        guest.moveTo(player.position());
        guest.setGameMode(GameType.SURVIVAL);
        req.putString("Id",q.id);req.putString("Op","accept");
        h.assertTrue(PortOffice.act(guest,pos,req).equals("accepted"),"personal offer");
        h.assertTrue(office.claimed(level,pos,office.key(pos,guest,q.id))
                && !office.claimed(level,pos,office.key(pos,player,q.id)), "private claims crossed");
        config=office.settings(pos).save();
        config.putBoolean("Refill",true);
        config.putBoolean("Personal",false);
        h.assertTrue(BoardSettings.apply(builder,pos,config)
                && !office.claimed(level,pos,q.id),"refill and switch to shared");
        builder.moveTo(player.position().add(20,0,0));
        h.assertTrue(!BoardSettings.apply(builder,pos,office.settings(pos).save()),"remote edit");
        System.out.println("BOARD EDITOR manual rotation, persistence, distance, private copies, refill OK");
        System.out.println("BOARD TEST NPC to board, board to named NPC, destination persistence, reward replay and bypass checks OK");
        testIds.forEach(manager::remove);
        npc.discard();
        level.removeBlock(pos,false);
        h.succeed();
    }
}
