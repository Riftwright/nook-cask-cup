package dev.nookcask.crops;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkCrops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A grapevine trained as most vineyards train theirs (vertical shoot positioning), on a trellis the player puts up
 * ({@link TrellisPostBlock}, {@link TrellisWiresBlock}): a cutting planted under the wires grows a trunk up to the
 * fruiting wire, its arms lie along that wire both ways, its shoots are tied up between the two above, and its bunches hang
 * under the leaves. It takes the wires' place where it stands and shows them, running the same way ({@link #AXIS}); when
 * it is broken they are there again.
 * <p>
 * Two blocks tall from the day it is planted. Ages: 0 a cutting, 1 a young vine, 2 its first leaves on the wires, 3 the
 * full canopy (where picking leaves it), 4 the bunches set and green, 5 ripe.
 */
public class GrapevineBlock extends TallPerennialBlock {
    /** The way its row runs: its wires, its arms and its leaves. */
    public static final EnumProperty<Direction.Axis> AXIS = TrellisWiresBlock.AXIS;
    private static final VoxelShape TRUNK = Block.column(4.0, 0.0, 9.0);
    private static final int[] CANOPY_TOP = {0, 0, 6, 13, 13, 13};
    private static final VoxelShape YOUNG = Block.column(8.0, 0.0, 16.0);
    private static final VoxelShape CUTTING = Block.column(6.0, 0.0, 11.0);
    /** By axis (x, z), age and half (lower, upper). */
    private static final VoxelShape[][][] SHAPES = new VoxelShape[2][6][2];

    static {
        for (int axis = 0; axis < 2; axis++) {
            for (int age = 0; age < 6; age++) {
                for (int half = 0; half < 2; half++) {
                    SHAPES[axis][age][half] = along(axis == 0 ? Direction.Axis.X : Direction.Axis.Z, age, half == 1);
                }
            }
        }
    }

    public GrapevineBlock(BlockBehaviour.Properties properties, Growth growth, Supplier<? extends ItemLike> cutting,
            ResourceKey<LootTable> harvest) {
        super(properties, growth, cutting, harvest);
        this.registerDefaultState(this.defaultBlockState().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AXIS);
    }

    /** Along the wires it is planted under; nowhere else ({@link VineCuttingItem} says so). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState wires = context.getLevel().getBlockState(context.getClickedPos());
        BlockState state = wires.getBlock() instanceof TrellisWiresBlock ? super.getStateForPlacement(context) : null;
        return state == null ? null : state.setValue(AXIS, wires.getValue(AXIS));
    }

    /**
     * Gone, its wires are there again as soon as both its halves have gone, however it was broken - no longer held at both
     * ends, they fall as any do; the wires beside it look to their ends only after that ({@link TrellisWiresBlock}).
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (movedByPiston || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return; // (carried off whole, it takes them along)
        }
        Direction.Axis axis = state.getValue(AXIS);
        level.getServer().schedule(new TickTask(level.getServer().getTickCount(), () -> {
            if (!level.isLoaded(pos)) {
                return;
            }
            BlockState now = level.getBlockState(pos);
            if (now.isAir() && level.getBlockState(pos.above()).isAir()) {
                DrinkCrops.TRELLIS_WIRES.get().string(level, pos, axis);
            } else if (!now.is(DrinkCrops.TRELLIS_WIRES.get()) && !(now.getBlock() instanceof GrapevineBlock)) {
                Block.popResource(level, pos, new ItemStack(DrinkCrops.TRELLIS_WIRE.get())); // (something else is in their place already)
            }
        }));
    }

    /** Its trunk and, from age 2, its leaves along the wires the whole block across; above a younger one, the wires. */
    private static VoxelShape along(Direction.Axis axis, int age, boolean upper) {
        boolean x = axis == Direction.Axis.X;
        if (age < 2) {
            return !upper ? age == 0 ? CUTTING : YOUNG : x ? Block.box(0, 3, 7, 16, 12, 9) : Block.box(7, 3, 0, 9, 12, 16);
        }
        double y0 = upper ? 0 : 8;
        double y1 = upper ? CANOPY_TOP[age] : 16;
        VoxelShape leaves = x ? Block.box(0, y0, 4, 16, y1, 12) : Block.box(4, y0, 0, 12, y1, 16);
        return upper ? leaves : Shapes.or(TRUNK, leaves);
    }

    @Override
    protected VoxelShape outline(int age, boolean upper) {
        return SHAPES[0][age][upper ? 1 : 0];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1][state.getValue(AGE)][state.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : 0];
    }

    /** The trunk stands in the way; the leaves and wires over it do not. */
    @Override
    protected VoxelShape collision(int age, boolean upper) {
        return upper || age < 2 ? Shapes.empty() : TRUNK;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
    }
}
