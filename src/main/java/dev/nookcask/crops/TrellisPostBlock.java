package dev.nookcask.crops;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkCrops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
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
 * A vineyard's post, two blocks tall, set at each end of a row (the user, 2026-12-20: 「ブドウの木を植えたら自動的に棒と紐みたい
 * なやつが出てくるのは、ちょっと違う…専用のアイテムを作って、自分で組み立てさせるべき」): wire is strung from one to the next
 * ({@link TrellisWireItem}), and vines are planted along it. The wires that reach it are drawn up to it ({@link Ties}).
 */
public class TrellisPostBlock extends Block {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape POST = Block.column(2.0, 0.0, 16.0);

    public TrellisPostBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(Ties.untied(this.stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, Ties.NORTH, Ties.EAST, Ties.SOUTH, Ties.WEST);
    }

    /** Tied to the wire, or the vine on it, that runs up to it at its own height. */
    private static BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
        return Ties.tie(state, level, pos, (beside, side) -> TrellisWiresBlock.runs(beside, side.getAxis(), state.getValue(HALF)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        return pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context)
                ? connect(this.defaultBlockState(), level, pos) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlockAndUpdate(pos.above(), connect(this.defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER), level, pos.above()));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER
                : Block.canSupportCenter(level, pos.below(), Direction.UP) || below.is(DrinkCrops.SUPPORTS_GRAPEVINES);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (side.getAxis().isHorizontal()) {
            return connect(state, level, pos);
        }
        boolean toOther = side == half.getDirectionToOther();
        if (toOther ? !(neighbourState.is(this) && neighbourState.getValue(HALF) != half) : !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    /** In creative, broken by its top, its foot goes without dropping it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        TrellisWiresBlock.noDropFromFoot(this, level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Ties.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return Ties.mirror(state, mirror);
    }
}
