package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.trade.TradeService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Disposable dedicated Forge server: runServer -Pqa -PqaFactionR3 -PserverDir=<isolated game>. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ReputationR3Checks {
    private static final List<String> checks = new ArrayList<>();

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("yblk_npc.qaFactionR3")) return;
        var server = event.getServer();
        server.execute(() -> {
            try {
                verify(server);
                checks.add("ALL CHECKS PASSED");
            } catch (Throwable failure) {
                failure.printStackTrace();
                checks.add("FAIL " + failure);
            } finally {
                try { Files.write(Path.of("reputation-r3.txt"), checks); }
                catch (Exception e) { throw new IllegalStateException(e); }
                server.halt(false);
            }
        });
    }

    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        checks.add("PASS " + name);
    }

    private static NpcEntity npc(ServerLevel level, BlockPos pos, String faction) {
        NpcEntity npc = ModEntities.NPC.get().create(level);
        npc.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
        npc.setTransient(true);
        npc.spawnData().respawn = false;
        var membership = new FactionData();
        membership.faction = faction;
        npc.setFactionData(membership);
        level.addFreshEntity(npc);
        return npc;
    }

    private static void command(ServerPlayer player, String text) {
        var source = player.createCommandSourceStack().withPermission(4);
        int result = player.server.getCommands().performPrefixedCommand(source, text);
        check(text, result == 1);
    }

    private static void verify(MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos base = level.getSharedSpawnPos().atY(180);
        for (var p : BlockPos.betweenClosed(base.offset(-5,-1,-5), base.offset(12,-1,10)))
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        var manager = FactionManager.get(server);
        var players = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("cafe0000-cafe-4000-babe-cafe00000000"), "FactionQA"));
        players.moveTo(base.getX()+.5, base.getY(), base.getZ()+.5);
        players.setHealth(20);
        var f = manager.create("R3 guild", 0x3344cc);
        var ally = manager.create("R3 ally", 0x62a735);
        var enemy = manager.create("R3 rival", 0xac392d);
        manager.setRelation(f.id(), ally.id(), Relation.ALLY);
        manager.setRelation(f.id(), enemy.id(), Relation.ENEMY);
        var original = manager.rules().kills;
        check("global standard kill amounts", original.equals(new ReputationRules.Kills(-25,-12,12)));
        var inherited = npc(level, base.east(2), f.id());
        inherited.hurt(inherited.damageSources().playerAttack(players),10000);
        check("actual NPC death: inherited own/allies/enemies", Reputation.get(players,f.id())==-25 && Reputation.get(players,ally.id())==-12 && Reputation.get(players,enemy.id())==12);

        var rules = manager.rules().save(); rules.put("KillTable", new ReputationRules.Kills(-16,-4,7).save());
        manager.rules().load(rules);
        check("inherited world-table edit",f.kills(manager.rules()).equals(new ReputationRules.Kills(-16,-4,7)));
        CompoundTag edit = f.save();
        edit.put("KillTable", new ReputationRules.Kills(0,-9,18).save());
        edit.putIntArray("Thresholds",new int[]{-8,-2,3,9});
        edit.putString("HostileTier","neutral"); edit.putString("PeacefulTier","neutral");
        var honored = new ReputationRules.Bonus();
        honored.pricing=true; honored.discount=50; honored.guard=true; honored.guardRadius=12;
        honored.effect=true; honored.effectId="minecraft:speed"; honored.amplifier=1;
        var hated = new ReputationRules.Bonus();
        hated.pricing=true; hated.discount=-50; hated.denyTrade=true;
        var bonuses = new CompoundTag(); bonuses.put("honored",honored.save());bonuses.put("hated",hated.save());edit.put("TierBonuses",bonuses);
        manager.update(f.id(),edit);
        var assigned = EntityType.HUSK.create(level); assigned.moveTo(base.getX()+3.5,base.getY(),base.getZ()+.5,0,0);
        assigned.setNoAi(true); level.addFreshEntity(assigned);
        manager.mobs().types.put("minecraft:husk",f.id());manager.mobs().clearCache();
        assigned.hurt(assigned.damageSources().playerAttack(players),10000);
        check("assigned vanilla death uses table even when own delta is zero", Reputation.get(players,f.id())==-25 && Reputation.get(players,ally.id())==-21 && Reputation.get(players,enemy.id())==30);

        var oldNpc = new FactionData(); var legacy = new CompoundTag();
        legacy.putString("Faction",f.id()); legacy.putInt("KillReputation",-11);legacy.putBoolean("AffectRelated",false);
        oldNpc.load(legacy);
        var individual = npc(level,base.east(4),f.id()); individual.setFactionData(oldNpc); individual.hurt(individual.damageSources().playerAttack(players),10000);
        check("legacy explicit NPC kill amount and unrelated-faction veto",Reputation.get(players,f.id())==-36 && Reputation.get(players,ally.id())==-21);
        var oldFaction = new CompoundTag(); oldFaction.putString("Id","legacy"); oldFaction.putInt("EntityKillReputation",-7);oldFaction.putBoolean("EntityKillAffectRelated",true);
        check("legacy assigned kill migration",Faction.load(oldFaction).kills(manager.rules()).equals(new ReputationRules.Kills(-7,-3,3)));
        check("missing bonuses are disabled",!ally.bonus(ReputationTier.HONORED).guard && !ally.bonus(ReputationTier.HONORED).effect && !ally.bonus(ReputationTier.HONORED).pricing && !ally.bonus(ReputationTier.HONORED).denyTrade);

        var merchant = npc(level,base.east(2),f.id());
        var c=merchant.combat().copy();c.enabled=true;c.defendAllies=true;c.attackHostilePlayers=true;merchant.setCombat(c);
        TradeData trades = new TradeData(); TradeData.Offer offer = new TradeData.Offer();
        offer.price=7;offer.costA=new ItemStack(Items.IRON_INGOT,5);offer.result=new ItemStack(Items.APPLE,1);trades.offers.add(offer);merchant.setTrades(trades);
        command(players,"npcrep set @s "+f.id()+" -8");
        check("custom boundary and hostile target",Reputation.tier(players,f.id())==ReputationTier.HATED && NpcTargeting.isEnemy(merchant,players));
        c.attackHostilePlayers=false;merchant.setCombat(c);
        check("NPC hostile-player veto",!NpcTargeting.isEnemy(merchant,players));
        check("trade access denies hated tier independently of hostility",TradeService.refusal(players,merchant)!=null);
        var listed=TradeService.offersTag(players,merchant).getList("Offers",10).getCompound(0);
        check("rounded positive markup in listing",listed.getLong("Price")==11 && listed.getInt("QuotedA")==8);
        c.attackHostilePlayers=true;merchant.setCombat(c);
        command(players,"npcrep set @s "+f.id()+" 0");
        check("peaceful cutoff wins overlapping hostile boundary",Reputation.tier(players,f.id())==ReputationTier.NEUTRAL && !NpcTargeting.isEnemy(merchant,players));
        command(players,"npcrep set @s "+f.id()+" 9");
        check("effect granted immediately at configured tier",players.getEffect(MobEffects.MOVEMENT_SPEED)!=null && players.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier()==1);
        check("trade accessible with discount",TradeService.refusal(players,merchant)==null);
        listed=TradeService.offersTag(players,merchant).getList("Offers",10).getCompound(0);
        check("discount consistent for cash and barter quote",listed.getLong("Price")==4 && listed.getInt("QuotedA")==3);
        players.getInventory().clearContent();players.getInventory().add(new ItemStack(Items.IRON_INGOT,6));PlayerNpcData.get(players).setMoney(12);
        TradeService.buy(players,merchant,0,false);
        check("purchase consumes the quoted amounts and delivers reward",PlayerNpcData.get(players).money()==8 && players.getInventory().countItem(Items.IRON_INGOT)==3 && players.getInventory().countItem(Items.APPLE)==1);
        var attacker=EntityType.ZOMBIE.create(level);attacker.moveTo(base.getX()+.5,base.getY(),base.getZ()+2.5,0,0);level.addFreshEntity(attacker);
        // FakePlayer does not take damage. Dispatch the final server damage event used by the guard hook.
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(players,players.damageSources().mobAttack(attacker),2));
        check("defenders target the actual attacker",merchant.getTarget()==attacker);
        merchant.setTarget(null);c.defendAllies=false;merchant.setCombat(c);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(players,players.damageSources().mobAttack(attacker),2));
        check("explicit NPC defend-allies veto",merchant.getTarget()==null);
        command(players,"npcrep add @s "+f.id()+" -8");
        check("aura removed immediately after tier loss",players.getEffect(MobEffects.MOVEMENT_SPEED)==null);
        players.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,600,3));
        command(players,"npcrep set @s "+f.id()+" 9");command(players,"npcrep set @s "+f.id()+" 0");
        check("independent stronger potion survives tier changes",players.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier()==3);
        check("unsigned large-price markup saturates safely",TradeService.price(Long.MAX_VALUE,-100)==Long.MAX_VALUE);
        CompoundTag bundle=manager.save(new CompoundTag());manager.delete(f.id());manager.importBundle(bundle);
        var restored=manager.get(f.id());
        check("world export/import restores kill table, thresholds, peaceful cutoff and bonuses",restored.kills(manager.rules()).enemies()==18 && restored.thresholds(manager.rules())[3]==9
                && restored.peacefulTier==ReputationTier.NEUTRAL && restored.bonus(ReputationTier.HONORED).discount==50 && manager.rules().kills.own()==-16);
    }
}
