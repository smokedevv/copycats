package com.copycatsplus.copycats.content.copycat.sliding_door;

import com.copycatsplus.copycats.CCBlockEntityTypes;
import com.copycatsplus.copycats.content.copycat.door.CopycatDoorBlock;
import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.ICopycatBlockEntity;
import com.copycatsplus.copycats.utility.BlockEntityUtils;
import com.copycatsplus.copycats.utility.InteractionUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CopycatSlidingDoorBlock extends SlidingDoorBlock implements ICopycatBlock {

    public static BooleanProperty CT = CopycatDoorBlock.CT;

    public CopycatSlidingDoorBlock(Properties properties, BlockSetType type, boolean folds) {
        super(properties, type, folds);
        registerDefaultState(defaultBlockState().setValue(CT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> pBuilder) {
        super.createBlockStateDefinition(pBuilder.add(CT));
    }

    public static CopycatSlidingDoorBlock metal(Properties properties, boolean folds) {
        return new CopycatSlidingDoorBlock(properties, TRAIN_SET_TYPE.get(), folds);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player != null && (!player.mayBuild() || !level.mayInteract(player, pos)))
            return InteractionResult.PASS;

        BlockPos otherPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
        BlockState otherState = level.getBlockState(otherPos);
        boolean hasOtherHalf = otherState.is(this);
        if (level.isClientSide())
            return InteractionResult.SUCCESS;

        BlockPos removePos = (state.getValue(HALF) == DoubleBlockHalf.UPPER && hasOtherHalf) ? otherPos : pos;
        BlockState removeState = (removePos == pos) ? state : otherState;
        BlockPos pairedPos = (removePos == pos) ? otherPos : pos;

        ICopycatBlockEntity pairedBE = hasOtherHalf ? getCopycatBlockEntity(level, pairedPos) : null;
        ItemStack pairedConsumed = pairedBE != null ? pairedBE.getConsumedItem().copy() : ItemStack.EMPTY;
        if (pairedBE != null && !pairedConsumed.isEmpty()) {
            pairedBE.setConsumedItemInternal(ItemStack.EMPTY);
        }

        UseOnContext targetContext = removePos == pos ? context : new UseOnContext(
                level,
                player,
                context.getHand(),
                context.getItemInHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), removePos, context.isInside())
        );
        InteractionResult result = InteractionUtils.sequential(
                () -> ICopycatBlock.super.onSneakWrenched(removeState, targetContext),
                () -> super.onSneakWrenched(removeState, targetContext)
        );
        if (level.getBlockState(removePos).is(this)) {
            if (pairedBE != null && !pairedConsumed.isEmpty()) {
                pairedBE.setConsumedItemInternal(pairedConsumed);
            }
        } else if (player != null && !player.isCreative() && !pairedConsumed.isEmpty()) {
            player.getInventory().placeItemBackInInventory(pairedConsumed);
        }
        return result;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionUtils.sequential(
                () -> ICopycatBlock.super.onWrenched(state, context),
                () -> super.onWrenched(state, context)
        );
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return InteractionUtils.sequential(
                () -> ICopycatBlock.super.useWithoutItem(state, level, pos, player, hitResult),
                () -> super.useWithoutItem(state, level, pos, player, hitResult)
        );
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return InteractionUtils.sequentialItem(
                () -> ICopycatBlock.super.useItemOn(stack, state, level, pos, player, hand, hitResult),
                () -> super.useItemOn(stack, state, level, pos, player, hand, hitResult)
        );
    }

    @Override
    public InteractionResult toggleCT(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos))
            return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!canToggleCT(state, level, pos))
                return InteractionResult.PASS;
            BlockState newState = state.cycle(CT);
            level.setBlock(pos, newState, 3);
            BlockPos otherPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
            BlockState otherState = level.getBlockState(otherPos);
            if (otherState.is(this)) {
                level.setBlock(otherPos, otherState.setValue(CT, newState.getValue(CT)), 3);
                if (level.getBlockEntity(otherPos) instanceof ICopycatBlockEntity otherBe) {
                    BlockEntityUtils.redraw((BlockEntity) otherBe);
                }
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof ICopycatBlockEntity fbe))
                return InteractionResult.PASS;
            BlockEntityUtils.redraw((BlockEntity) fbe);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Nullable
    @Override
    public BlockState getAcceptedBlockState(Level pLevel, BlockPos pPos, ItemStack item, Direction face) {
        return ICopycatBlock.super.getAcceptedBlockState(pLevel, pPos, item, face);
    }

    @Override
    public void setPlacedBy(Level worldIn, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(worldIn, pos, state, placer, stack);
        ICopycatBlock.super.setPlacedBy(worldIn, pos, state, placer, stack);
    }

    @Override
    public void onRemove(BlockState pState, Level pLevel, BlockPos pPos, BlockState pNewState, boolean pIsMoving) {
        ICopycatBlock.super.onRemove(pState, pLevel, pPos, pNewState, pIsMoving, super::onRemove);
    }

    @Override
    public BlockState playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull Player player) {
        if (player.isCreative()) {
            BlockPos otherPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
            if (level.getBlockState(otherPos).is(this)) {
                ICopycatBlockEntity otherBE = getCopycatBlockEntity(level, otherPos);
                if (otherBE != null) {
                    otherBE.setConsumedItem(ItemStack.EMPTY);
                }
            }
        }
        super.playerWillDestroy(level, pos, state, player);
        ICopycatBlock.super.playerWillDestroy(level, pos, state, player);
        return state;
    }

    @Override
    public boolean isIgnoredConnectivitySide(BlockAndTintGetter reader, BlockState state, Direction face, BlockPos fromPos, @Nullable BlockPos toPos, @Nullable BlockState toState) {
        return true;
    }

    @Override
    public boolean canConnectTexturesToward(BlockAndTintGetter reader, BlockPos fromPos, BlockPos toPos, BlockState state) {
        return false;
    }

    @Override
    public @NotNull BlockState mirror(@NotNull BlockState pState, @NotNull Mirror pMirror) {
        return super.mirror(pState, pMirror);
    }

    @Override
    public @NotNull BlockState rotate(@NotNull BlockState pState, Rotation pRot) {
        return super.rotate(pState, pRot);
    }

    public boolean supportsExternalFaceHiding(BlockState state) {
        return true;
    }

    public boolean hidesNeighborFace(BlockGetter level,
                                     BlockPos pos,
                                     BlockState state,
                                     BlockState neighborState,
                                     Direction dir) {
        BlockPos toPos = pos.relative(dir);
        BlockState toState = level.getBlockState(toPos);
        BlockState material = state.getBlock() instanceof ICopycatBlock
                ? ICopycatBlock.getMaterial(level, pos)
                : state;
        BlockState neighborMaterial = neighborState.getBlock() instanceof ICopycatBlock
                ? ICopycatBlock.getMaterial(level, toPos)
                : neighborState;
        if (AllBlocks.COPYCAT_BASE.has(neighborMaterial) && AllBlocks.COPYCAT_BASE.has(material)) {
            if (dir == Direction.UP && toState.is(this) && toState.getValue(HALF) == DoubleBlockHalf.UPPER) {
                return true;
            }
            if (dir == Direction.DOWN && toState.is(this) && toState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                return true;
            }
        }
        return ICopycatBlock.hidesNeighborFace(level, pos, state, neighborState, dir);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return getBlockEntityType().create(pos, state);
    }

    @Override
    public BlockEntityType<? extends CopycatSlidingDoorBlockEntity> getBlockEntityType() {
        return CCBlockEntityTypes.COPYCAT_SLIDING_DOOR.get();
    }
}
