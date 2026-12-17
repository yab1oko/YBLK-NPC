package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class Recruiter extends SavedData {
    private final CompoundTag living, history;
    private Recruiter(CompoundTag data) {
        living = data.getCompound("Living");
        history = data.getCompound("History");
    }
    private static Recruiter get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> new Recruiter(new CompoundTag()), (tag,registries)->new Recruiter(tag),null), "yblk_npc_recruitment");
    }
    @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        tag.put("Living", living);
        tag.put("History", history);
        return tag;
    }
    public static void release(ServerLevel level, UUID unit) {
        Recruiter ledger = get(level);
        if (ledger.living.contains(unit.toString())) {
            ledger.living.remove(unit.toString());
            ledger.setDirty();
        }
    }
    private static String key(ServerPlayer player, NpcEntity npc) {
        return npc.getStringUUID()+"/"+player.getStringUUID();
    }
    private String lock(ServerPlayer player, NpcEntity npc) {
        var role = npc.role();
        if (com.ksorgh.yblknpc.faction.Reputation.hostile(npc,player) || !role.recruitFaction.isEmpty() &&
                com.ksorgh.yblknpc.faction.Reputation.get(player,role.recruitFaction) < role.recruitReputation) return "reputation";
        if (!Currency.canPay(player,role.hirePrice)) return "cost";
        var record = history.getCompound(key(player,npc));
        if (record.getLong("Next") > player.level().getGameTime()) return "cooldown";
        if (role.recruitDaily > 0 && record.getLong("Day") == player.level().getDayTime()/24000 &&
                record.getInt("Count") >= role.recruitDaily) return "limit";
        int ownerCount=0, total=0, global=0;
        for (String id : living.getAllKeys()) {
            var unit = living.getCompound(id);
            boolean owner = player.getUUID().equals(unit.getUUID("Owner"));
            boolean local = npc.getUUID().equals(unit.getUUID("Recruiter"));
            if (owner) global++;
            if (local) total++;
            if (owner && local) ownerCount++;
        }
        return global >= ServerConfig.GLOBAL_RECRUITS.get() || ownerCount >= role.recruitOwnerLimit ||
                role.recruitTotalLimit > 0 && total >= role.recruitTotalLimit ? "limit" : "";
    }
    public static void open(ServerPlayer player, NpcEntity npc) {
        var tag = new CompoundTag();
        tag.putBoolean("Recruit",true);
        tag.putLong("Balance",Currency.balance(player));
        tag.putInt("Npc",npc.getId());
        tag.putString("Name",npc.getName().getString());
        String reason = get(player.serverLevel()).lock(player,npc);
        var choices = new ListTag();
        for (var t : NpcTemplates.get(player.server).all()) {
            if (!t.tab.equals(npc.role().recruitTab)) continue;
            var row = new CompoundTag();
            row.putString("Id",t.id); row.putString("Name",t.name);
            row.putString("Lock",reason); row.putLong("Price",npc.role().hirePrice);
            choices.add(row);
        }
        tag.put("Destinations",choices);
        NbtTransfer.sendToPlayer(player,"recruit_open",tag);
    }
    public static void buy(ServerPlayer player, CompoundTag request) {
        var level = player.serverLevel();
        if (!(level.getEntity(request.getInt("Npc")) instanceof NpcEntity npc) || !npc.isAlive() ||
                !player.isAlive() || player.isSpectator() || npc.distanceToSqr(player)>64 ||
                npc.role().type != RoleTypes.RECRUITER) return;
        var t = NpcTemplates.get(player.server).template(request.getString("Template"));
        if (t == null || !t.tab.equals(npc.role().recruitTab)) return;
        Recruiter ledger = get(level);
        String reason = ledger.lock(player,npc);
        if (!reason.isEmpty()) { player.sendSystemMessage(Lang.gui("recruit."+reason)); return; }
        var unit = NpcTemplates.prepare(level,t.data,t.origin,npc.position(),npc.getYRot());
        if (unit == null) return;
        for (BlockPos pos : BlockPos.spiralAround(npc.blockPosition(),4,Direction.EAST,Direction.SOUTH)) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
                    || net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(npc,pos)
                    != net.minecraft.world.level.pathfinder.PathType.WALKABLE) continue;
            var center = Vec3.atBottomCenterOf(pos);
            unit.moveTo(center.x,center.y,center.z,npc.getYRot(),0);
            var box = unit.getBoundingBox();
            if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(unit,box) ||
                    level.containsAnyLiquid(box) || !level.getEntities(unit,box,e->e.isAlive()).isEmpty()) continue;
            var follower = unit.role().copy();
            follower.type = RoleTypes.FOLLOWER;
            unit.setRole(follower);
            unit.spawnData().respawn=false;
            unit.setHire(new HireState(player.getUUID(),player.getGameProfile().getName(),pos.immutable()));
            if (!level.addFreshEntity(unit)) break;
            if (!Currency.pay(player,npc.role().hirePrice)) { unit.discard(); break; }
            SquadFormation.join(player,unit);
            var entry = new CompoundTag();
            entry.putUUID("Owner",player.getUUID()); entry.putUUID("Recruiter",npc.getUUID());
            ledger.living.put(unit.getStringUUID(),entry);
            String key=key(player,npc);
            var record=ledger.history.getCompound(key);
            long day=level.getDayTime()/24000;
            record.putInt("Count",record.getLong("Day")==day ? record.getInt("Count")+1 : 1);
            record.putLong("Day",day); record.putLong("Next",level.getGameTime()+npc.role().recruitCooldown);
            ledger.history.put(key,record); ledger.setDirty();
            player.sendSystemMessage(Lang.gui("recruit.ok")); return;
        }
        player.sendSystemMessage(Lang.gui("recruit.space"));
    }
}
