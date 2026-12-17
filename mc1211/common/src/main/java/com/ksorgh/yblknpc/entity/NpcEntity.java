package com.ksorgh.yblknpc.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.common.CommonHooks;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.ai.NpcGoals;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.ai.NpcNavigation;
import com.ksorgh.yblknpc.ai.NpcGroundMoveControl;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.data.DialogLinkData;
import com.ksorgh.yblknpc.data.DropsData;
import com.ksorgh.yblknpc.data.InventoryData;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.item.NpcTool;
import com.ksorgh.yblknpc.inventory.NpcEquipmentContainer;
import com.ksorgh.yblknpc.inventory.NpcCurios;
import com.ksorgh.yblknpc.inventory.NpcInventory;
import com.ksorgh.yblknpc.inventory.itemuse.NpcItemUser;
import com.ksorgh.yblknpc.loot.NpcLoot;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.AbilitiesData;
import com.ksorgh.yblknpc.data.ExtrasData;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.QuestLinkData;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.data.ScriptData;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import com.ksorgh.yblknpc.data.StatsData;
import com.ksorgh.yblknpc.migration.LegacyMigration;
import com.ksorgh.yblknpc.registry.ModAttributes;
import com.ksorgh.yblknpc.role.GiverState;
import com.ksorgh.yblknpc.role.HireState;
import com.ksorgh.yblknpc.role.RoleRuntime;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.role.RoleTypes;
import com.ksorgh.yblknpc.script.ScriptEvents;
import com.ksorgh.yblknpc.script.ScriptRuntime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Base NPC. Vanilla state (name, equipment, invulnerability, attributes) is persisted by vanilla code;
 * everything specific to this mod lives in the {@value #TAG_NPC} compound.
 */
public class NpcEntity extends PathfinderMob implements CrossbowAttackMob {
    /** Version of the {@value #TAG_NPC} layout; bump it and migrate in {@link #readAdditionalSaveData} on changes. */
    public static final int DATA_VERSION = 4;

    public static final String TAG_NPC = "NpcData";
    private static final String TAG_VERSION = "Version";
    private static final String TAG_NAME_VISIBILITY = "NameVisibility";
    private static final String TAG_IMMOVABLE = "Immovable";
    private static final String TAG_RESISTANCES = "Resistances";

    private static final EntityDataAccessor<Byte> DATA_NAME_VISIBILITY =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_IMMOVABLE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> DATA_APPEARANCE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> DATA_FACTION =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Long> AUTO_MOTION =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.LONG);
    private final com.ksorgh.yblknpc.script.RoutinePlayer routine = new com.ksorgh.yblknpc.script.RoutinePlayer();

    public long automaticMotion() { return entityData.get(AUTO_MOTION); }

    public void interruptMotion(int ticks) {
        if (level().isClientSide) return;
        routine.interrupt(level().getGameTime() + ticks);
        entityData.set(AUTO_MOTION, 0L);
    }

    private static final EntityDataAccessor<Integer> DATA_GESTURE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
    /** Worn curios, for drawing them on clients. */
    private static final EntityDataAccessor<CompoundTag> DATA_CURIOS =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Transient native animation signal. Synched data also reaches players who start tracking mid-attack. */
    private static final EntityDataAccessor<CompoundTag> DATA_MOB_ATTACK =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DATA_VISUAL_TARGET =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
    private static final String TAG_FACTION = "Faction";
    private static final String TAG_COMBAT = "Combat";
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_INVENTORY_SETTINGS = "InventorySettings";
    private static final String TAG_DROPS = "Drops";
    private static final String TAG_ITEM_USER = "ItemUse";
    private static final String TAG_TRADES = "Trades";
    private static final String TAG_DIALOG = "Dialog";
    private static final String TAG_SCRIPTS = "Scripts";
    private static final String TAG_QUESTS = "Quests";
    private static final String TAG_ROLE = "Role";
    private static final String TAG_HIRE = "Hire";
    private static final String TAG_GIVER = "GiverState";
    private static final String TAG_SPAWNER = "Spawner";
    public static final String TAG_SPAWN = "Spawn";
    public static final String TAG_RESPAWNS_USED = "RespawnsUsed";
    private static final String TAG_LIVED = "Lived";
    private static final String TAG_TEMPLATE = "Template";
    private static final String TAG_SPAWN_RULE = "SpawnRule";
    private static final String TAG_EXTRAS = "Extras";
    private static final String TAG_ABILITIES = "Abilities";
    private static final String TAG_APPEARANCE = "Appearance";
    private static final String TAG_BEHAVIOR = "Behavior";
    private static final String TAG_PATH_STATE = "PathState";
    private static final String TAG_RANGED = "Ranged";
    private static final String TAG_CURIOS = "Curios";
    private static final String TAG_TRANSIENT = "Transient";

    private final List<StatsData.Resistance> resistances = new ArrayList<>();
    // Null only while the Entity constructor runs, which already calls overridden methods such as getDimensions.
    private AppearanceData appearance = new AppearanceData();
    private final com.ksorgh.yblknpc.ai.NpcPathRequests pathRequests = new com.ksorgh.yblknpc.ai.NpcPathRequests(this);

    public com.ksorgh.yblknpc.ai.NpcPathRequests pathRequests() {
        return pathRequests;
    }

    private BehaviorData behavior = new BehaviorData();
    private FactionData factionData = new FactionData();
    private CombatData combat = new CombatData();
    private InventoryData inventorySettings = new InventoryData();
    private final NpcInventory inventory = new NpcInventory(inventorySettings.size);
    private DropsData drops = new DropsData();
    private TradeData trades = new TradeData();
    private DialogLinkData dialog = new DialogLinkData();
    private ScriptData scripts = new ScriptData();
    private QuestLinkData questLink = new QuestLinkData();
    private RoleData role = new RoleData();
    @Nullable
    private HireState hire;
    @Nullable
    private GiverState giverState;
    private final RoleRuntime roleRuntime = new RoleRuntime();
    @Nullable
    private BlockPos spawner;
    private SpawnData spawnData = new SpawnData();
    /** The template this NPC was made from, if any (shown and grouped by the debug wand). */
    private String templateId = "";
    private int respawnsUsed;
    /** Seconds in the world since it (re)appeared, for the lifetime despawn rule. */
    private int livedSeconds;
    /** Seconds without a player in range, for the "no players" despawn rule. */
    private int lonelySeconds;
    /** Taken as the NPC dies, used for its respawn once the body is removed. */
    @Nullable
    private CompoundTag deathSnapshot;
    private Vec3 deathPos = Vec3.ZERO;
    /** The corpse it left as it died, for the debug wand's list of dead NPCs. */
    @Nullable
    private UUID corpseId;
    private Vec3 corpsePos = Vec3.ZERO;
    private String spawnRule = "";
    /** Placed for a while by an addon: never respawns, leaves no corpse and is not listed as dead. */
    private boolean transientNpc;
    private ExtrasData extras = new ExtrasData();
    private final NpcExtras.Runtime extrasRuntime = new NpcExtras.Runtime();
    private AbilitiesData abilities = new AbilitiesData();
    private final ScriptRuntime scriptRuntime = new ScriptRuntime();
    private final NpcItemUser itemUser = new NpcItemUser(this);
    private IItemHandler itemHandler;
    private final PathState pathState = new PathState();
    private final NpcMemory memory = new NpcMemory();
    private com.ksorgh.yblknpc.data.MagicConfigData magic=new com.ksorgh.yblknpc.data.MagicConfigData();
    private CompoundTag magicState=new CompoundTag();
    public com.ksorgh.yblknpc.data.MagicConfigData magic(){return magic;}
    public CompoundTag magicState(){return magicState;}
    public void setMagic(com.ksorgh.yblknpc.data.MagicConfigData value){magic.load(value.toTag());rebuildGoals();}
    private final NpcBoss boss = new NpcBoss(this);
    public NpcBoss boss(){return boss;}
    public NpcMemory memory(){return memory;}
    private final RangedState rangedState = new RangedState();
    private final NpcCurios curios = new NpcCurios();
    // Client side: the worn curios as last synced.
    private List<NpcCurios.Worn> wornCurios = List.of();

    /** Progress along the waypoints; kept apart from the editable behavior so editing restarts it cleanly. */
    @Nullable
    public net.minecraft.world.phys.Vec3 trackedFollowDestination() {
        if (goals().getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).anyMatch(g -> g.getGoal() instanceof com.ksorgh.yblknpc.ai.NpcFollowGoal)) {
            var target = followTarget();
            if (target != null) return com.ksorgh.yblknpc.role.NpcSquads.destination(this, target);
        }
        return null;
    }

    public static final class PathState extends NpcPathState {}

    public NpcEntity(EntityType<? extends NpcEntity> type, Level level) {
        super(type, level);
        moveControl = new NpcGroundMoveControl(this);
        setCanPickUpLoot(false);
        curios.onChange(this::syncCurios);
        // Equipment never drops implicitly; NPC drops are configured explicitly.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        if (!level.isClientSide) {
            rebuildGoals();
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new NpcNavigation(this, level);
    }

    public void resetTemplateEncounter(CompoundTag tag) { boss.resetSnapshot(tag); }

    public boolean isCombatEnemy(LivingEntity other) {
        return com.ksorgh.yblknpc.ai.combat.NpcTargeting.isEnemy(this, other);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_SPEED, 4.0)
                .add(ModAttributes.REGENERATION)
                .add(ModAttributes.ACCURACY);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_NAME_VISIBILITY, (byte) NameVisibility.ALWAYS.ordinal());
        builder.define(DATA_IMMOVABLE, false);
        builder.define(DATA_APPEARANCE, new CompoundTag());
        builder.define(DATA_FACTION, Faction.NEUTRAL);
        builder.define(AUTO_MOTION, 0L);
        builder.define(DATA_GESTURE, 0);
        builder.define(DATA_CURIOS, new CompoundTag());
        builder.define(DATA_MOB_ATTACK, new CompoundTag());
        builder.define(DATA_VISUAL_TARGET, -1);
        builder.define(DATA_ACTIVITY_ANIMATION, "");
    }

    @Nullable
    public LivingEntity visualCombatTarget() {
        if (!level().isClientSide) return getTarget();
        return level().getEntity(entityData.get(DATA_VISUAL_TARGET)) instanceof LivingEntity target ? target : null;
    }

    public CompoundTag mobAttackState() {
        return entityData.get(DATA_MOB_ATTACK).copy();
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<String> DATA_ACTIVITY_ANIMATION = net.minecraft.network.syncher.SynchedEntityData.defineId(NpcEntity.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    public String activityAnimation(){return entityData.get(DATA_ACTIVITY_ANIMATION);}
    public void setActivityAnimation(String animation){if(!level().isClientSide)entityData.set(DATA_ACTIVITY_ANIMATION,animation.length()>256?animation.substring(0,256):animation);}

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
        state.putInt("Serial", entityData.get(DATA_MOB_ATTACK).getInt("Serial") + 1);
        state.putInt("Duration", attack.duration());
        state.putInt("Hit", attack.hitTick());
        state.putByte("Event", attack.entityEvent());
        state.putString("Controller", attack.controller());
        state.putString("Trigger", attack.trigger());
        state.putString("Animation", attack.animation());
        entityData.set(DATA_MOB_ATTACK, state);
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
        CompoundTag state=mobAttackState(); state.putBoolean("Ranged",true); state.putBoolean("Sonic",true); entityData.set(DATA_MOB_ATTACK,state);
    }

    public void cancelModelAttack() {
        if (!level().isClientSide) { CompoundTag state = mobAttackState(); state.putInt("Duration", 0); entityData.set(DATA_MOB_ATTACK, state); }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_APPEARANCE.equals(key) && level().isClientSide) {
            AppearanceData data = new AppearanceData();
            data.load(entityData.get(DATA_APPEARANCE));
            appearance = data;
            refreshDimensions();
        }
        if (DATA_CURIOS.equals(key) && level().isClientSide) {
            wornCurios = NpcCurios.readRenderTag(entityData.get(DATA_CURIOS));
        }
        if (DATA_GESTURE.equals(key) && level().isClientSide) {
            int packed = entityData.get(DATA_GESTURE);
            gesture = NpcGesture.byId((packed >>> 16) & 0xFF);
            gestureLength = Math.max(1, packed & 0xFFFF);
            gestureStart = tickCount;
        }
    }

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

    public AppearanceData appearance() {
        return appearance != null ? appearance : new AppearanceData();
    }

    /** Stores the appearance and sends it to clients; the server keeps only identifiers, never image data. */
    public void setAppearance(AppearanceData data) {
        var previousNavigation = navigation;
        boolean wasAquatic = appearance != null && appearance.mob.enabled && appearance.mob.aquatic;
        if (!level().isClientSide && (!appearance.entityType.equals(data.entityType)
                || !appearance.importedModel.equals(data.importedModel) || !appearance.entityNbt.equals(data.entityNbt)
                || !appearance.animations.attacks.toTag().equals(data.animations.attacks.toTag()))) attackSequence.reset();
        appearance = data.copy();
        if (!level().isClientSide) routine.reset();
        if (!level().isClientSide) {
            if(com.ksorgh.yblknpc.compat.CompatHooks.isLoaded(com.ksorgh.yblknpc.compat.CompatHooks.GECKOLIB))
                com.ksorgh.yblknpc.compat.geckolib.GeckoServerProfiles.capture(this,appearance);
            double min = ServerConfig.MIN_NPC_SCALE.get();
            appearance.scale = (float) Math.max(min, Math.min(Math.max(min, ServerConfig.MAX_NPC_SCALE.get()), appearance.scale));
        }
        entityData.set(DATA_APPEARANCE, appearance.toTag());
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
        var scaled=base.scale(data.scale);
        return scaled.withEyeHeight(getStandingEyeHeight(pose,scaled));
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
    protected void registerGoals() {
        // Goals depend on the NPC's settings, which do not exist yet while the Mob constructor runs this.
    }

    /** Recreates all goals from the current settings; called after loading and after every edit. */
    public void rebuildGoals() {
        if (!level().isClientSide) {
            NpcGoals.rebuild(this);
        }
    }

    public GoalSelector goals() {
        return goalSelector;
    }

    public GoalSelector targets() {
        return targetSelector;
    }

    public BehaviorData behavior() {
        return behavior;
    }

    public void setBehavior(BehaviorData data) {
        BehaviorData previous = behavior;
        behavior = data.copy();
        // Keep the NPC's place on its path unless the path itself changed.
        if (previous == null || previous.pathMode != behavior.pathMode || !samePoints(previous, behavior)
                || behavior.movement != BehaviorData.Movement.PATH) {
            pathState.reset();
        }
        if (behavior.aiDisabled && !level().isClientSide) {
            NpcExtras.removeOwnMount(this);
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
        rebuildGoals();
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

    public PathState pathState() {
        return pathState;
    }

    public FactionData factionData() {
        return factionData;
    }

    public CombatData combat() {
        return combat;
    }

    public void setCombat(CombatData data) {
        combat = data.copy();
        com.ksorgh.yblknpc.ai.combat.NpcCombatRoles.configure(this);
        rangedState.capDelay(level().getGameTime(), combat.rangedCooldown);
        if (!combat.enabled) {
            setTarget(null);
        }
        rebuildGoals();
    }

    public boolean isRetreating() {
        return combat.retreatHealth > 0.0F && getHealth() < getMaxHealth() * combat.retreatHealth;
    }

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

    // ---- ranged weapons ----------------------------------------------------------------------------------------

    /** When the NPC may shoot next, its burst and own reload; kept across goal rebuilds and saved. */
    public RangedState rangedState() {
        return rangedState;
    }

    /**
     * Ammunition for a projectile weapon: a supported projectile in the offhand or the inventory. With infinite ammo
     * a copy is returned (so loading a crossbow does not use it up) and plain arrows are used when there is none.
     */
    @Override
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
            return infinite ? CommonHooks.getProjectile(this, weapon, new ItemStack(Items.ARROW)) : ItemStack.EMPTY;
        }
        return CommonHooks.getProjectile(this, weapon, infinite ? found.copy() : found);
    }

    /** Uses up one piece of ammunition unless ammo is infinite; true if something was consumed. */
    public boolean consumeAmmo(ItemStack ammo) {
        if (inventorySettings.infiniteAmmo || ammo.isEmpty()) {
            return false;
        }
        ammo.shrink(1);
        inventory.setChanged();
        return true;
    }

    /** Uses up one thrown item from the hand unless ammo is infinite. */
    public void consumeHeld(ItemStack stack) {
        if (!inventorySettings.infiniteAmmo) {
            stack.shrink(1);
        }
    }

    // ---- inventory, item use and drops ---------------------------------------------------------------------

    public NpcInventory inventory() {
        return inventory;
    }

    /** The curios the NPC wears, in the slot types players have (see the Curios integration). */
    public NpcCurios curios() {
        return curios;
    }

    /** Client side: the worn curios to draw. */
    public List<NpcCurios.Worn> wornCurios() {
        return wornCurios;
    }

    private void syncCurios() {
        if (!level().isClientSide) {
            entityData.set(DATA_CURIOS, curios.renderTag());
        }
    }

    /** Eating, drinking, blocking and weapon switching. */
    public NpcItemUser itemUser() {
        return itemUser;
    }

    public InventoryData inventorySettings() {
        return inventorySettings;
    }

    public void setInventorySettings(InventoryData data) {
        inventorySettings = data.copy();
        for (ItemStack overflow : inventory.resize(inventorySettings.size)) {
            spawnAtLocation(overflow);
        }
        setCanPickUpLoot(inventorySettings.pickupItems);
        itemHandler = null;
    }

    public DropsData drops() {
        return drops;
    }

    public TradeData trades() {
        return trades;
    }

    public DialogLinkData dialog() {
        return dialog;
    }

    public void setDialog(DialogLinkData data) {
        dialog = data.copy();
    }

    public ScriptData scripts() {
        return scripts;
    }

    public void setScripts(ScriptData data) {
        scripts = data.copy();
        scriptRuntime.reset();
    }

    public ScriptRuntime scriptRuntime() {
        return scriptRuntime;
    }

    public QuestLinkData questLink() {
        return questLink;
    }

    public void setQuestLink(QuestLinkData data) {
        questLink = data.copy();
    }

    public RoleData role() {
        return role;
    }

    /** The role as the editor shows it, with the current employer of a follower. */
    public RoleData roleForEditor() {
        RoleData copy = role.copy();
        copy.hiredBy = hire != null ? hire.ownerName : "";
        return copy;
    }

    public void setRole(RoleData data) {
        if (data.release) {
            setHire(null);
        }
        if (role.type == RoleTypes.BARD) {
            RoleService.stopMusic(this);
        }
        role = data.copy();
        role.hiredBy = "";
        role.release = false;
        if (role.type != RoleTypes.FOLLOWER) {
            setHire(null);
        }
        if (role.type != RoleTypes.RESOURCE_GIVER) {
            giverState = null;
        }
        rebuildGoals();
    }

    /** Shared cooldown and stock of a resource giver. */
    public GiverState giverState() {
        if (giverState == null) {
            giverState = new GiverState();
        }
        return giverState;
    }

    @Nullable
    public HireState hire() {
        return hire;
    }

    public void setHire(@Nullable HireState state) {
        if (state == null && hire != null && !level().isClientSide)
            com.ksorgh.yblknpc.role.ShipOrders.dismissed(this);
        if (state == null && hire != null && level() instanceof net.minecraft.server.level.ServerLevel serverLevel)
            com.ksorgh.yblknpc.role.Recruiter.release(serverLevel, getUUID());
        hire = state;
    }

    /** The employer of a hired NPC, if online in the same world. */
    @Nullable
    public Player hireOwner() {
        if (hire == null || getServer() == null) {
            return null;
        }
        Player owner = getServer().getPlayerList().getPlayer(hire.owner);
        return owner != null && owner.level() == level() && !owner.isSpectator() ? owner : null;
    }

    public RoleRuntime roleRuntime() {
        return roleRuntime;
    }

    /** The spawner block that made this NPC, if any. */
    @Nullable
    public BlockPos spawner() {
        return spawner;
    }

    public String templateId() {
        return templateId;
    }

    public void setTemplateId(String id) {
        templateId = id;
    }

    public SpawnData spawnData() {
        return spawnData;
    }

    public void setSpawnData(SpawnData data) {
        spawnData = data;
        lonelySeconds = 0;
    }

    public int respawnsUsed() {
        return respawnsUsed;
    }

    public void resetLifetime() {
        livedSeconds = 0;
        lonelySeconds = 0;
    }

    public void setSpawner(@Nullable BlockPos pos) {
        spawner = pos;
    }

    /** The natural spawn rule that made this NPC; empty if it was placed. */
    public String spawnRule() {
        return spawnRule;
    }

    /** Whether the NPC was placed for a while by an addon (see {@link com.ksorgh.yblknpc.api.NpcApi#spawnFromTemplate}). */
    public boolean isTransient() {
        return transientNpc;
    }

    public void setTransient(boolean value) {
        transientNpc = value;
    }

    public void setSpawnRule(String id) {
        spawnRule = id;
    }

    public ExtrasData extras() {
        return extras;
    }

    public void setExtras(ExtrasData data) {
        extras = data.copy();
        if (!level().isClientSide) {
            if (extras.mounted) {
                NpcExtras.updateMount(this);
            } else {
                NpcExtras.removeOwnMount(this);
            }
        }
    }

    public AbilitiesData abilities() {
        return abilities;
    }

    public void setAbilities(AbilitiesData data) {
        abilities = data.copy();
        rebuildGoals();
    }

    @Override
    @Nullable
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
    @Nullable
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

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) {
            // Before the drops leave the inventory, so a respawned NPC comes back equipped.
            if (!isRemoved() && !dead) {
                deathSnapshot = NpcRespawns.snapshot(this);
                deathPos = position();
            }
            NpcExtras.removeOwnMount(this);
            if (FileKind.isFileId(extras.deathSound)) {
                ServerSounds.play(this, extras.deathSound, getSoundSource(), getSoundVolume(), getVoicePitch());
            }
        }
        super.die(source);
    }

    /** Remembers the corpse this NPC just left. */
    public void setCorpse(CorpseEntity corpse) {
        corpseId = corpse.getUUID();
        corpsePos = corpse.position();
    }

    /** The movement mode in effect: a hired NPC follows its orders instead of its own behavior. */
    public BehaviorData.Movement movement() {
        if (hire != null) {
            return hire.order == HireState.Order.FOLLOW ? BehaviorData.Movement.FOLLOW : BehaviorData.Movement.STAND;
        }
        var scheduled=com.ksorgh.yblknpc.ai.NpcScheduleGoal.active(this);
        return scheduled==null?behavior.movement:scheduled.activity==com.ksorgh.yblknpc.data.ScheduleData.Activity.PATROL?BehaviorData.Movement.PATH:BehaviorData.Movement.STAND;
    }

    /** Where the NPC belongs: the post it was ordered to, or its home. */
    @Nullable
    public BlockPos post() {
        var scheduled=com.ksorgh.yblknpc.ai.NpcScheduleGoal.active(this);
        return hire != null && hire.order != HireState.Order.FOLLOW ? hire.post : scheduled!=null?scheduled.point:behavior.home;
    }

    public float postYaw() {
        return hire != null && hire.order != HireState.Order.FOLLOW ? hire.postYaw : behavior.homeYaw;
    }

    /** Edited offers keep the sales counter of offers that did not change, so editing does not restock everything. */
    public void sectionEdited(String id, CompoundTag before, CompoundTag after) { boss().edited(id, before, after); }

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
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).getItem() instanceof NpcTool) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            NpcInteraction.interact(serverPlayer, this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    public void setDrops(DropsData data) {
        drops = data.copy();
    }

    @Override
    protected void completeUsingItem() {
        ItemStack used = getUseItem().copy();
        InteractionHand hand = getUsedItemHand();
        super.completeUsingItem();
        if (!level().isClientSide) {
            FoodProperties food = used.getFoodProperties(this);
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
    protected void pickUpItem(ItemEntity itemEntity) {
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
                    spawnAtLocation(CompatHooks.cleanDroppedItem(stack));
                    setItemSlot(slot, ItemStack.EMPTY);
                }
            }
        }
        if (drops.dropEquipment && !curios.isEmpty()) {
            CompatHooks.dropCurios(this, source, looting, recentlyHit);
        }
        if (drops.dropInventory) {
            for (int i = 0; i < inventory.activeSize(); i++) {
                ItemStack stack = inventory.removeItemNoUpdate(i);
                if (!stack.isEmpty() && !EnchantmentHelper.has(stack,net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    spawnAtLocation(CompatHooks.cleanDroppedItem(stack));
                }
            }
        }
    }

    @Override
    protected int getBaseExperienceReward() {
        return drops.experience;
    }

    /** Exposes the hands, armor and inventory as an item handler, e.g. for mods that look for ammunition there. */
    public IItemHandler inventoryHandler() {
        if(itemHandler==null) {
            IItemHandlerModifiable equipment = new InvWrapper(new NpcEquipmentContainer(this));
            IItemHandlerModifiable bag = new RangedWrapper(new InvWrapper(inventory), 0, inventory.activeSize());
            itemHandler = new CombinedInvWrapper(equipment, bag);
        }
        return itemHandler;
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        // The renderer derives the charging pose from the item being used.
    }


    @Override
    public void onCrossbowAttackPerformed() {
        noActionTime = 0;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        performCrossbowAttack(this, velocity);
    }

    /** Faction id; also available on clients (for name colors). */
    public String factionId() {
        return entityData.get(DATA_FACTION);
    }

    public void setFactionData(FactionData data) {
        factionData = data.copy();
        entityData.set(DATA_FACTION, factionData.faction);
        rebuildGoals();
    }

    /** Who the NPC walks after in "follow" mode: the named player, or the nearest one if no name is set. */
    @Nullable
    public LivingEntity followTarget() {
        if (movement() != BehaviorData.Movement.FOLLOW) {
            return null;
        }
        if (hire != null) {
            var leader=com.ksorgh.yblknpc.role.NpcSquads.leader(this);return leader==null?hireOwner():leader;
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

    public double formationSpacing() { return role.formationSpacing; }

    public float followDistance() {
        return behavior.followDistance;
    }

    public boolean followTeleports() {
        return hire != null ? role.hireTeleport : behavior.followTeleport;
    }

    private void ensureHome() {
        if (behavior.home == null) {
            behavior.home = blockPosition();
            behavior.homeYaw = getYRot();
        }
    }

    @Override
    @Nullable
    @SuppressWarnings("deprecation") // Forge deprecates calling it directly; overriding is the intended use.
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData spawnData) {
        // The super call is required (Forge records the spawn type there), but its per-spawn randomness is undone:
        // an NPC keeps exactly the configured stats and is right-handed.
        AttributeInstance followRange = getAttribute(Attributes.FOLLOW_RANGE);
        Set<AttributeModifier> modifiersBefore = followRange != null ? followRange.getModifiers() : Set.of();
        spawnData = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (followRange != null) {
            for (AttributeModifier modifier : followRange.getModifiers()) {
                if (!modifiersBefore.contains(modifier)) {
                    followRange.removeModifier(modifier);
                }
            }
        }
        setLeftHanded(false);
        ensureHome();

        if (!hasCustomName()) {
            setCustomName(Component.translatable("entity.yblk_npc.npc.default_name"));
        }
        setHealth(getMaxHealth());
        return spawnData;
    }

    /** Client-side ticking of optional mods (Better Combat's animation player); set by their client setup. */
    private static Consumer<NpcEntity> clientTicker = npc -> {
    };

    public static void addClientTicker(Consumer<NpcEntity> ticker) {
        clientTicker = clientTicker.andThen(ticker);
    }

    @Override
    public void rideTick() {
        super.rideTick();
        com.ksorgh.yblknpc.role.ShipOrders.seatedPose(this);
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide && hire != null) com.ksorgh.yblknpc.role.ShipOrders.tick(this);
        // Only Monster does this by default; without it swing() never shows the arm swing.
        updateSwingTime();
        if (level().isClientSide) {
            clientTicker.accept(this);
        }
        super.aiStep();
        if (!level().isClientSide) {
            long next = routine.tick(this);
            if (next != automaticMotion()) entityData.set(AUTO_MOTION, next);
        }
        if (!level().isClientSide) {
            LivingEntity target = getTarget();
            entityData.set(DATA_VISUAL_TARGET, target != null && target.isAlive() ? target.getId() : -1);
        }
        if (!level().isClientSide && isAlive() && behavior.aiDisabled) {
            // After the look control, which would reset the pitch every tick.
            holdFixedLook();
        }
        if (!level().isClientSide && isAlive()) {
            if (!behavior.aiDisabled) {
                itemUser.tick();
            }
            CompatHooks.tickCurios(this);
            boss.tick();
            if (tickCount % 20 == 0) {
                regenerate();
                ensureHome();
                ScriptEvents.tick(this);
                RoleService.tick(this);
                NpcPersonality.tick(this);
                NpcExtras.tick(this, extrasRuntime);
            }
        }
    }

    /** Ground travel follows MoveControl yaw. Looking at someone can turn the head independently. */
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

    /** With the AI off, the NPC keeps looking in its set direction. */
    private void holdFixedLook() {
        setYRot(behavior.lookYaw);
        yRotO = behavior.lookYaw;
        setYBodyRot(behavior.lookYaw);
        setYHeadRot(behavior.lookYaw);
        setXRot(behavior.lookPitch);
        xRotO = behavior.lookPitch;
    }

    /** Neither moved by itself nor by others: immovable, or the AI is off. */
    public boolean isFrozen() {
        return isImmovable() || behavior.aiDisabled;
    }

    private void regenerate() {
        float amount = (float) getAttributeValue(ModAttributes.REGENERATION);
        if (amount > 0.0F && getHealth() < getMaxHealth()) {
            heal(amount);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        pathRequests.tickPendingScript();
        NpcExtras.driveMount(this);
        if (isFrozen()) {
            getNavigation().stop();
        }
    }

    /** Sits in a saddle like a player does. */
    @Override
    public net.minecraft.world.phys.Vec3 getVehicleAttachmentPoint(Entity vehicle) {
        return new net.minecraft.world.phys.Vec3(0,0.35 * appearance().scale,0);
    }

    @Override
    public void startSeenByPlayer(net.minecraft.server.level.ServerPlayer player){super.startSeenByPlayer(player);boss.track(player);}

    @Override
    public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer player){super.stopSeenByPlayer(player);boss.untrack(player);}

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            if (reason.shouldDestroy() && hire != null && hire.captainShip != null)
                com.ksorgh.yblknpc.role.ShipOrders.dismissed(this);
            if (reason.shouldDestroy() && level() instanceof net.minecraft.server.level.ServerLevel serverLevel)
                com.ksorgh.yblknpc.role.Recruiter.release(serverLevel, getUUID());
            boss.close();
            RoleService.stopMusic(this);
            if (reason == RemovalReason.DISCARDED) {
                // Deleted or despawned: its mount goes too (a changed dimension or unloaded chunk keeps it).
                NpcExtras.removeOwnMount(this);
            }
            if (reason == RemovalReason.KILLED && deathSnapshot != null && !transientNpc) {
                NpcRespawns.onDied(this, deathSnapshot, deathPos, corpseId, corpsePos);
            }
            deathSnapshot = null;
        }
        super.remove(reason);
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

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return !isFrozen() && super.isPushedByFluid(type);
    }

    @Override
    protected int decreaseAirSupply(int amount) {
        return appearance != null && appearance.mob.enabled && appearance.mob.aquatic ? getMaxAirSupply() : super.decreaseAirSupply(amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !(appearance != null && appearance.mob.enabled && appearance.mob.flying)
                && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return !isFrozen() && super.canRide(vehicle);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    /**
     * Naturally spawned NPCs leave once no player is within 128 blocks; placed ones stay unless their despawn rule
     * (Spawn &amp; Respawn tab) says otherwise.
     */
    @Override
    public void checkDespawn() {
        if (!spawnRule.isEmpty()) {
            Player nearest = level().getNearestPlayer(this, -1.0);
            if (nearest == null || nearest.distanceToSqr(this) > 128.0 * 128.0) {
                discard();
                return;
            }
        }
        if (!level().isClientSide && tickCount % 20 == 0 && despawnByRule()) {
            return;
        }
        super.checkDespawn();
    }

    /** Checked once a second; true if the NPC left. */
    private boolean despawnByRule() {
        livedSeconds++;
        switch (spawnData.despawn) {
            case NEVER -> {
                return false;
            }
            case NO_PLAYERS -> {
                lonelySeconds = level().getNearestPlayer(this, spawnData.despawnRange) == null ? lonelySeconds + 1 : 0;
                // A grace period, so walking a little out of range does not make it vanish.
                if (lonelySeconds < 30) {
                    return false;
                }
            }
            case LIFETIME -> {
                if (livedSeconds < spawnData.lifetime) {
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

    private float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        if (appearance != null && appearance.mob.enabled) return Math.min(dimensions.height(), appearance.mob.eyeHeight * appearance.scale);
        // Player proportions (1.62 of 1.8) for humanoid models; the vanilla default ratio for disguises.
        boolean disguised = appearance != null && appearance.disguiseType() != null;
        return dimensions.height() * (disguised ? 0.85F : 0.9F);
    }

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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        CompoundTag npc = new CompoundTag();
        npc.putInt(TAG_VERSION, DATA_VERSION);
        npc.putString(TAG_NAME_VISIBILITY, getNameVisibility().getSerializedName());
        npc.putBoolean(TAG_IMMOVABLE, isImmovable());
        npc.put(TAG_RESISTANCES, StatsData.saveResistances(resistances));
        npc.put(TAG_APPEARANCE, appearance().toTag());
        npc.put(TAG_BEHAVIOR, behavior.toTag());
        npc.put(TAG_FACTION, factionData.toTag());
        npc.put(TAG_COMBAT, combat.toTag());
        npc.put(TAG_INVENTORY_SETTINGS, inventorySettings.toTag());
        npc.put(TAG_INVENTORY, inventory.save());
        npc.put(TAG_DROPS, drops.toTag());
        npc.put(TAG_TRADES, trades.toTag());
        npc.put(TAG_DIALOG, dialog.toTag());
        npc.put(TAG_SCRIPTS, scripts.toTag());
        npc.put(TAG_QUESTS, questLink.toTag());
        npc.put(TAG_ROLE, role.toTag());
        if (hire != null) {
            npc.put(TAG_HIRE, hire.save());
        }
        if (giverState != null && role.type == RoleTypes.RESOURCE_GIVER) {
            npc.put(TAG_GIVER, giverState.save());
        }
        NbtUtil.putPos(npc, TAG_SPAWNER, spawner);
        npc.put(TAG_SPAWN, spawnData.toTag());
        npc.putInt(TAG_RESPAWNS_USED, respawnsUsed);
        npc.putInt(TAG_LIVED, livedSeconds);
        if (!templateId.isEmpty()) {
            npc.putString(TAG_TEMPLATE, templateId);
        }
        if (!spawnRule.isEmpty()) {
            npc.putString(TAG_SPAWN_RULE, spawnRule);
        }
        npc.put(TAG_EXTRAS, extras.toTag());
        npc.put(TAG_ABILITIES, abilities.toTag());
        npc.put(TAG_ITEM_USER, itemUser.save());
        npc.put(TAG_PATH_STATE, pathState.toTag());
        npc.put("Memory",memory.save());
        npc.put("Magic",magic.toTag());npc.put("MagicState",magicState.copy());
        npc.put("BossState",boss.save());
        npc.put(TAG_RANGED, rangedState.save(level().getGameTime()));
        if (!curios.isEmpty()) {
            npc.put(TAG_CURIOS, curios.save());
        }
        if (transientNpc) {
            npc.putBoolean(TAG_TRANSIENT, true);
        }
        tag.put(TAG_NPC, npc);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // NPCs from before the rename keep the old default name key, which no language file has any more.
        if (getCustomName() != null && getCustomName().getContents() instanceof TranslatableContents contents
                && contents.getKey().equals(LegacyMigration.oldKey(StatsData.DEFAULT_NAME_KEY))) {
            setCustomName(Component.translatable(StatsData.DEFAULT_NAME_KEY));
        }
        // A missing compound (plain /summon) yields an empty tag, i.e. defaults for every field.
        CompoundTag npc = tag.getCompound(TAG_NPC);
        setNameVisibility(NameVisibility.byName(npc.getString(TAG_NAME_VISIBILITY)));
        setImmovable(npc.getBoolean(TAG_IMMOVABLE));
        setResistances(StatsData.loadResistances(npc, TAG_RESISTANCES));
        AppearanceData loadedAppearance = new AppearanceData();
        loadedAppearance.load(npc.getCompound(TAG_APPEARANCE));
        setAppearance(loadedAppearance);
        BehaviorData loadedBehavior = new BehaviorData();
        loadedBehavior.load(npc.getCompound(TAG_BEHAVIOR));
        behavior = loadedBehavior;
        pathState.load(npc.getCompound(TAG_PATH_STATE));
        memory.load(npc.getCompound("Memory"));
        magic.load(npc.getCompound("Magic"));magicState=npc.getCompound("MagicState").copy();
        boss.load(npc.getCompound("BossState"));
        FactionData loadedFaction = new FactionData();
        loadedFaction.load(npc.getCompound(TAG_FACTION));
        factionData = loadedFaction;
        entityData.set(DATA_FACTION, factionData.faction);
        CombatData loadedCombat = new CombatData();
        loadedCombat.load(npc.getCompound(TAG_COMBAT));
        combat = loadedCombat;
        rangedState.load(npc.getCompound(TAG_RANGED), level().getGameTime());
        InventoryData loadedInventory = new InventoryData();
        loadedInventory.load(npc.getCompound(TAG_INVENTORY_SETTINGS));
        inventory.load(npc.getCompound(TAG_INVENTORY));
        setInventorySettings(loadedInventory);
        DropsData loadedDrops = new DropsData();
        loadedDrops.load(npc.getCompound(TAG_DROPS));
        drops = loadedDrops;
        TradeData loadedTrades = new TradeData();
        loadedTrades.load(npc.getCompound(TAG_TRADES));
        trades = loadedTrades;
        DialogLinkData loadedDialog = new DialogLinkData();
        loadedDialog.load(npc.getCompound(TAG_DIALOG));
        dialog = loadedDialog;
        ScriptData loadedScripts = new ScriptData();
        loadedScripts.load(npc.getCompound(TAG_SCRIPTS));
        setScripts(loadedScripts);
        QuestLinkData loadedQuests = new QuestLinkData();
        loadedQuests.load(npc.getCompound(TAG_QUESTS));
        questLink = loadedQuests;
        RoleData loadedRole = new RoleData();
        loadedRole.load(npc.getCompound(TAG_ROLE));
        role = loadedRole;
        hire = role.type == RoleTypes.FOLLOWER ? HireState.load(npc.getCompound(TAG_HIRE)) : null;
        giverState = role.type == RoleTypes.RESOURCE_GIVER && npc.contains(TAG_GIVER) ? GiverState.load(npc.getCompound(TAG_GIVER)) : null;
        spawner = NbtUtil.getPos(npc, TAG_SPAWNER);
        SpawnData loadedSpawn = new SpawnData();
        loadedSpawn.load(npc.getCompound(TAG_SPAWN));
        if (npc.getInt(TAG_VERSION) < 2 && npc.getCompound(TAG_DROPS).contains("Corpse")) {
            // Version 1 kept the corpse settings with the drops.
            loadedSpawn.loadCorpse(npc.getCompound(TAG_DROPS));
        }
        spawnData = loadedSpawn;
        respawnsUsed = Math.max(0, npc.getInt(TAG_RESPAWNS_USED));
        livedSeconds = Math.max(0, npc.getInt(TAG_LIVED));
        templateId = NbtUtil.getString(npc, TAG_TEMPLATE, "", 64);
        spawnRule = NbtUtil.getString(npc, TAG_SPAWN_RULE, "", 16);
        transientNpc = npc.getBoolean(TAG_TRANSIENT);
        ExtrasData loadedExtras = new ExtrasData();
        loadedExtras.load(npc.getCompound(TAG_EXTRAS));
        extras = loadedExtras;
        AbilitiesData loadedAbilities = new AbilitiesData();
        loadedAbilities.load(npc.getCompound(TAG_ABILITIES));
        abilities = loadedAbilities;
        itemUser.load(npc.getCompound(TAG_ITEM_USER));
        curios.load(npc.getList(TAG_CURIOS, Tag.TAG_COMPOUND));
        com.ksorgh.yblknpc.ai.combat.NpcCombatRoles.restore(this);
        if (npc.getInt(TAG_VERSION) < 3) {
            // Version 1.0 kept curios in a Curios inventory of the NPC type, which no longer exists.
            curios.importCuriosInventory(tag.getCompound("ForgeCaps"));
        }
        rebuildGoals();
    }

    /** The hand holding this exact stack. */
    public InteractionHand handHolding(ItemStack stack) {
        return getMainHandItem() == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }
}
