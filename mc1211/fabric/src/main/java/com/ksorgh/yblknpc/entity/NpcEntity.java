package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.role.HireState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import com.ksorgh.yblknpc.inventory.NpcInventory;
import com.ksorgh.yblknpc.inventory.itemuse.NpcItemUser;
import com.ksorgh.yblknpc.data.InventoryData;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.DropsData;
import com.ksorgh.yblknpc.data.TradeData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import com.ksorgh.yblknpc.ai.NpcNavigation;
import com.ksorgh.yblknpc.ai.NpcGoals;
import com.ksorgh.yblknpc.ai.NpcGroundMoveControl;
import com.ksorgh.yblknpc.data.StatsData;
import com.ksorgh.yblknpc.registry.ModAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import com.ksorgh.yblknpc.data.FileKind;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

public final class NpcEntity extends PathfinderMob implements net.minecraft.world.entity.monster.CrossbowAttackMob {
    private static final EntityDataAccessor<CompoundTag> APPEARANCE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final List<Consumer<NpcEntity>> CLIENT_TICKERS = new ArrayList<>();
    private static final EntityDataAccessor<Long> AUTO_MOTION =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.LONG);
    private final com.ksorgh.yblknpc.script.RoutinePlayer routine = new com.ksorgh.yblknpc.script.RoutinePlayer();

    public long automaticMotion() { return entityData.get(AUTO_MOTION); }

    public void interruptMotion(int ticks) {
        if (level().isClientSide) return;
        routine.interrupt(level().getGameTime() + ticks);
        entityData.set(AUTO_MOTION, 0L);
    }

    private static final EntityDataAccessor<Integer> DATA_GESTURE = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
    // Client side: the gesture being played.
    private NpcGesture gesture = NpcGesture.NONE;
    private int gestureLength = 1;
    private int gestureStart = Integer.MIN_VALUE / 2;

    /** Plays a gesture on all clients (the counter makes the same gesture twice in a row play again). */
    public void playGesture(NpcGesture gesture, int ticks) {
        interruptMotion(gesture == NpcGesture.NONE ? 0 : ticks);
        int counter = ((entityData.get(DATA_GESTURE) >>> 24) + 1) & 0xFF;
        entityData.set(DATA_GESTURE, counter << 24 | gesture.ordinal() << 16 | Math.max(1, Math.min(0xFFFF, ticks)));
    }

    public NpcGesture gesture() {
        return gesture;
    }

    /** Ticks since the current gesture started, or -1 when none is playing. */
    public float gestureTime(float ageInTicks) {
        float time = ageInTicks - gestureStart;
        return gesture != NpcGesture.NONE && time >= 0.0F && time < gestureLength ? time : -1.0F;
    }

    public int gestureLength() {
        return gestureLength;
    }

    private static final EntityDataAccessor<CompoundTag> ATTACK = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> ACTIVITY = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    public String activityAnimation() { return entityData.get(ACTIVITY); }
    public void setActivityAnimation(String clip) { entityData.set(ACTIVITY, clip); }
    public CompoundTag mobAttackState() { return entityData.get(ATTACK); }
    public void startAttackAnimation(int duration) {
        var state = new CompoundTag();
        state.putInt("Serial", mobAttackState().getInt("Serial") + 1);
        state.putLong("Start", level().getGameTime());
        state.putInt("Duration", duration);
        entityData.set(ATTACK, state);
    }

    @Override
    public void rideTick() {
        super.rideTick();
        com.ksorgh.yblknpc.role.ShipOrders.seatedPose(this);
    }

    @Override public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (!level().isClientSide) {
            long next = routine.tick(this);
            if (next != automaticMotion()) entityData.set(AUTO_MOTION, next);
            if (isAlive() && behavior.aiDisabled) holdFixedLook();
        }
    }

    @Override public void swing(net.minecraft.world.InteractionHand hand, boolean broadcast) {
        super.swing(hand, broadcast);
        if (!level().isClientSide) startAttackAnimation(appearance.animations.attackTicks);
    }

    private AppearanceData appearance = new AppearanceData();
    private final com.ksorgh.yblknpc.data.BehaviorData behavior = new com.ksorgh.yblknpc.data.BehaviorData();
    public static final class PathState extends NpcPathState {}
    private final PathState path = new PathState();
    private final com.ksorgh.yblknpc.ai.NpcPathRequests requests = new com.ksorgh.yblknpc.ai.NpcPathRequests(this);
    public PathState pathState() { return path; }
    public com.ksorgh.yblknpc.data.BehaviorData behavior() { return behavior; }
    private final com.ksorgh.yblknpc.data.DialogLinkData dialog = new com.ksorgh.yblknpc.data.DialogLinkData();
    public com.ksorgh.yblknpc.data.DialogLinkData dialog() { return dialog; }
    public void setDialog(com.ksorgh.yblknpc.data.DialogLinkData value) { dialog.load(value.toTag()); }
    private final com.ksorgh.yblknpc.data.ScriptData scripts = new com.ksorgh.yblknpc.data.ScriptData();
    public com.ksorgh.yblknpc.data.ScriptData scripts() { return scripts; }
    public void setScripts(com.ksorgh.yblknpc.data.ScriptData value) { scripts.load(value.toTag()); }
    private final com.ksorgh.yblknpc.data.QuestLinkData questLink = new com.ksorgh.yblknpc.data.QuestLinkData();
    public com.ksorgh.yblknpc.data.QuestLinkData questLink() { return questLink; }
    public void setQuestLink(com.ksorgh.yblknpc.data.QuestLinkData value) { questLink.load(value.toTag()); }
    private final com.ksorgh.yblknpc.script.ScriptRuntime scriptRuntime = new com.ksorgh.yblknpc.script.ScriptRuntime();
    public com.ksorgh.yblknpc.script.ScriptRuntime scriptRuntime() { return scriptRuntime; }
    private final NpcBoss boss = new NpcBoss(this);
    public NpcBoss boss() { return boss; }
    public static final String TAG_SPAWN = "Spawn", TAG_RESPAWNS_USED = "RespawnsUsed";
    private int respawnsUsed, livedSeconds, lonelySeconds;
    private BlockPos spawner;
    private String spawnRule = "", templateId = "";
    private CompoundTag deathSnapshot;
    private Vec3 deathPos, corpsePos;
    private java.util.UUID corpseId;
    public int respawnsUsed() { return respawnsUsed; }
    public void resetLifetime() { livedSeconds = 0; lonelySeconds = 0; }
    public BlockPos spawner() { return spawner; }
    public void setSpawner(BlockPos pos) { spawner = pos; }
    public String spawnRule() { return spawnRule; }
    public void setSpawnRule(String id) { spawnRule = id; }
    public String templateId() { return templateId; }
    public void setTemplateId(String id) { templateId = id; }
    public void setSpawnData(SpawnData value) { spawn.load(value.toTag()); lonelySeconds = 0; }
    private boolean despawnByRule() {
        livedSeconds++;
        switch (spawn.despawn) {
            case NEVER -> {
                return false;
            }
            case NO_PLAYERS -> {
                lonelySeconds = level().getNearestPlayer(this, spawn.despawnRange) == null ? lonelySeconds + 1 : 0;
                // A grace period, so walking a little out of range does not make it vanish.
                if (lonelySeconds < 30) {
                    return false;
                }
            }
            case LIFETIME -> {
                if (livedSeconds < spawn.lifetime) {
                    return false;
                }
            }
            case DAY -> {
                if (!level().isDay()) {
                    return false;
                }
                if (!transientNpc) {
                    NpcRespawns.onLeftForTime(this, SpawnData.Time.NIGHT);
                }
            }
            case NIGHT -> {
                if (level().isDay()) {
                    return false;
                }
                if (!transientNpc) {
                    NpcRespawns.onLeftForTime(this, SpawnData.Time.DAY);
                }
            }
        }
        discard();
        return true;
    }

    private boolean transientNpc;
    public boolean isTransient() { return transientNpc; }
    public void setTransient(boolean value) { transientNpc = value; }
    private final com.ksorgh.yblknpc.data.MagicConfigData magic = new com.ksorgh.yblknpc.data.MagicConfigData();
    public com.ksorgh.yblknpc.data.MagicConfigData magic() { return magic; }
    private final com.ksorgh.yblknpc.data.AbilitiesData abilities = new com.ksorgh.yblknpc.data.AbilitiesData();
    public com.ksorgh.yblknpc.data.AbilitiesData abilities() { return abilities; }
    public void setAbilities(com.ksorgh.yblknpc.data.AbilitiesData value) { abilities.load(value.toTag()); }
    @Override public void startSeenByPlayer(net.minecraft.server.level.ServerPlayer player) { super.startSeenByPlayer(player); boss.track(player); }
    @Override public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer player) { super.stopSeenByPlayer(player); boss.untrack(player); }
    @Override public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            if (reason.shouldDestroy() && hire != null && hire.captainShip != null)
                com.ksorgh.yblknpc.role.ShipOrders.dismissed(this);
            boss.close();
            if(reason.shouldDestroy()) NpcExtras.removeOwnMount(this);
            if (reason == RemovalReason.KILLED && deathSnapshot != null && !transientNpc)
                NpcRespawns.onDied(this,deathSnapshot,deathPos,corpseId,corpsePos);
            deathSnapshot = null;
        }
        super.remove(reason);
    }

    private final com.ksorgh.yblknpc.data.ExtrasData extras = new com.ksorgh.yblknpc.data.ExtrasData();
    private final NpcExtras.Runtime extrasRuntime = new NpcExtras.Runtime();
    public com.ksorgh.yblknpc.data.ExtrasData extras() { return extras; }
    public void setExtras(com.ksorgh.yblknpc.data.ExtrasData value) {
        extras.load(value.toTag());
        if (!level().isClientSide) {
            if (extras.mounted) NpcExtras.updateMount(this); else NpcExtras.removeOwnMount(this);
        }
    }
    private final NpcMemory memory = new NpcMemory();
    public NpcMemory memory() { return memory; }
    private final com.ksorgh.yblknpc.role.RoleRuntime roleRuntime = new com.ksorgh.yblknpc.role.RoleRuntime();
    public com.ksorgh.yblknpc.role.RoleRuntime roleRuntime() { return roleRuntime; }
    private com.ksorgh.yblknpc.role.GiverState giver;
    public com.ksorgh.yblknpc.role.GiverState giverState() {
        if (giver == null) giver = new com.ksorgh.yblknpc.role.GiverState();
        return giver;
    }
    private final com.ksorgh.yblknpc.data.RoleData role = new com.ksorgh.yblknpc.data.RoleData();
    private final com.ksorgh.yblknpc.data.FactionData faction = new com.ksorgh.yblknpc.data.FactionData();
    private static final EntityDataAccessor<Byte> DATA_NAME_VISIBILITY =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_IMMOVABLE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BOOLEAN);
    private final List<StatsData.Resistance> resistances = new ArrayList<>();
    private static final EntityDataAccessor<Integer> VISUAL_TARGET = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
    public LivingEntity visualCombatTarget() {
        if (!level().isClientSide) return getTarget();
        return level().getEntity(entityData.get(VISUAL_TARGET)) instanceof LivingEntity target ? target : null;
    }

    private static final EntityDataAccessor<String> FACTION = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    public com.ksorgh.yblknpc.data.RoleData role() { return role; }
    public com.ksorgh.yblknpc.data.FactionData factionData() { return faction; }
    public String factionId() { return entityData.get(FACTION); }
    public void setFactionData(com.ksorgh.yblknpc.data.FactionData value) {
        faction.load(value.toTag());
        entityData.set(FACTION, faction.faction);
        rebuildGoals();
    }
    @Override protected net.minecraft.world.InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).getItem() instanceof com.ksorgh.yblknpc.item.NpcTool)
            return net.minecraft.world.InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) NpcInteraction.interact(serverPlayer,this);
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    private com.ksorgh.yblknpc.data.TradeData trades = new com.ksorgh.yblknpc.data.TradeData();
    public com.ksorgh.yblknpc.data.TradeData trades() { return trades; }

    private void regenerate() {
        float amount = (float) getAttributeValue(ModAttributes.REGENERATION);
        if (amount > 0.0F && getHealth() < getMaxHealth()) {
            heal(amount);
        }
    }

    public void sectionEdited(String id, CompoundTag before, CompoundTag after) {
        boss.edited(id,before,after);
        if (id.equals(com.ksorgh.yblknpc.data.NpcSections.TRADING)) com.ksorgh.yblknpc.trade.TradeService.refreshViewers(this);
    }
    public void setCombat(CombatData value) {
        combat.load(value.toTag());
        com.ksorgh.yblknpc.ai.combat.NpcCombatRoles.configure(this);
        rangedState.capDelay(level().getGameTime(), combat.rangedCooldown);
        if (!combat.enabled) setTarget(null);
        rebuildGoals();
    }

    public void setTrades(TradeData data) {
        TradeData edited = data.copy();
        for (int i = 0; i < edited.offers.size() && i < trades.offers.size(); i++) {
            TradeData.Offer before = trades.offers.get(i);
            TradeData.Offer after = edited.offers.get(i);
            if (after.sameDeal(before) && after.maxUses == before.maxUses) {
                after.uses = before.uses;
                after.lastRestock = before.lastRestock;
            } else {
                after.uses = 0;
                after.lastRestock = 0;
            }
        }
        for (int i = trades.offers.size(); i < edited.offers.size(); i++) {
            edited.offers.get(i).uses = 0;
            edited.offers.get(i).lastRestock = 0;
        }
        trades = edited;
    }

    @Override
    protected net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> getDefaultLootTable() {
        ResourceLocation table = drops.lootTable.isEmpty() ? null : ResourceLocation.tryParse(drops.lootTable);
        return table != null ? net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,table) : BuiltInLootTables.EMPTY;
    }

    @Override
    protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel level, DamageSource source, boolean recentlyHit) {
        int looting = source.getEntity() instanceof LivingEntity attacker ?
                EnchantmentHelper.getEnchantmentLevel(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING),attacker) : 0;
        com.ksorgh.yblknpc.loot.NpcDropEntries.dropEntries(this, source, looting);
        if (drops.dropEquipment) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = getItemBySlot(slot);
                if (!stack.isEmpty() && !EnchantmentHelper.has(stack,net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    spawnAtLocation(stack.copy());
                    setItemSlot(slot, ItemStack.EMPTY);
                }
            }
        }
        if (drops.dropInventory) {
            for (int i = 0; i < inventory.activeSize(); i++) {
                ItemStack stack = inventory.removeItemNoUpdate(i);
                if (!stack.isEmpty() && !EnchantmentHelper.has(stack,net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    spawnAtLocation(stack.copy());
                }
            }
        }
    }

    @Override
    protected int getBaseExperienceReward() {
        return drops.experience;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        SoundEvent sound = ServerSounds.registered(extras.idleSound);
        return sound != null ? sound : super.getAmbientSound();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        SoundEvent sound = ServerSounds.registered(extras.hurtSound);
        return sound != null ? sound : super.getHurtSound(source);
    }

    @Override
    protected SoundEvent getDeathSound() {
        if (FileKind.isFileId(extras.deathSound)) {
            return null;
        }
        SoundEvent sound = ServerSounds.registered(extras.deathSound);
        return sound != null ? sound : super.getDeathSound();
    }

    // The users' own sound files are played by the clients; these hooks send them there.
    @Override
    public void playAmbientSound() {
        if (FileKind.isFileId(extras.idleSound)) {
            if (!level().isClientSide) {
                ServerSounds.play(this, extras.idleSound, getSoundSource(), getSoundVolume(), getVoicePitch());
            }
            return;
        }
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        if (FileKind.isFileId(extras.hurtSound)) {
            if (!level().isClientSide) {
                ServerSounds.play(this, extras.hurtSound, getSoundSource(), getSoundVolume(), getVoicePitch());
            }
            return;
        }
        super.playHurtSound(source);
    }

    @Override public void die(DamageSource source) {
        if (!level().isClientSide && !dead && FileKind.isFileId(extras.deathSound)) ServerSounds.play(this, extras.deathSound, getSoundSource(), getSoundVolume(), getVoicePitch());
        if (!level().isClientSide && !isRemoved() && !dead) {
            deathSnapshot = NpcRespawns.snapshot(this);
            deathPos = position();
        }
        if(!level().isClientSide) NpcExtras.removeOwnMount(this);
        super.die(source);
    }

    private List<ItemStack> corpseItems;
    private net.minecraft.server.level.ServerPlayer dropRecipient;

    @Override protected void dropAllDeathLoot(net.minecraft.server.level.ServerLevel level,DamageSource source) {
        dropRecipient = drops.giveToKiller && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player ? player : null;
        boolean makeCorpse = spawn.corpse && !transientNpc;
        corpseItems = makeCorpse && spawn.corpseItems == SpawnData.CorpseItems.CORPSE ? new ArrayList<>() : null;
        try {
            super.dropAllDeathLoot(level,source);
            if (makeCorpse) {
                var corpse = CorpseEntity.create(this,source.getEntity(),corpseItems == null ? List.of() : corpseItems);
                if (level().addFreshEntity(corpse)) { corpseId=corpse.getUUID(); corpsePos=corpse.position(); }
                else if (corpseItems != null) for (var stack : corpseItems) super.spawnAtLocation(stack,0);
            }
        } finally { dropRecipient = null; corpseItems = null; }
    }

    @Override public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(ItemStack stack, float offset) {
        if (dropRecipient != null) {
            dropRecipient.getInventory().add(stack);
            if (stack.isEmpty()) return null;
        }
        if (corpseItems != null && corpseItems.size() < CorpseEntity.SIZE && !stack.isEmpty()) {
            corpseItems.add(stack.copy());
            return null;
        }
        return super.spawnAtLocation(stack, offset);
    }

    private final DropsData drops = new DropsData();
    public DropsData drops() { return drops; }
    public void setDrops(DropsData value) { drops.load(value.toTag()); }
    public void setInventorySettings(InventoryData value) {
        inventorySettings.load(value.toTag());
        for (ItemStack overflow : inventory.resize(inventorySettings.size)) spawnAtLocation(overflow);
        setCanPickUpLoot(inventorySettings.pickupItems);
    }

    @Override
    protected void completeUsingItem() {
        ItemStack used = getUseItem().copy();
        InteractionHand hand = getUsedItemHand();
        super.completeUsingItem();
        if (!level().isClientSide) {
            var food = com.ksorgh.yblknpc.platform.ItemPlatform.food(used, this);
            if (food != null) {
                heal(food.nutrition());
            }
            itemUser.onFinishedUsing(hand);
        }
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return inventorySettings.pickupItems && inventorySettings.allows(stack) && inventory.canAddItem(stack);
    }

    @Override
    protected void pickUpItem(net.minecraft.world.entity.item.ItemEntity itemEntity) {
        ItemStack stack = itemEntity.getItem();
        int before = stack.getCount();
        ItemStack rest = inventory.add(stack);
        int taken = before - rest.getCount();
        if (taken > 0) {
            onItemPickup(itemEntity);
            take(itemEntity, taken);
            stack.shrink(taken);
            if (stack.isEmpty()) {
                itemEntity.discard();
            }
        }
    }

    public static final String TAG_NPC = "NpcData";
    private final com.ksorgh.yblknpc.data.SpawnData spawn = new com.ksorgh.yblknpc.data.SpawnData();
    public com.ksorgh.yblknpc.data.SpawnData spawnData() { return spawn; }
    public void resetTemplateEncounter(CompoundTag tag) { BossSnapshot.resetSavedEncounter(tag); }
    public void setRole(com.ksorgh.yblknpc.data.RoleData value) { if (role.type == com.ksorgh.yblknpc.role.RoleTypes.BARD) com.ksorgh.yblknpc.role.RoleService.stopMusic(this);
        if (value.release || value.type != com.ksorgh.yblknpc.role.RoleTypes.FOLLOWER) setHire(null);
        role.load(value.toTag()); role.release = false; role.hiredBy = "";
        if (role.type != com.ksorgh.yblknpc.role.RoleTypes.RESOURCE_GIVER) giver = null;
    }
    public void setBehavior(BehaviorData value) {
        var previous = behavior.copy();
        behavior.load(value.toTag());
        if (previous.pathMode != behavior.pathMode || !samePoints(previous, behavior) || behavior.movement != BehaviorData.Movement.PATH) path.reset();
        getNavigation().stop();
        if (behavior.aiDisabled && !level().isClientSide) {
            NpcExtras.removeOwnMount(this);
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            holdFixedLook();
        }
        rebuildGoals();
    }
    private HireState hire;
    public HireState hire() { return hire; }
    public Player hireOwner() { return hire == null ? null : level().getPlayerByUUID(hire.owner); }
    public double formationSpacing() { return role.formationSpacing; }
    public boolean followTeleports() { return hire != null ? role.hireTeleport : behavior.followTeleport; }
    public BehaviorData.Movement movement() {
        if (hire != null) {
            return hire.order == HireState.Order.FOLLOW ? BehaviorData.Movement.FOLLOW : BehaviorData.Movement.STAND;
        }
        var scheduled=com.ksorgh.yblknpc.ai.NpcScheduleGoal.active(this);
        return scheduled==null?behavior.movement:scheduled.activity==com.ksorgh.yblknpc.data.ScheduleData.Activity.PATROL?BehaviorData.Movement.PATH:BehaviorData.Movement.STAND;
    }

    public BlockPos post() {
        var scheduled=com.ksorgh.yblknpc.ai.NpcScheduleGoal.active(this);
        return hire != null && hire.order != HireState.Order.FOLLOW ? hire.post : scheduled!=null?scheduled.point:behavior.home;
    }

    public float postYaw() {
        return hire != null && hire.order != HireState.Order.FOLLOW ? hire.postYaw : behavior.homeYaw;
    }

    public LivingEntity followTarget() {
        if (movement() != BehaviorData.Movement.FOLLOW) {
            return null;
        }
        if (hire != null) {
            var leader=com.ksorgh.yblknpc.role.SquadFormation.leader(this);return leader==null?hireOwner():leader;
        }
        if (behavior.followPlayer.isBlank()) {
            return level().getNearestPlayer(this, 16.0);
        }
        if (getServer() != null) {
            Player player = getServer().getPlayerList().getPlayerByName(behavior.followPlayer);
            if (player != null && player.level() == level() && !player.isSpectator()) {
                return player;
            }
        }
        return null;
    }

    public float followDistance() {
        return behavior.followDistance;
    }
    public boolean isFrozen() { return behavior.aiDisabled || isImmovable(); }
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if(target!=null&&hire!=null&&hire.order==HireState.Order.RETURN_HOME)return;
        LivingEntity previous = getTarget();
        super.setTarget(target);
        if (level().isClientSide) {
            return;
        }
        setAggressive(target != null);
        if (target == null && previous != null) {
            onCombatEnded();
        }
        if (target != null && previous == null && !extras.aggroSound.isEmpty()) {
            ServerSounds.play(this, extras.aggroSound, getSoundSource(), getSoundVolume(), getVoicePitch());
        }
    }

    private int resumeRoutineAt;

    /** Give a briefly lost combat target time to be reacquired before walking in the opposite direction. */
    public boolean canResumeRoutineMovement() {
        if (com.ksorgh.yblknpc.role.ShipOrders.aboard(this)) return false;
        return !combat.enabled || getTarget() == null && (hire != null || tickCount >= resumeRoutineAt);
    }

    /** Without "return to post" the NPC stays where the fight ended. */
    private void onCombatEnded() {
        resumeRoutineAt = tickCount + 8;
        if (!combat.returnToPost && behavior.movement != BehaviorData.Movement.PATH && behavior.movement != BehaviorData.Movement.FOLLOW) {
            behavior.home = blockPosition();
        }
    }
    public com.ksorgh.yblknpc.ai.NpcPathRequests pathRequests() { return requests; }
    public net.minecraft.world.entity.ai.goal.GoalSelector goals() { return goalSelector; }
    public net.minecraft.world.phys.Vec3 trackedFollowDestination() {
        var target = followTarget();
        return target == null ? null : com.ksorgh.yblknpc.role.SquadFormation.destination(this, target);
    }
    @Override protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new com.ksorgh.yblknpc.ai.NpcNavigation(this, level);
    }

    private final InventoryData inventorySettings = new InventoryData();
    private final NpcInventory inventory = new NpcInventory(inventorySettings.size);
    private final RangedState rangedState = new RangedState();
    private final NpcItemUser itemUser = new NpcItemUser(this);
    @Override
    public boolean shouldShowName() {
        return hasCustomName() && getNameVisibility() == NameVisibility.ALWAYS;
    }

    public NameVisibility getNameVisibility() {
        return NameVisibility.byId(entityData.get(DATA_NAME_VISIBILITY));
    }

    public void setNameVisibility(NameVisibility visibility) {
        entityData.set(DATA_NAME_VISIBILITY, (byte) visibility.ordinal());
    }

    public boolean isImmovable() {
        return entityData.get(DATA_IMMOVABLE);
    }

    public void setImmovable(boolean immovable) {
        entityData.set(DATA_IMMOVABLE, immovable);
        if (immovable) {
            getNavigation().stop();
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
    }
    @Override
    public void travel(Vec3 input) {
        if (isFrozen()) {
            // Only vertical motion (gravity, jumping, swimming up) survives in immovable mode.
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            super.travel(Vec3.ZERO);
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float incoming = amount, healthBefore = getHealth(), absorptionBefore = getAbsorptionAmount();
        // Assigned deck posts have cover against splash. A crew member fighting on foot has none.
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                && com.ksorgh.yblknpc.role.ShipOrders.aboard(this)
                && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType())
                    .toString().equals("yblk_ships:cannonball")) {
            amount=Math.min(amount*.55F, getMaxHealth()*.32F);
        }
        // The first matching rule wins, so specific types can be listed above broad tags.
        for (StatsData.Resistance resistance : resistances) {
            if (resistance.matches(source)) {
                amount *= resistance.multiplier;
                break;
            }
        }
        if (amount <= 0.0F && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            recordDamage(source, incoming, healthBefore, absorptionBefore);
            return false;
        }
        boolean cooldown = invulnerableTime > 10 && amount <= lastHurt;
        boolean result = super.hurt(source, amount);
        if (!result && amount > 0 && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
            com.ksorgh.yblknpc.ai.combat.ranged.ArrowContact.rejected(this, source, cooldown);
        }
        recordDamage(source, incoming, healthBefore, absorptionBefore);
        return result;
    }

    private final CompoundTag lastDamageReport = new CompoundTag();

    private void recordDamage(DamageSource source, float incoming, float healthBefore, float absorptionBefore) {
        if (level().isClientSide) return;
        lastDamageReport.putBoolean("Seen", true);
        lastDamageReport.putString("Source", source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse(source.getMsgId()));
        lastDamageReport.putFloat("Incoming", incoming);
        lastDamageReport.putFloat("Lost", Math.max(0, healthBefore - getHealth()));
        lastDamageReport.putFloat("Absorbed", Math.max(0, absorptionBefore - getAbsorptionAmount()));
    }

    public CompoundTag lastDamageReport() { return lastDamageReport.copy(); }

    public List<StatsData.Resistance> resistances() {
        return Collections.unmodifiableList(resistances);
    }

    public void setResistances(List<StatsData.Resistance> list) {
        resistances.clear();
        for (StatsData.Resistance resistance : list) {
            if (resistances.size() < StatsData.MAX_RESISTANCES) {
                resistances.add(new StatsData.Resistance(resistance.type, resistance.multiplier));
            }
        }
    }

    @Override
    public void push(double x, double y, double z) {
        if (!isFrozen()) {
            super.push(x, y, z);
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (!isFrozen()) {
            super.knockback(strength, x, z);
        }
    }

    @Override public boolean isPushedByFluid() { return !isFrozen() && super.isPushedByFluid(); }

    private final com.ksorgh.yblknpc.ai.combat.AttackAnimationSequence attackSequence =
            new com.ksorgh.yblknpc.ai.combat.AttackAnimationSequence();

    public void startMobAttack(com.ksorgh.yblknpc.api.MobMovesets.Attack attack) {
        beginModelAttack(attack, false, getTarget());
    }

    public com.ksorgh.yblknpc.api.MobMovesets.Attack beginModelAttack(
            com.ksorgh.yblknpc.api.MobMovesets.Attack attack, boolean ranged, @Nullable net.minecraft.world.entity.Entity target) {
        if (level().isClientSide) return attack;
        var selected = attackSequence.select(this, attack, ranged, target);
        CompoundTag state = new CompoundTag();
        if (selected != null) {
            attack = selected;
            state.putBoolean("SelectedClip", true);
        }
        if (ranged) state.putBoolean("Ranged", true);
        state.putLong("Start", level().getGameTime());
        state.putInt("Serial", entityData.get(ATTACK).getInt("Serial") + 1);
        state.putInt("Duration", attack.duration());
        state.putInt("Hit", attack.hitTick());
        state.putByte("Event", attack.entityEvent());
        state.putString("Controller", attack.controller());
        state.putString("Trigger", attack.trigger());
        state.putString("Animation", attack.animation());
        entityData.set(ATTACK, state);
        return attack;
    }

    public void startRangedModelAnimation() {
        startRangedModelAnimation(getTarget());
    }

    public void startRangedModelAnimation(@Nullable net.minecraft.world.entity.Entity target) {
        if (level().isClientSide || (appearance.model != AppearanceData.Model.ENTITY && appearance.model != AppearanceData.Model.IMPORTED)) return;
        beginModelAttack(new com.ksorgh.yblknpc.api.MobMovesets.Attack(0, appearance.animations.attackTicks, (byte) 0, "", ""), true, target);
    }

    public void startSonicBoomAnimation() {
        if (level().isClientSide) return;
        startMobAttack(new com.ksorgh.yblknpc.api.MobMovesets.Attack(34,60,(byte)62,"",""));
        CompoundTag state=mobAttackState().copy(); state.putBoolean("Ranged",true); state.putBoolean("Sonic",true); entityData.set(ATTACK,state);
    }

    public void cancelModelAttack() {
        if (!level().isClientSide) { CompoundTag state = mobAttackState().copy(); state.putInt("Duration", 0); entityData.set(ATTACK, state); }
    }

    public ItemStack getProjectile(ItemStack weapon) {
        if (!(weapon.getItem() instanceof ProjectileWeaponItem projectileWeapon)) {
            return ItemStack.EMPTY;
        }
        boolean infinite = inventorySettings.infiniteAmmo;
        ItemStack found = ProjectileWeaponItem.getHeldProjectile(this, projectileWeapon.getSupportedHeldProjectiles());
        if (found.isEmpty()) {
            int slot = inventory.find(projectileWeapon.getAllSupportedProjectiles());
            found = slot >= 0 ? inventory.getItem(slot) : ItemStack.EMPTY;
        }
        if (found.isEmpty()) {
            return infinite ? new ItemStack(Items.ARROW) : ItemStack.EMPTY;
        }
        return infinite ? found.copy() : found;
    }

    public boolean consumeAmmo(ItemStack ammo) {
        if (inventorySettings.infiniteAmmo || ammo.isEmpty()) {
            return false;
        }
        ammo.shrink(1);
        inventory.setChanged();
        return true;
    }

    public void consumeHeld(ItemStack stack) {
        if (!inventorySettings.infiniteAmmo) {
            stack.shrink(1);
        }
    }

    public NpcInventory inventory() {
        return inventory;
    }

    public InventoryData inventorySettings() {
        return inventorySettings;
    }

    public NpcItemUser itemUser() {
        return itemUser;
    }

    public RangedState rangedState() {
        return rangedState;
    }

    public boolean isRetreating() {
        return combat.retreatHealth > 0.0F && getHealth() < getMaxHealth() * combat.retreatHealth;
    }

    public void setChargingCrossbow(boolean charging) {
        // The renderer derives the charging pose from the item being used.
    }

    public void onCrossbowAttackPerformed() {
        noActionTime = 0;
    }

    public void performRangedAttack(LivingEntity target, float velocity) {
        performCrossbowAttack(this, velocity);
    }

    public InteractionHand handHolding(ItemStack stack) {
        return getMainHandItem() == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }
    private final CombatData combat = new CombatData();
    private CompoundTag savedSections = new CompoundTag();

    public NpcEntity(EntityType<? extends NpcEntity> type, Level level) {
        super(type, level);
        moveControl = new com.ksorgh.yblknpc.ai.NpcGroundMoveControl(this);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        for (EquipmentSlot slot : EquipmentSlot.values()) setDropChance(slot, 0);
        rebuildGoals();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.ATTACK_SPEED, 4)
                .add(Attributes.FLYING_SPEED, 0.4).add(Attributes.FOLLOW_RANGE, 32)
                .add(com.ksorgh.yblknpc.registry.ModAttributes.ACCURACY).add(com.ksorgh.yblknpc.registry.ModAttributes.REGENERATION);
    }

    @Override
    protected void registerGoals() {
        // Goals depend on the NPC's settings, which do not exist yet while the Mob constructor runs this.
    }

    @Override
    protected float tickHeadTurn(float facing, float movement) {
        double distance = Math.hypot(getX() - xo, getZ() - zo);
        boolean walking = navigation instanceof NpcNavigation && !isPassenger() && !isFrozen()
                && tickCount > 1 && distance < 2.0 && (distance > 0.001 || !navigation.isDone());
        if (walking) {
            var bodyLimit = com.ksorgh.yblknpc.config.ServerConfig.BODY_TURN.get().floatValue();
            var headLimit = com.ksorgh.yblknpc.config.ServerConfig.HEAD_TURN.get().floatValue();
            yBodyRot = net.minecraft.util.Mth.approachDegrees(yBodyRotO, getYRot(), bodyLimit);
            float relative = net.minecraft.util.Mth.wrapDegrees(yHeadRot - yBodyRot);
            float desired = yBodyRot + net.minecraft.util.Mth.clamp(relative, -getMaxHeadYRot(), getMaxHeadYRot());
            yHeadRot = net.minecraft.util.Mth.approachDegrees(yHeadRotO, desired, headLimit);
        } else {
            movement = super.tickHeadTurn(facing, movement);
        }
        com.ksorgh.yblknpc.debug.NavDiagnostics.observeTurn(this);
        return movement;
    }

    private void holdFixedLook() {
        setYRot(behavior.lookYaw);
        yRotO = behavior.lookYaw;
        setYBodyRot(behavior.lookYaw);
        setYHeadRot(behavior.lookYaw);
        setXRot(behavior.lookPitch);
        xRotO = behavior.lookPitch;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        requests.tickPendingScript();
        NpcExtras.driveMount(this);
        if (isFrozen()) {
            getNavigation().stop();
        }
    }

    public void rebuildGoals() {
        if (!level().isClientSide) {
            NpcGoals.rebuild(this);
        }
    }

    public GoalSelector targets() {
        return targetSelector;
    }

    public CombatData combat() { return combat; }
    public AppearanceData appearance() { return appearance; }
    public boolean isCombatEnemy(LivingEntity other) {
        return com.ksorgh.yblknpc.ai.combat.NpcTargeting.isEnemy(this, other);
    }

    public void setAppearance(AppearanceData value) {
        var previousNavigation = navigation;
        boolean wasAquatic = appearance != null && appearance.mob.enabled && appearance.mob.aquatic;
        appearance = value.copy();
        if (!level().isClientSide) routine.reset();
        if (!level().isClientSide) {
            if (FabricLoader.getInstance().isModLoaded("geckolib"))
                com.ksorgh.yblknpc.compat.geckolib.GeckoServerProfiles.capture(this, appearance);
            double min = com.ksorgh.yblknpc.config.ServerConfig.MIN_NPC_SCALE.get();
            appearance.scale = (float)Math.max(min, Math.min(Math.max(min, com.ksorgh.yblknpc.config.ServerConfig.MAX_NPC_SCALE.get()), appearance.scale));
        }
        entityData.set(APPEARANCE, appearance.toTag());
        refreshDimensions();
        if (!level().isClientSide) {
            configureModelNavigation();
            if (navigation != previousNavigation || wasAquatic != (appearance.mob.enabled && appearance.mob.aquatic)) rebuildGoals();
        }
    }

    private void configureModelNavigation() {
        var settings = appearance.mob;
        if (!settings.enabled) {
            if (navigation instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation || navigation instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation) {
                navigation.stop(); navigation = new NpcNavigation(this, level()); moveControl = new NpcGroundMoveControl(this);
                setNoGravity(false);
            }
            return;
        }
        boolean flying = navigation instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
        boolean aquatic = navigation instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
        if (settings.flying && !flying) {
            navigation.stop(); navigation = new NpcNavigation.Flying(this, level());
            moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 20, true);
        } else if (!settings.flying && settings.aquatic && !aquatic) {
            navigation.stop(); navigation = new NpcNavigation.Swimming(this, level());
            moveControl = new net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl(this, 85, 10, 0.02F, 0.1F, true);
        } else if (!settings.flying && !settings.aquatic && (flying || aquatic)) {
            navigation.stop(); navigation = new NpcNavigation(this, level());
            moveControl = new NpcGroundMoveControl(this);
        }
        setNoGravity(settings.flying);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.setBaseValue(settings.speed);
        var airSpeed = getAttribute(Attributes.FLYING_SPEED); if (airSpeed != null && settings.flying) airSpeed.setBaseValue(settings.speed);
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        AppearanceData data = appearance;
        if (data == null) {
            return super.getDefaultDimensions(pose);
        }
        EntityType<?> disguise = data.disguiseType();
        EntityDimensions base = data.mob.enabled ? EntityDimensions.scalable(data.mob.width, data.mob.height)
                : disguise != null ? disguise.getDimensions() : super.getDefaultDimensions(pose);
        var scaled = base.scale(data.scale);
        return scaled.withEyeHeight(getStandingEyeHeight(pose, scaled));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !(appearance != null && appearance.mob.enabled && appearance.mob.flying)
                && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected int decreaseAirSupply(int amount) {
        return appearance != null && appearance.mob.enabled && appearance.mob.aquatic ? getMaxAirSupply() : super.decreaseAirSupply(amount);
    }

    private float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        if (appearance != null && appearance.mob.enabled) return Math.min(dimensions.height(), appearance.mob.eyeHeight * appearance.scale);
        // Player proportions (1.62 of 1.8) for humanoid models; the vanilla default ratio for disguises.
        boolean disguised = appearance != null && appearance.disguiseType() != null;
        return dimensions.height() * (disguised ? 0.85F : 0.9F);
    }

    @Override
    public boolean isCurrentlyGlowing() {
        return level().isClientSide && appearance != null && appearance.glowing || super.isCurrentlyGlowing();
    }

    @Override
    public int getTeamColor() {
        if (appearance != null && appearance.glowing && getTeam() == null) {
            return appearance.glowColor;
        }
        return super.getTeamColor();
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_NAME_VISIBILITY, (byte)NameVisibility.ALWAYS.ordinal());
        builder.define(DATA_IMMOVABLE, false);
        builder.define(VISUAL_TARGET, -1);
        builder.define(FACTION, com.ksorgh.yblknpc.faction.Faction.NEUTRAL);
        builder.define(ATTACK, new CompoundTag());
        builder.define(ACTIVITY, "");
        builder.define(AUTO_MOTION, 0L);
        builder.define(DATA_GESTURE, 0);
        builder.define(APPEARANCE, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_GESTURE.equals(key) && level().isClientSide) {
            int packed = entityData.get(DATA_GESTURE);
            gesture = NpcGesture.byId((packed >>> 16) & 0xFF);
            gestureLength = Math.max(1, packed & 0xFFFF);
            gestureStart = tickCount;
        }
        if (APPEARANCE.equals(key)) {
            appearance = new AppearanceData();
            appearance.load(entityData.get(APPEARANCE));
            refreshDimensions();
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        savedSections = tag.getCompound("NpcData").copy();
        spawn.load(savedSections.getCompound("Spawn"));
        setNameVisibility(NameVisibility.byName(savedSections.getString("NameVisibility")));
        setImmovable(savedSections.getBoolean("Immovable"));
        setResistances(StatsData.loadResistances(savedSections, "Resistances"));
        dialog.load(savedSections.getCompound("Dialog"));
        scripts.load(savedSections.getCompound("Scripts"));
        questLink.load(savedSections.getCompound("Quests"));
        boss.load(savedSections.getCompound("BossState"));
        abilities.load(savedSections.getCompound("Abilities"));
        magic.load(savedSections.getCompound("Magic"));
        transientNpc = savedSections.getBoolean("Transient");
        spawner = NbtUtil.getPos(savedSections,"Spawner");
        respawnsUsed = Math.max(0,savedSections.getInt(TAG_RESPAWNS_USED));
        livedSeconds = Math.max(0,savedSections.getInt("Lived"));
        spawnRule = savedSections.getString("SpawnRule"); templateId=savedSections.getString("Template");
        extras.load(savedSections.getCompound("Extras"));
        memory.load(savedSections.getCompound("Memory"));
        giver = savedSections.contains("GiverState") ? com.ksorgh.yblknpc.role.GiverState.load(savedSections.getCompound("GiverState")) : null;
        drops.load(savedSections.getCompound("Drops"));
        trades.load(savedSections.getCompound("Trades"));
        role.load(savedSections.getCompound("Role"));
        faction.load(savedSections.getCompound("Faction"));
        entityData.set(FACTION, faction.faction);
        inventorySettings.load(savedSections.getCompound("InventorySettings"));
        setCanPickUpLoot(inventorySettings.pickupItems);
        inventory.resize(inventorySettings.size);
        inventory.load(savedSections.getCompound("Inventory"));
        itemUser.load(savedSections.getCompound("ItemUse"));
        hire = HireState.load(savedSections.getCompound("Hire"));
        behavior.load(savedSections.getCompound("Behavior"));
        path.load(savedSections.getCompound("PathState"));
        combat.load(savedSections.getCompound("Combat"));
        var value = new AppearanceData();
        value.load(savedSections.getCompound("Appearance"));
        setAppearance(value);
        rebuildGoals();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        // Preserve sections owned by the Forge editor when loading an existing world.
        var sections = savedSections.copy();
        if (!sections.contains("Version")) sections.putInt("Version", 4);
        sections.put("Spawn", spawn.toTag());
        sections.putString("NameVisibility", getNameVisibility().getSerializedName());
        sections.putBoolean("Immovable", isImmovable());
        sections.put("Resistances", StatsData.saveResistances(resistances));
        sections.put("Dialog",dialog.toTag());
        sections.put("Scripts",scripts.toTag());
        sections.put("Quests",questLink.toTag());
        sections.put("BossState",boss.save());
        sections.put("Abilities",abilities.toTag());
        sections.put("Magic",magic.toTag());
        sections.putBoolean("Transient",transientNpc);
        NbtUtil.putPos(sections,"Spawner",spawner); sections.putInt(TAG_RESPAWNS_USED,respawnsUsed);
        sections.putInt("Lived",livedSeconds); sections.putString("SpawnRule",spawnRule); sections.putString("Template",templateId);
        sections.put("Spawn",spawn.toTag());
        sections.put("Extras",extras.toTag());
        sections.put("Memory",memory.save());
        if (giver != null) sections.put("GiverState",giver.save()); else sections.remove("GiverState");
        sections.put("Drops", drops.toTag());
        sections.put("Trades", trades.toTag());
        sections.put("Role", sections.getCompound("Role").merge(role.toTag()));
        sections.put("Faction", faction.toTag());
        sections.put("InventorySettings", inventorySettings.toTag());
        sections.put("Inventory", inventory.save());
        sections.put("ItemUse", itemUser.save());
        if (hire != null) sections.put("Hire", hire.save());
        else sections.remove("Hire");
        sections.put("Behavior", sections.getCompound("Behavior").merge(behavior.toTag()));
        sections.put("PathState", path.toTag());
        sections.put("Combat", sections.getCompound("Combat").merge(combat.toTag()));
        sections.put("Appearance", sections.getCompound("Appearance").merge(appearance.toTag()));
        tag.put("NpcData", sections);
    }

    public static void addClientTicker(Consumer<NpcEntity> ticker) { CLIENT_TICKERS.add(ticker); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && hire != null) com.ksorgh.yblknpc.role.ShipOrders.tick(this);
        if (!level().isClientSide) entityData.set(VISUAL_TARGET, getTarget() == null ? -1 : getTarget().getId());
        if (!level().isClientSide) boss.tick();
        if (!level().isClientSide && tickCount % 20 == 0) {
            if (despawnByRule()) return;
            regenerate();
            com.ksorgh.yblknpc.role.RoleService.tick(this);
            NpcPersonality.tick(this);
            NpcExtras.tick(this,extrasRuntime);
            com.ksorgh.yblknpc.script.ScriptEvents.tick(this);
        }
        if (!level().isClientSide && !isNoAi() && !isFrozen()) itemUser.tick();
        if (level().isClientSide) CLIENT_TICKERS.forEach(ticker -> ticker.accept(this));
    }
    public void setHire(@Nullable HireState state) {
        if (state == null && hire != null && !level().isClientSide)
            com.ksorgh.yblknpc.role.ShipOrders.dismissed(this);
        if (state == null && hire != null && level() instanceof net.minecraft.server.level.ServerLevel serverLevel)
            com.ksorgh.yblknpc.role.Recruiter.release(serverLevel, getUUID());
        hire = state;
    }
    private static boolean samePoints(BehaviorData a, BehaviorData b) {
        if (a.waypoints.size() != b.waypoints.size()) {
            return false;
        }
        for (int i = 0; i < a.waypoints.size(); i++) {
            if (!a.waypoints.get(i).pos.equals(b.waypoints.get(i).pos)) {
                return false;
            }
        }
        return true;
    }
}
