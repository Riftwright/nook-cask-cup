package dev.nookcask.crops;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A vineyard's wires between two posts ({@link TrellisPostBlock}), two blocks tall as the posts are: the fruiting wire in
 * the lower block, the two the shoots are tied to in the upper. Strung by {@link TrellisWireItem}, walked through, and
 * where vines are planted: a cutting set under them takes their place, the wires drawn in the vine ({@link GrapevineBlock}),
 * and they are there again when the vine is gone. Let go at either end - a post taken away, a length cut - the rest comes
 * down too, as far as the next post or vine.
 */
public class TrellisWiresBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Ticks: more than the server may put off setting a broken vine's wires back (MinecraftServer.shouldRun: four). */
    private static final int LET_GO = 5;
    private static final VoxelShape LOWER_X = Block.box(0, 7.5, 7, 16, 9.5, 9);
    private static final VoxelShape LOWER_Z = Block.box(7, 7.5, 0, 9, 9.5, 16);
    private static final VoxelShape UPPER_X = Block.box(0, 3, 7, 16, 12, 9);
    private static final VoxelShape UPPER_Z = Block.box(7, 3, 0, 9, 12, 16);

    private final Supplier<? extends ItemLike> wire;

    public TrellisWiresBlock(Properties properties, Supplier<? extends ItemLike> wire) {
        super(properties);
        this.wire = wire;
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, HALF);
    }

    /** Whether {@code state} has wires along {@code axis} at this half's height: wires, or a vine on them. */
    public static boolean runs(BlockState state, Direction.Axis axis, DoubleBlockHalf half) {
        return (state.getBlock() instanceof TrellisWiresBlock || state.getBlock() instanceof GrapevineBlock)
                && state.getValue(HALF) == half && state.getValue(AXIS) == axis;
    }

    /** Whether wires at {@code pos} along {@code axis} are held at both ends: by a post, or by what runs on. */
    public static boolean held(LevelReader level, BlockPos pos, Direction.Axis axis, DoubleBlockHalf half) {
        for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
            BlockState next = level.getBlockState(pos.relative(Direction.fromAxisAndDirection(axis, way)));
            if (!runs(next, axis, half) && !(next.getBlock() instanceof TrellisPostBlock && next.getValue(TrellisPostBlock.HALF) == half)) {
                return false;
            }
        }
        return true;
    }

    /** Wires along {@code axis} set at {@code lower} and above it, both halves before either looks to the other. */
    public void string(Level level, BlockPos lower, Direction.Axis axis) {
        BlockState state = this.defaultBlockState().setValue(AXIS, axis);
        level.setBlock(lower.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(lower, state, Block.UPDATE_ALL);
        level.getBlockState(lower.above()).updateNeighbourShapes(level, lower.above(), Block.UPDATE_ALL);
    }

    /** Held still or not is looked at a moment later: a vine broken has its wires set back first ({@link GrapevineBlock}). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (side.getAxis() == state.getValue(AXIS) || side == state.getValue(HALF).getDirectionToOther()) {
            ticks.scheduleTick(pos, this, LET_GO);
        }
        return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        BlockState other = level.getBlockState(pos.relative(half.getDirectionToOther()));
        if (!(other.is(this) && other.getValue(HALF) != half && other.getValue(AXIS) == state.getValue(AXIS))
                || !held(level, pos, state.getValue(AXIS), half)) {
            level.destroyBlock(pos, true);
        }
    }

    /** A vine's cutting is planted in their place; nothing else is set there before they are taken down. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof VineCuttingItem;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        noDropFromFoot(this, level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** In creative, the lower half of {@code block} goes with the upper one broken without dropping it. */
    static void noDropFromFoot(Block block, Level level, BlockPos pos, BlockState state, Player player) {
        BlockState below = level.getBlockState(pos.below());
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER
                && below.is(block) && below.getValue(HALF) == DoubleBlockHalf.LOWER) {
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? x ? LOWER_X : LOWER_Z : x ? UPPER_X : UPPER_Z;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(this.wire.get());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
    }
}
