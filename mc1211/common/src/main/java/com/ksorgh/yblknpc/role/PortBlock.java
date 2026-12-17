package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class PortBlock extends HorizontalDirectionalBlock {
    public PortBlock() {
        this(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().sound(SoundType.WOOD));
    }
    static final com.mojang.serialization.MapCodec<PortBlock> CODEC=simpleCodec(PortBlock::new);
    @Override public com.mojang.serialization.MapCodec<PortBlock> codec() { return CODEC; }
    private PortBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if(ctx.getPlayer() instanceof ServerPlayer player && !NpcPermissions.canEdit(player))return null;
        return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return box(4,0,4,12,16,12);
    }
    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity by,ItemStack stack) {
        if(world instanceof ServerLevel sea && by instanceof ServerPlayer player && NpcPermissions.canEdit(player)) {
            String name=stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)?stack.getHoverName().getString():pos.toShortString();
            PortOffice.get(sea).place(pos,name,state.getValue(FACING));
        }
    }
    @Override public void onRemove(BlockState old,Level world,BlockPos pos,BlockState next,boolean moving) {
        if(old.getBlock()!=next.getBlock() && world instanceof ServerLevel sea) PortOffice.get(sea).remove(pos);
        super.onRemove(old,world,pos,next,moving);
    }
    @Override public InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player user,BlockHitResult hit) {
        if(user instanceof ServerPlayer player) {
            var office=PortOffice.get(player.serverLevel());
            if (NpcPermissions.canEdit(player) && player.isShiftKeyDown()) office.toggle(pos,state.getValue(FACING));
            player.displayClientMessage(Lang.gui("port."+office.kind(pos),office.name(pos)),true);
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
}
