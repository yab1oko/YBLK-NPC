package com.ksorgh.yblknpc.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.Collection;
import java.util.UUID;

/**
 * What remains of an NPC: its model lying on the ground (drawn from the synced appearance) and, if set so, its drops
 * in a chest-like inventory. Who may loot it is decided here on the server; it vanishes after its time is up
 * (spilling or deleting what is left, as set) or once it was emptied, if set so.
 */
public class CorpseEntity extends Entity {
    public static final int SIZE = 54;
    private static final EntityDataAccessor<CompoundTag> DATA_APPEARANCE =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private final Container items = new Container();
    @Nullable
    private UUID killer;
    private String faction = "";
    private SpawnData.CorpseAccess access = SpawnData.CorpseAccess.ANYONE;
    /** Ticks left before the corpse vanishes; negative = never. */
    private int lifetime = 20 * 300;
    private boolean holdsItems;
    private SpawnData.CorpseLeftovers leftovers = SpawnData.CorpseLeftovers.DROP;
    private boolean removeEmpty = true;
    /** The NPC this was, for the debug wand's list of dead NPCs. */
    @Nullable
    private UUID npc;
    // Client side: the appearance last decoded from the synced tag.
    @Nullable
    private AppearanceData appearance;
    @Nullable
    private NpcEntity puppet;

    public CorpseEntity(EntityType<? extends CorpseEntity> type, Level level) {
        super(type, level);
    }

