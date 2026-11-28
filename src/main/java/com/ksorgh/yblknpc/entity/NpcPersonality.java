package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.action.*;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.trade.TradeService;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class NpcPersonality {
    private static final Map<NpcEntity,Map<UUID,Long>> GREETINGS=new WeakHashMap<>(),WARNINGS=new WeakHashMap<>();
    private NpcPersonality(){ }
    public static void init(){
        Conditions.register(ConditionType.of("npc_memory",List.of(Param.text("Event","hit"),Param.integer("Within",0)),(cfg,ctx)->ctx.npc()!=null&&ctx.player()!=null&&ctx.npc().behavior().personality.memory&&NpcMemory.Event.parse(cfg.getString("Event"))!=null&&ctx.npc().memory().recalls(ctx.player().getUUID(),NpcMemory.Event.parse(cfg.getString("Event")),ctx.level().getGameTime(),Math.max(0,cfg.getLong("Within")))));
        Conditions.register(ConditionType.of("npc_relation",List.of(Param.of("Compare",Param.Kind.COMPARE),Param.number("Value",0)),(cfg,ctx)->ctx.npc()!=null&&ctx.player()!=null&&Compare.byId(cfg.getString("Compare")).test(relation(ctx.npc(),ctx.player()),cfg.getDouble("Value"))));
        Actions.register(ActionType.of("remember",List.of(Param.text("Event","helped")),(cfg,ctx)->{var event=NpcMemory.Event.parse(cfg.getString("Event"));if(ctx.npc()!=null&&ctx.player()!=null&&event!=null)remember(ctx.npc(),ctx.player(),event);}));
        Actions.register(ActionType.of("gift_npc",List.of(Param.of("Item",Param.Kind.ITEM)),(cfg,ctx)->{if(ctx.npc()!=null&&ctx.player()!=null)gift(ctx.player(),ctx.npc(),NbtUtil.getItem(cfg,"Item"));}));
    }
    public static double relation(NpcEntity npc,ServerPlayer player){return npc.behavior().personality.memory?npc.memory().relation(player.getUUID(),npc.level().getGameTime(),npc.behavior().personality.fadeDays):0;}
    public static void remember(NpcEntity npc,ServerPlayer player,NpcMemory.Event event){if(npc.behavior().personality.memory)npc.memory().remember(player.getUUID(),event,npc.level().getGameTime());}
    public static boolean gift(ServerPlayer player,NpcEntity npc,ItemStack gift){
        if(gift.isEmpty())return false;
        int available=0;for(var list:List.of(player.getInventory().items,player.getInventory().offhand))for(var slot:list)if(ItemStack.isSameItemSameTags(slot,gift))available+=slot.getCount();
        if(available<gift.getCount())return false;
        int capacity=0;for(int i=0;i<npc.inventory().activeSize();i++){var slot=npc.inventory().getItem(i);if(slot.isEmpty())capacity+=gift.getMaxStackSize();else if(ItemStack.isSameItemSameTags(slot,gift))capacity+=Math.max(0,gift.getMaxStackSize()-slot.getCount());}
        if(capacity<gift.getCount())return false;
        int remaining=gift.getCount();for(var list:List.of(player.getInventory().items,player.getInventory().offhand))for(var slot:list)if(remaining>0&&ItemStack.isSameItemSameTags(slot,gift)){int take=Math.min(remaining,slot.getCount());slot.shrink(take);remaining-=take;}
        player.getInventory().setChanged();npc.inventory().add(gift.copy());remember(npc,player,NpcMemory.Event.GIFTED);return true;
    }
    public static void greet(NpcEntity npc,ServerPlayer player){
        var settings=npc.behavior().personality;if(!settings.memory||!cooldown(GREETINGS,npc,player,200))return;
        double score=relation(npc,player);String line=score>=5?settings.friendlyGreeting:score<=-5?settings.hostileGreeting:settings.neutralGreeting;
        if(!line.isBlank())NpcSpeech.say(npc,Component.literal(Placeholders.apply(line,ActionContext.of(npc,player))));
        else if(score>=5||score<=-5)NpcSpeech.say(npc,Lang.gui(score>=5?"memory.greeting.friendly":"memory.greeting.hostile",player.getName()));
    }
    private static boolean cooldown(Map<NpcEntity,Map<UUID,Long>> table,NpcEntity npc,ServerPlayer player,int ticks){var map=table.computeIfAbsent(npc,n->new HashMap<>());long now=npc.level().getGameTime();var before=map.get(player.getUUID());if(before!=null&&now-before<ticks)return false;if(map.size()>=64)map.clear();map.put(player.getUUID(),now);return true;}
    @SubscribeEvent public static void damage(LivingDamageEvent event){
        if(event.getEntity().level().isClientSide||event.getAmount()<=0||!(event.getSource().getEntity() instanceof ServerPlayer player))return;
        var victim=event.getEntity();if(victim instanceof NpcEntity npc)remember(npc,player,NpcMemory.Event.HIT);
        for(var npc:victim.level().getEntitiesOfClass(NpcEntity.class,victim.getBoundingBox().inflate(32,12,32)))if(npc.getTarget()==victim&&!NpcTargeting.isAlly(npc,victim))remember(npc,player,NpcMemory.Event.HELPED);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity().level().isClientSide||!(event.getSource().getEntity() instanceof ServerPlayer player))return;
        var victim=event.getEntity();for(var npc:victim.level().getEntitiesOfClass(NpcEntity.class,victim.getBoundingBox().inflate(64,16,64)))if(npc!=victim&&NpcTargeting.isAlly(npc,victim))remember(npc,player,NpcMemory.Event.KILLED_ALLY);
    }
    /** Environmental checks are throttled to once per second, with at most one block placement. */
    public static void tick(NpcEntity npc){
        if(npc.behavior().aiDisabled||npc.getTarget()!=null)return;var settings=npc.behavior().personality;
        if(settings.warnWeapons){
            var nearest=npc.level().getNearestPlayer(npc,12);if(nearest instanceof ServerPlayer player&&!player.isSpectator()&&npc.getSensing().hasLineOfSight(player)){
                var item=player.getMainHandItem().getItem();boolean drawn=item instanceof SwordItem||item instanceof AxeItem||item instanceof BowItem||item instanceof CrossbowItem||item instanceof TridentItem||com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons.find(player.getMainHandItem())!=null;
                if(drawn&&cooldown(WARNINGS,npc,player,600))NpcSpeech.say(npc,settings.weaponWarning.isBlank()?Lang.gui("memory.weapon_warning",player.getName()):Component.literal(Placeholders.apply(settings.weaponWarning,ActionContext.of(npc,player))));
            }
        }
        if(settings.nightTorches&&npc.tickCount%80==0&&npc.level().isNight()&&npc.behavior().home!=null&&npc.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(npc.behavior().home))<=64
                &&net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(npc.level(),npc)){
            int slot=npc.inventory().find(stack->stack.is(Items.TORCH));if(slot<0)return;var home=npc.behavior().home;
            for(var pos:BlockPos.betweenClosed(home.offset(-3,0,-3),home.offset(3,1,3)))if(npc.level().isLoaded(pos)&&npc.level().getBlockState(pos).isAir()&&npc.level().getBrightness(LightLayer.BLOCK,pos)<8&&Blocks.TORCH.defaultBlockState().canSurvive(npc.level(),pos)){
                if(npc.level().setBlock(pos,Blocks.TORCH.defaultBlockState(),3)){npc.inventory().removeItem(slot,1);npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);}break;
            }
        }
    }
}
