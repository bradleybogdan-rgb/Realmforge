package com.bannerclaim;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * A self-contained 3x3 large questboard using the supplied spruce model and textures.
 * The nine parts are just block states; there are no ticking block entities or renderers.
 */
public final class NoticeBoardBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<NoticeBoardBlock> CODEC = simpleCodec(NoticeBoardBlock::new);

    @Override
    public MapCodec<NoticeBoardBlock> codec() {
        return CODEC;
    }

    public static final EnumProperty<NoticeBoardPart> PART = EnumProperty.create("part", NoticeBoardPart.class);
    private static final ThreadLocal<Boolean> DISMANTLING = ThreadLocal.withInitial(() -> false);

    public NoticeBoardBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(PART, NoticeBoardPart.BOTTOM_LEFT));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    public static BlockPos segmentPosition(BlockPos origin, Direction facing, NoticeBoardPart part) {
        return origin.relative(facing.getClockWise(), part.column).above(part.height);
    }

    public static BlockPos origin(BlockPos segment, BlockState state) {
        NoticeBoardPart part = state.getValue(PART);
        return segment.below(part.height)
            .relative(state.getValue(FACING).getClockWise().getOpposite(), part.column);
    }

    /** No overwriting villagers' crops, paths or buildings; all three columns must stand on solid ground. */
    public static boolean clearForPlacement(LevelReader level, BlockPos root, Direction facing) {
        for (NoticeBoardPart part : NoticeBoardPart.values()) {
            BlockPos target = segmentPosition(root, facing, part);
            if (target.getY() < level.getMinBuildHeight() || target.getY() >= level.getMaxBuildHeight()
                || !level.getBlockState(target).canBeReplaced()) return false;
        }
        for (int column = 0; column < 3; column++) {
            BlockPos foot = root.relative(facing.getClockWise(), column).below();
            if (!level.getBlockState(foot).isFaceSturdy(level, foot, Direction.UP)) return false;
        }
        return true;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return clearForPlacement(context.getLevel(), context.getClickedPos(), facing)
            ? defaultBlockState().setValue(FACING, facing).setValue(PART, NoticeBoardPart.BOTTOM_LEFT) : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos origin, BlockState state,
                                      LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, origin, state, placer, stack);
        for (NoticeBoardPart part : NoticeBoardPart.values()) {
            if (part == NoticeBoardPart.BOTTOM_LEFT) continue;
            level.setBlock(segmentPosition(origin, state.getValue(FACING), part),
                state.setValue(PART, part), Block.UPDATE_ALL);
        }
    }

    /** Used for safe, bounded placement next to existing village meeting bells. */
    public static boolean placeVillageBoard(ServerLevel level, BlockPos root, Direction facing) {
        if (!clearForPlacement(level, root, facing)) return false;
        BlockState base = NoticeBoardBlocks.NOTICE_BOARD.get().defaultBlockState().setValue(FACING, facing);
        // A new board is written only when the entire footprint passed checks.
        for (NoticeBoardPart part : NoticeBoardPart.values()) {
            level.setBlock(segmentPosition(root, facing, part), base.setValue(PART, part), Block.UPDATE_ALL);
        }
        return true;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        NoticeBoardPart part = state.getValue(PART);
        // Conservative collision for the imported questboard: a thin vertical board.
        // Its decorative mesh remains visual-only, avoiding invisible full-block barriers.
        VoxelShape north = Block.box(0, 0, 12, 16, 16, 16);
        // The visual model is rotated by the blockstates file. Shape is conservative
        // for all orientations and never occludes the entire lower walk-through space.
        if (state.getValue(FACING).getAxis() == Direction.Axis.X) {
            // Rotate shape geometry to match east/west facing states.
            VoxelShape rotated = Shapes.empty();
            for (var aabb : north.toAabbs()) rotated = Shapes.or(rotated,
                Block.box(aabb.minZ * 16, aabb.minY * 16, (1 - aabb.maxX) * 16,
                    aabb.maxZ * 16, aabb.maxY * 16, (1 - aabb.minX) * 16));
            return rotated;
        }
        return north;
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer)
            WorldChronicle.openNoticeBoard(serverPlayer, serverLevel, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                                       BlockPos pos, Player player, InteractionHand hand,
                                                       BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer)
            WorldChronicle.openNoticeBoard(serverPlayer, serverLevel, pos);
        return ItemInteractionResult.SUCCESS;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
                                     BlockState newState, boolean isMoving) {
        // Breaking any segment takes down the entire board, but only the broken
        // segment drops an item (the others are removed without destroyBlock).
        if (!state.is(newState.getBlock()) && !DISMANTLING.get()) {
            DISMANTLING.set(true);
            try {
                BlockPos origin = origin(pos, state);
                for (NoticeBoardPart part : NoticeBoardPart.values()) {
                    BlockPos other = segmentPosition(origin, state.getValue(FACING), part);
                    if (other.equals(pos)) continue;
                    BlockState otherState = level.getBlockState(other);
                    if (otherState.is(this) && otherState.getValue(FACING) == state.getValue(FACING)
                        && otherState.getValue(PART) == part)
                        level.setBlock(other, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            } finally { DISMANTLING.set(false); }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