    /** A corpse of the NPC where it died, taking the given drops if the NPC keeps them in its corpse. */
    public static CorpseEntity create(NpcEntity npc, @Nullable Entity killer, Collection<ItemStack> drops) {
        CorpseEntity corpse = new CorpseEntity(ModEntities.CORPSE.get(), npc.level());
        corpse.moveTo(npc.getX(), npc.getY(), npc.getZ(), npc.yBodyRot, 0.0F);
        corpse.entityData.set(DATA_APPEARANCE, npc.appearance().toTag());
        corpse.setCustomName(Lang.gui("corpse.name", npc.getDisplayName()));
        SpawnData data = npc.spawnData();
        corpse.killer = killer instanceof Player ? killer.getUUID() : null;
        corpse.faction = npc.factionId();
        corpse.access = data.corpseAccess;
        corpse.lifetime = data.corpseDespawn > 0 ? data.corpseDespawn * 20 : -1;
        corpse.holdsItems = data.corpseItems == SpawnData.CorpseItems.CORPSE;
        corpse.leftovers = data.corpseLeftovers;
        corpse.removeEmpty = data.corpseRemoveEmpty;
        corpse.npc = npc.getUUID();
        if (corpse.holdsItems) {
            for (ItemStack stack : drops) {
                corpse.items.addItem(stack);
            }
        }
        return corpse;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_APPEARANCE, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_APPEARANCE.equals(key)) {
            appearance = null;
            puppet = null;
        }
    }

    /** The NPC's look at its death (client side, decoded once). */
    public AppearanceData appearance() {
        if (appearance == null) {
            AppearanceData data = new AppearanceData();
            data.load(entityData.get(DATA_APPEARANCE));
            appearance = data;
        }
        return appearance;
    }

    /** A client-only NPC with the corpse's look, which the corpse renderer draws lying down. */
    @Nullable
    public NpcEntity puppet() {
        if (puppet == null && level().isClientSide) {
            puppet = ModEntities.NPC.get().create(level());
            if (puppet != null) {
                AppearanceData lying = appearance().copy();
                lying.pose = AppearanceData.Pose.LYING;
                lying.customPose = false;
                puppet.setAppearance(lying);
            }
        }
        return puppet;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) {
            setDeltaMovement(getDeltaMovement().add(0.0, -0.04, 0.0));
        }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(0.5, 0.98, 0.5));
        if (onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, -0.5, 0.7));
        }
        if (level().isClientSide) {
            return;
        }
        if (tickCount % 20 == 0 && ownerIsBack()) {
            // The NPC respawned: its old body goes, with what is left in it handled as when its time is up.
            expire();
        } else if (lifetime > 0 && --lifetime == 0) {
            expire();
        } else if (removeEmpty && holdsItems && items.opened && items.isEmpty() && items.viewers == 0) {
            // Looted: gone once it is closed. A corpse that never held anything stays for its time.
            discard();
        }
    }

    /** The corpse vanishes; what it still holds drops or is deleted, as its settings say. */
    private void expire() {
        if (leftovers == SpawnData.CorpseLeftovers.DROP) {
            Containers.dropContents(level(), blockPosition(), items);
        }
        items.clearContent();
        discard();
    }

    /** Whether the NPC this corpse belongs to is alive again (respawned) in any dimension. */
    private boolean ownerIsBack() {
        MinecraftServer server = getServer();
        if (npc == null || server == null) {
            return false;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(npc);
            if (entity instanceof NpcEntity && entity.isAlive()) {
                return true;
            }
        }
        return false;
    }

    /** Seconds before the corpse vanishes, or -1 if it stays until emptied. */
    public int secondsLeft() {
        return lifetime > 0 ? lifetime / 20 : -1;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && npc != null && getServer() != null) {
            NpcRespawns.onCorpseGone(getServer(), npc, getUUID());
        }
        super.remove(reason);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!holdsItems) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!mayLoot(serverPlayer)) {
            serverPlayer.displayClientMessage(Lang.msg("corpse.denied").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider((id, inventory, opener) -> ChestMenu.sixRows(id, inventory, items),
                getDisplayName()));
        return InteractionResult.CONSUME;
    }

    private boolean mayLoot(ServerPlayer player) {
        if (NpcPermissions.canEdit(player)) {
            return true;
        }
        return switch (access) {
            case ANYONE -> true;
            case KILLER -> killer == null || killer.equals(player.getUUID());
            case FACTION -> faction.isEmpty() || Reputation.tier(player, faction).ordinal() >= ReputationTier.FRIENDLY.ordinal();
        };
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_APPEARANCE, tag.getCompound("Appearance"));
        killer = tag.hasUUID("Killer") ? tag.getUUID("Killer") : null;
        faction = NbtUtil.getString(tag, "Faction", "", 64);
        access = NbtUtil.getEnum(tag, "Access", SpawnData.CorpseAccess.ANYONE);
        lifetime = tag.getInt("Lifetime") == 0 ? 1 : tag.getInt("Lifetime");
        holdsItems = tag.getBoolean("HoldsItems");
        leftovers = NbtUtil.getEnum(tag, "Leftovers", SpawnData.CorpseLeftovers.DROP);
        removeEmpty = !tag.contains("RemoveEmpty") || tag.getBoolean("RemoveEmpty");
        items.opened = tag.getBoolean("Opened");
        npc = tag.hasUUID("Npc") ? tag.getUUID("Npc") : null;
        items.fromTag(tag.getList("Items", 10));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Appearance", entityData.get(DATA_APPEARANCE));
        if (killer != null) {
            tag.putUUID("Killer", killer);
        }
        tag.putString("Faction", faction);
        NbtUtil.putEnum(tag, "Access", access);
        tag.putInt("Lifetime", lifetime);
        tag.putBoolean("HoldsItems", holdsItems);
        NbtUtil.putEnum(tag, "Leftovers", leftovers);
        tag.putBoolean("RemoveEmpty", removeEmpty);
        tag.putBoolean("Opened", items.opened);
        if (npc != null) {
            tag.putUUID("Npc", npc);
        }
        tag.put("Items", items.createTag());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    /** The loot, which knows whether someone has it open (an emptied corpse waits until it is closed). */
    private final class Container extends SimpleContainer {
        int viewers;
        boolean opened;

        Container() {
            super(SIZE);
        }

        @Override
        public void startOpen(Player player) {
            viewers++;
            opened = true;
        }

        @Override
        public void stopOpen(Player player) {
            viewers = Math.max(0, viewers - 1);
        }

        @Override
        public boolean stillValid(Player player) {
            return isAlive() && player.distanceToSqr(CorpseEntity.this) < 8.0 * 8.0;
        }
    }
}
