package dev.nookcask.machine;


import org.jspecify.annotations.Nullable;

import dev.nookworks.machine.MachineIO;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A drink machine two blocks tall (a Fermentation Tank, a Pot Still): set down, its upper half goes on top; broken at
 * either half, the whole goes, dropping as one. The machine is its lower half's block entity; a click, a pipe or a hopper
 * on the upper half reaches it there, and so do Nookworks' Wrench and Machine Bell ({@link MachineIO.Part}). The upper half holds an empty block entity of its own ({@link UpperHalfBlockEntity}).
 */
public abstract class TallMachineBlock extends DrinkMachineBlock implements MachineIO.Part {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    protected TallMachineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockState extraDefaults(BlockState state) {
        return state.setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    public static boolean upper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** The lower half's place, where the machine is. */
    public static BlockPos base(BlockPos pos, BlockState state) {
        return upper(state) ? pos.below() : pos;
    }

    @Override
    public BlockPos body(BlockState state, BlockPos pos) {
        return base(pos, state);
    }

    @Override
    public @Nullable DrinkMachineBlockEntity machine(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(base(pos, state)) instanceof DrinkMachineBlockEntity machine ? machine : null;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockState upper = state.setValue(HALF, DoubleBlockHalf.UPPER).setValue(RUNNING, false);
        level.setBlock(pos.above(), dev.nookworks.fluid.PipePorts.withPorts(upper, level, pos.above()), Block.UPDATE_ALL);
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        boolean lower = !upper(state);
        if (direction == (lower ? Direction.UP : Direction.DOWN)
                && !(neighborState.is(this) && neighborState.getValue(HALF) != state.getValue(HALF))) {
            return Blocks.AIR.defaultBlockState(); // the other half is gone
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    /** Broken at the top, the machine below drops as if broken itself; the top drops nothing of its own. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && upper(state)) {
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && !upper(lower)) {
                if (!player.preventsBlockDrops() && player.hasCorrectToolForDrops(lower, level, below)) {
                    Block.dropResources(lower, level, below, level.getBlockEntity(below), player, player.getMainHandItem());
                }
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The machine at the lower half; the upper's holds nothing, but is there, as every state of the block needs one. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return upper(state) ? new UpperHalfBlockEntity(pos, state) : this.newMachine(pos, state);
    }

    protected abstract BlockEntity newMachine(BlockPos pos, BlockState state);

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return upper(state) ? null : super.getTicker(level, state, type);
    }

    @Override
    protected boolean isUpper(BlockState state) {
        return upper(state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return upper(state) ? this.upperShape() : this.lowerShape();
    }

    protected abstract VoxelShape lowerShape();

    protected abstract VoxelShape upperShape();

    /** The upper half keeps the lower's facing as it turns: set together whenever the lower changes. */
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!upper(state) && old.is(this) && old.getValue(FACING) != state.getValue(FACING)) {
            BlockState top = level.getBlockState(pos.above());
            if (top.is(this) && upper(top)) {
                level.setBlock(pos.above(), top.setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
            }
        }
    }
}
