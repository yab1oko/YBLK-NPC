package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;

public final class NoticeBoardBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty PART=IntegerProperty.create("part",0,5);
    public static final BooleanProperty POSTED=BooleanProperty.create("posted");
    public static final IntegerProperty LAYOUT=IntegerProperty.create("layout",0,BoardPaper.LAYOUTS.length-1);
    private static final int CENTER=1;

    public NoticeBoardBlock() {
        this(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().sound(SoundType.WOOD));
    }
    static final com.mojang.serialization.MapCodec<NoticeBoardBlock> CODEC=simpleCodec(NoticeBoardBlock::new);
    @Override public com.mojang.serialization.MapCodec<NoticeBoardBlock> codec() { return CODEC; }
    private NoticeBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH).setValue(PART,CENTER).setValue(POSTED,false).setValue(LAYOUT,0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FACING,PART,POSTED,LAYOUT);
    }

    static boolean isAnchor(BlockState state) {
        return state.getBlock() instanceof NoticeBoardBlock && state.getValue(PART)==CENTER;
    }

    private static BlockPos cell(BlockPos root,Direction face,int part) {
        return root.relative(face.getClockWise(),part%3-1).above(part/3);
    }

    private static BlockPos root(BlockPos pos,BlockState state) {
        int part=state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(),1-part%3).below(part/3);
    }

    private static boolean matches(BlockState state,Direction face,int part) {
        return state.getBlock() instanceof NoticeBoardBlock && state.getValue(FACING)==face && state.getValue(PART)==part;
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return state.getValue(FACING).getAxis()==Direction.Axis.Z ? box(0,0,5,16,16,11) : box(5,0,0,11,16,16);
    }

    private boolean fits(Level world,BlockPos pos,Direction face,Player user) {
        for(int i=0;i<6;i++) {
            BlockPos at=cell(pos,face,i);
            if(world.isOutsideBuildHeight(at) || !world.getWorldBorder().isWithinBounds(at)
                    || (user!=null && !world.mayInteract(user,at)))return false;
            if(i==CENTER)continue;
            if(!world.isEmptyBlock(at) || !world.isUnobstructed(defaultBlockState().setValue(FACING,face),at,CollisionContext.empty()))return false;
        }
        return true;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if(ctx.getPlayer() instanceof ServerPlayer player && !NpcPermissions.canEdit(player))return null;
        Direction face=ctx.getHorizontalDirection().getOpposite();
        return fits(ctx.getLevel(),ctx.getClickedPos(),face,ctx.getPlayer())?defaultBlockState().setValue(FACING,face):null;
    }

    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity by,ItemStack stack) {
        if(!(world instanceof ServerLevel level) || !isAnchor(state))return;
        Direction face=state.getValue(FACING);
        if(!fits(world,pos,face,by instanceof Player player?player:null))return;
        for(int i=0;i<6;i++) if(i!=CENTER)world.setBlock(cell(pos,face,i),state.setValue(PART,i),UPDATE_ALL);
        refresh(level,pos);
        level.scheduleTick(pos,this,PortOffice.get(level).settings(pos).seconds()==0?100:20);
    }

    @Override public void onRemove(BlockState old,Level world,BlockPos pos,BlockState next,boolean moving) {
        if(old.getBlock()!=next.getBlock() && world instanceof ServerLevel level) {
            BlockPos anchor=root(pos,old);
            Direction face=old.getValue(FACING);
            if(isAnchor(old)) {
                PortOffice.get(level).forget(anchor);
                for(int i=0;i<6;i++) if(i!=CENTER) {
                    BlockPos at=cell(anchor,face,i);
                    if(matches(world.getBlockState(at),face,i))world.removeBlock(at,false);
                }
            } else if(matches(world.getBlockState(anchor),face,CENTER)) world.removeBlock(anchor,false);
        }
        super.onRemove(old,world,pos,next,moving);
    }

    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if(!isAnchor(state))return;
        refresh(level,pos);
        level.scheduleTick(pos,this,PortOffice.get(level).settings(pos).seconds()==0?100:20);
    }

    static void refresh(ServerLevel level,BlockPos anchor) {
        BlockState state=level.getBlockState(anchor);
        if(!isAnchor(state))return;
        Direction face=state.getValue(FACING);
        var entries=BoardQuests.posted(level,anchor);
        var office=PortOffice.get(level);
        var config=office.settings(anchor);
        int layout=Math.floorMod(net.minecraft.util.Mth.getSeed(anchor)
            +config.period(level)+config.revision(),BoardPaper.LAYOUTS.length);
        for(int i=0;i<6;i++) {
            BlockPos at=cell(anchor,face,i);
            if(!level.hasChunkAt(at))continue;
            BlockState part=level.getBlockState(at);
            if(!matches(part,face,i))continue;
            int index=5-i;
            var quest=index<entries.size()?entries.get(index):null;
            boolean posted=quest!=null && !office.claimed(level,anchor,quest.id);
            if(part.getValue(POSTED)!=posted || part.getValue(LAYOUT)!=layout)
                level.setBlock(at,part.setValue(POSTED,posted).setValue(LAYOUT,layout),UPDATE_CLIENTS);
        }
    }

    // A slip can straddle two or even four blocks. Resolve against the whole board.
    static int paperAt(Level level,BlockState state,BlockPos anchor,BlockHitResult hit) {
        Direction face=state.getValue(FACING);
        if(hit.getDirection()!=face)return -1;
        Vec3 delta=hit.getLocation().subtract(Vec3.atCenterOf(anchor)).scale(16);
        Direction right=face.getClockWise();
        double u=24+delta.x*right.getStepX()+delta.z*right.getStepZ(), v=8+delta.y;
        for(int i=5;i>=0;i--) {
            BlockPos at=cell(anchor,face,i);
            if(!level.hasChunkAt(at))continue;
            BlockState part=level.getBlockState(at);
            if(matches(part,face,i) && part.getValue(POSTED)
                    && BoardPaper.LAYOUTS[part.getValue(LAYOUT)][i].contains(u,v))return 5-i;
        }
        return -1;
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player user,BlockHitResult hit) {
        if(user instanceof ServerPlayer player) {
            BlockPos anchor=root(pos,state);
            if(!PortOffice.valid(player,anchor))return InteractionResult.FAIL;
            // Expand old single-block installations only if an editor has space to do so.
            if(isAnchor(state) && NpcPermissions.canEdit(player) && world.isEmptyBlock(anchor.above()))
                setPlacedBy(world,anchor,state,player,ItemStack.EMPTY);
            if(player.isShiftKeyDown() && BoardSettings.editable(player,anchor)) {
                BoardSettings.open(player,anchor);
                return InteractionResult.CONSUME;
            }
            int slot=paperAt(world,state,anchor,hit);
            if(slot>=0) {
                if(user.isShiftKeyDown()) {
                    PortOffice.openNote(player,anchor,slot);
                    return InteractionResult.CONSUME;
                }
                String result=BoardQuests.take(player,anchor,slot);
                if("accepted".equals(result))
                    world.playSound(null,pos,SoundEvents.BOOK_PAGE_TURN,SoundSource.BLOCKS,1f,1f);
                player.displayClientMessage(Lang.gui("port."+result),true);
            } else PortOffice.open(player,anchor,"");
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
}
