package com.ksorgh.yblknpc.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.registry.ModBlockEntities;
import com.ksorgh.yblknpc.util.NpcPermissions;

/** The NPC spawner: right-click to configure (editors only). Unbreakable in survival, like a command block. */
public class NpcSpawnerBlock extends BaseEntityBlock {
    public static final String CHANNEL_OPEN = "spawner_open";
    public static final String CHANNEL_SAVE = "spawner_save";
    public static final String CHANNEL_CLEAR = "spawner_clear";

    static final com.mojang.serialization.MapCodec<NpcSpawnerBlock> CODEC=simpleCodec(NpcSpawnerBlock::new);
    @Override public com.mojang.serialization.MapCodec<NpcSpawnerBlock> codec() { return CODEC; }
    public NpcSpawnerBlock(Properties properties) {
        super(properties);
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_SAVE, (player, tag) -> {
            NpcSpawnerBlockEntity spawner = find(player, tag);
            if (spawner != null) {
                spawner.applyConfig(tag.getCompound("Config"));
            }
        });
        NbtTransfer.registerServer(CHANNEL_CLEAR, (player, tag) -> {
            NpcSpawnerBlockEntity spawner = find(player, tag);
            if (spawner != null) {
                spawner.spawned().forEach(NpcEntity::discard);
            }
        });
    }

    @Nullable
    private static NpcSpawnerBlockEntity find(ServerPlayer player, CompoundTag tag) {
        BlockPos pos = BlockPos.of(tag.getLong("Pos"));
        if (!NpcPermissions.canEdit(player) || !player.level().isLoaded(pos)) {
            return null;
        }
        return player.level().getBlockEntity(pos) instanceof NpcSpawnerBlockEntity spawner && spawner.canReach(player) ? spawner : null;
    }

    @Override
    @SuppressWarnings("deprecation") // Deprecated for callers; overriding is the intended use.
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(serverPlayer);
            return InteractionResult.FAIL;
        }
        if (level.getBlockEntity(pos) instanceof NpcSpawnerBlockEntity spawner) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Pos", pos.asLong());
            tag.put("Config", spawner.config());
            tag.putInt("Alive", spawner.spawned().size());
            tag.put("Templates", NpcTemplates.indexList(serverPlayer.server));
            NbtTransfer.sendToPlayer(serverPlayer, CHANNEL_OPEN, tag);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NpcSpawnerBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.NPC_SPAWNER.get(), NpcSpawnerBlockEntity::serverTick);
    }
}
