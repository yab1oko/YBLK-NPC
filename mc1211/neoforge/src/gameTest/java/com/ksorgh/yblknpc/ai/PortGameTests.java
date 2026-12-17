package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.ai.combat.ranged.BowWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.PlayerDataEvents;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.registry.ModAttributes;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.ksorgh.yblknpc.dialog.DialogLayout;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.dialog.DialogPresets;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.platform.StackData;
import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_npc")
@PrefixGameTestTemplate(false)
public final class PortGameTests {
    @GameTest(template="r4")
    public static void legacyItemMigration(GameTestHelper h) {
        var old=new CompoundTag();
        old.putString("id","minecraft:bow");
        old.putByte("Count",(byte)1);
        var props=new CompoundTag();
        props.putInt("Damage",6);
        props.putInt("CustomModelData",12);
        props.putString("NpcId","старый");
        old.put("tag",props);
        var item=StackData.load(old);
        h.assertTrue(item.is(Items.BOW) && item.getDamageValue()==6,"1.20.1 stack damage");
        h.assertTrue(item.has(DataComponents.CUSTOM_MODEL_DATA) &&
                item.get(DataComponents.CUSTOM_MODEL_DATA).value()==12,"model data component");
        h.assertTrue("старый".equals(StackData.data(item).getString("NpcId")),"1.20.1 custom item data");
        StackData.update(item,t->t.putString("NpcId","новый"));
        h.assertTrue(ItemStack.matches(item,StackData.load(StackData.save(item))),"1.21.1 components round trip");
        h.assertTrue(StackData.load(StackData.save(ItemStack.EMPTY)).isEmpty(),"empty item");
        var bundle=new CompoundTag();
        var current=StackData.save(item);
        current.putString("id","missing_gear:new_bow");
        old.putString("id","missing_gear:old_bow");
        bundle.put("Reward",current);
        bundle.put("Legacy",old);
        var warnings=com.ksorgh.yblknpc.data.NpcTransfer.warnings(bundle);
        h.assertTrue(warnings.contains("Item: missing_gear:new_bow") &&
                warnings.contains("Item: missing_gear:old_bow"),"unknown items missing from import warnings");
        h.succeed();
    }

    @GameTest(template="r4")
    public static void styleLibraryAndWorldReload(GameTestHelper h) throws IOException {
        var server=h.getLevel().getServer();
        var folder=Files.createTempDirectory(server.getWorldPath(LevelResource.ROOT),"dialogs");
        var library=new DialogPresets(folder);
        var source=new DialogTree("source","Исходный диалог");
        var target=new DialogTree("port_"+UUID.randomUUID(),"Диалог на пристани");
        target.nodes.put("start",new DialogTree.Node("start"));
        target.start="start";
        target.display=DialogTree.Display.IMAGE;
        target.image="captain.png";
        var view=new DialogLayout.Rect(0,0,800,400);
        var original=new DialogLayout.Rect(10,30,80,40);
        var moved=DialogLayout.drag(original,view,90,35,false,12,12);
        var wider=DialogLayout.drag(moved,view,16,5,true,12,12);
        var resized=DialogLayout.resizeFromStart(wider,view,-3,-5,12,12);
        h.assertTrue(resized.equals(new DialogLayout.Rect(97,60,99,50)),"drag and both resize handles");
        int[] slots={DialogLayout.PANEL,DialogLayout.PORTRAIT,DialogLayout.PARTNER,0,1,7};
        for(var preset:DialogStyle.Preset.values()) {
            source.style.reset(preset);
            for (int slot:slots) source.style.layout.place(slot,resized,view,original.y());
            var expected=source.style.toTag();
            var saved=library.save("Причал",source.style,null);
            source.style.layout.clear();
            var entries=library.list();
            h.assertTrue(entries.size()==1 && entries.getFirst().name().equals("Причал"),"load named preset");
            target.style.load(entries.getFirst().style().toTag());
            h.assertTrue(target.style.toTag().equals(expected),"independent preset "+preset);
            DialogManager.save(server,target);
            DialogManager.reload(server);
            var reloaded=DialogManager.get(server,target.id);
            h.assertTrue(reloaded!=null && reloaded.style.toTag().equals(expected),"world style "+preset);
            h.assertTrue(reloaded.startNode()!=null && reloaded.display==DialogTree.Display.IMAGE &&
                    reloaded.image.equals("captain.png") && reloaded.title.equals(target.title),"target text and portrait");
            for (int slot:slots) {
                var box=reloaded.style.layout.resolve(slot,original,view,12,12);
                h.assertTrue(box.equals(resized),"reloaded position "+slot);
            }
            library.delete(saved);
            DialogManager.delete(server,target.id);
        }
        Files.delete(folder);
        h.succeed();
    }

    @GameTest(template="r4")
    public static void playerProgress(GameTestHelper h) {
        var before=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"ProgressA"));
        var data=PlayerNpcData.get(before);
        data.setMoney(175);
        data.setFlag("joined",true);
        data.setReputation("sailors",70);
        var saved=before.saveWithoutId(new CompoundTag());
        h.assertTrue(saved.getCompound("neoforge:attachments").contains("yblk_npc:player_data"),"missing player attachment");
        var rejoin=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"ProgressB"));
        rejoin.load(saved);
        var after=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"ProgressC"));
        PlayerDataEvents.onClone(new PlayerEvent.Clone(after,rejoin,true));
        var loaded=PlayerNpcData.get(after);
        h.assertTrue(loaded.money()==175 && loaded.hasFlag("joined") && loaded.reputation("sailors",0)==70,
                "player progress lost on load or respawn");
        h.succeed();
    }

    @GameTest(template="r4",timeoutTicks=62)
    public static void bowAndDamageCooldown(GameTestHelper h) {
        for(int x=1;x<10;x++) for(int z=1;z<4;z++) h.setBlock(x,1,z,Blocks.STONE);
        var shooter=h.spawn(ModEntities.NPC.get(),2,2,2);
        var target=h.spawn(ModEntities.NPC.get(),6,2,2);
        shooter.setNoAi(true);
        target.setNoAi(true);
        shooter.getAttribute(ModAttributes.ACCURACY).setBaseValue(1.0);
        shooter.inventorySettings().infiniteAmmo=false;
        var bow=new ItemStack(Items.BOW);
        shooter.setItemInHand(InteractionHand.MAIN_HAND,bow);
        shooter.inventory().setItem(0,new ItemStack(Items.ARROW));
        var weapon=new BowWeapon();
        var state=new RangedState();
        float startHP=target.getHealth();
        for(int tick=1;tick<60;tick++) {
            h.runAtTickTime(tick,()->{
                if(weapon.isUsable(shooter,bow)) weapon.tick(shooter,bow,target,state,true);
                if(target.getHealth()<startHP) {
                    h.assertTrue(!weapon.isUsable(shooter,bow),"bow did not consume arrow");
                    h.assertTrue(target.getArrowCount()==1,"arrow did not embed in NPC");
                    var second=new Arrow(h.getLevel(),shooter,new ItemStack(Items.ARROW),bow);
                    var hp=target.getHealth();
                    boolean hit=target.hurt(target.damageSources().arrow(second,shooter),0.1F);
                    h.assertTrue(!hit && target.getHealth()==hp,"double damage during cooldown");
                    h.assertTrue(second.isRemoved(),"cooldown arrow would bounce off NPC");
                    h.succeed();
                }
            });
        }
    }
}
