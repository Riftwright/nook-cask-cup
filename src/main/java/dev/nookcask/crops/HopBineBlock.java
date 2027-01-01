package dev.nookcask.crops;

import dev.nookcask.registry.DrinkCrops;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Hops: a bine that climbs a Hop Pole set up in farmland ({@link HopPoleBlock}), planted from a rhizome at its foot; it takes
 * the pole's place, draws it, and gives it back - with the wire over its top ({@link HopWire}) - when it is gone.
 * Ages: 0 shoots at the foot of the pole, 1 the bine up the lower block, 2 up the pole, 3 in full leaf to the top with
 * its side arms (where picking leaves it), 4 the burrs - the cones just forming - 5 the cones grown, papery and pale,
 * ready to pick. The lowest leaves are stripped off a grown bine, as growers do.
 */
public class HopBineBlock extends TallPerennialBlock {
    /** The pole, two pixels thick; the bine round it, and grown, its side arms out toward the block's edges. */
    private static final VoxelShape POLE = Block.column(2.0, 0.0, 16.0);
    private static final VoxelShape SHOOTS = Shapes.or(POLE, Block.column(8.0, 0.0, 6.0));
    private static final VoxelShape CLIMBING = Block.column(12.0, 0.0, 16.0);
    private static final VoxelShape GROWN = Block.column(14.0, 0.0, 16.0);

    public HopBineBlock(BlockBehaviour.Properties properties, Growth growth, Supplier<? extends ItemLike> rhizome,
            ResourceKey<LootTable> harvest) {
        super(properties, growth, rhizome, harvest);
        this.registerDefaultState(Ties.untied(this.defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Ties.NORTH, Ties.EAST, Ties.SOUTH, Ties.WEST);
    }

    /** On a hop pole, with its ties; nowhere else ({@link HopRhizomeItem} says so). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState pole = context.getLevel().getBlockState(context.getClickedPos());
        BlockState state = pole.getBlock() instanceof HopPoleBlock ? super.getStateForPlacement(context) : null;
        return state == null ? null : HopWire.held(HopWire.copy(pole, state), context.getLevel(), context.getClickedPos().above());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (side.getAxis().isHorizontal()) {
            HopWire.watch(state, ticks, pos, side, this);
        }
        return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        HopWire.check(state, level, pos);
    }

    /**
     * Gone, its pole stands there again with the wire over it, as soon as both its halves have gone, however it was broken
     * - where the pole may stand; the ties beside it look to their ends only after that ({@link HopWire}).
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (movedByPiston || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return; // (carried off whole, it takes it along)
        }
        HopWire.comingBack(level, pos.above(), true);
        level.getServer().schedule(new TickTask(level.getServer().getTickCount(), () -> {
            HopWire.comingBack(level, pos.above(), false);
            BlockState pole = HopWire.copy(state, DrinkCrops.HOP_POLE.get().defaultBlockState());
            if (!level.isLoaded(pos) || HopWire.frame(level.getBlockState(pos))) {
                return;
            }
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && level.isInsideBuildHeight(pos.above())
                    && pole.canSurvive(level, pos)) {
                level.setBlock(pos.above(), pole.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                level.setBlock(pos, pole, Block.UPDATE_ALL);
                level.getBlockState(pos.above()).updateNeighbourShapes(level, pos.above(), Block.UPDATE_ALL);
                HopWire.lookSoon(level, pos.above(), pole);
            } else { // its soil dug away, or its place taken: the pole falls, as a bare one does
                Block.popResource(level, pos, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
                HopWire.gone(state, level, pos.above());
            }
        }));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Ties.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return Ties.mirror(state, mirror);
    }

    @Override
    protected VoxelShape outline(int age, boolean upper) {
        if (upper && age < 2) {
            return POLE;
        }
        return age >= 3 ? GROWN : age >= 1 || upper ? CLIMBING : SHOOTS;
    }

    @Override
    protected VoxelShape collision(int age, boolean upper) {
        return POLE;
    }
}
