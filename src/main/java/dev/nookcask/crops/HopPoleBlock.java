package dev.nookcask.crops;

import dev.nookcask.registry.DrinkCrops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import org.jspecify.annotations.Nullable;

/**
 * A hop yard's pole, two blocks tall, set up by hand (the user, 2026-12-21: 「ホップの支柱も自分で組ませて」): a rhizome is
 * planted at its foot ({@link HopRhizomeItem}) and the bine climbs it ({@link HopBineBlock}, which draws the pole and gives
 * it back when it is gone); wire is strung over the tops of a row of them ({@link HopWire}). It stands on farmland
 * without spoiling it, as a crop does.
 */
public class HopPoleBlock extends Block {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape POLE = Block.column(2.0, 0.0, 16.0);

    public HopPoleBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(Ties.untied(this.stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, Ties.NORTH, Ties.EAST, Ties.SOUTH, Ties.WEST);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        return pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context) ? this.defaultBlockState() : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER
                : Block.canSupportCenter(level, pos.below(), Direction.UP) || hopsGrowIn(level, pos.below());
    }

    /** Farmland, or a bed of another mod's that says so (Nookworks' Nourished Soil, tilled). */
    static boolean hopsGrowIn(LevelReader level, BlockPos soil) {
        return DrinkCrops.HOP_BINE.get().defaultBlockState().canSurvive(level, soil.above());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (side.getAxis().isHorizontal()) {
            HopWire.watch(state, ticks, pos, side, this);
            return state;
        }
        DoubleBlockHalf half = state.getValue(HALF);
        boolean toOther = side == half.getDirectionToOther();
        if (toOther ? !(neighbourState.is(this) && neighbourState.getValue(HALF) != half) : !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        HopWire.check(state, level, pos);
    }

    /** Taken down (not planted on): the wire tied to a pole gone just before it falls with it. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!movedByPiston && state.getValue(HALF) == DoubleBlockHalf.UPPER && !HopWire.frame(level.getBlockState(pos))) {
            HopWire.gone(state, level, pos);
        }
    }

    /** A rhizome is planted in its place; nothing else is set there before it is taken down. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof HopRhizomeItem;
    }

    /** In creative, broken by its top, its foot goes without dropping it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        TrellisWiresBlock.noDropFromFoot(this, level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POLE;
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
