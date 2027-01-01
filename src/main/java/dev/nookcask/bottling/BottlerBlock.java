package dev.nookcask.bottling;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Bottler's block ({@link BottlerBlockEntity}): a black iron frame on four corner posts, the reservoir across its top,
 * the filling valve under the reservoir's middle over the bottle, the gearbox and its handle on the east side, the cork
 * magazine on the west (the user, 2026-12-09: squarer, in Nookworks' hand).
 * <p>
 * It stands on the floor, the bottle on a small steel rest between its posts; or over a flat Nook Technology Conveyor Belt
 * ({@link #ON_BELT}), on the belt's corner posts as Tec's machines stand (it is in {@code nooktech:belt_machines}), and
 * then fills the empty bottles the belt carries under it and sets them back on the belt filled and corked (the user:
 * 「コンベアから流れてきた瓶に自動で詰めていく」) - a filling tube reaching down to the bottle on the belt.
 */
public class BottlerBlock extends DrinkMachineBlock implements DrinkMachineBlock.Cranked {
    /** It stands over a flat Conveyor Belt. */
    public static final BooleanProperty ON_BELT = BooleanProperty.create("on_belt");
    /** Where the bottle stands under the valve, facing north, in pixels: its middle, and its foot on the steel rest between the posts. */
    public static final double BOTTLE_X = 8;
    public static final double BOTTLE_Z = 8;
    public static final double FLOOR = 1;
    /** Its foot on a belt under it: a flat belt's top, ten pixels up its block. */
    public static final double BELT_TOP = ConveyorBeltBlock.HEIGHT - 16;

    public BottlerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockState extraDefaults(BlockState state) {
        return state.setValue(ON_BELT, false);
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ON_BELT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BottlerBlockEntity(pos, state);
    }

    /** Whether {@code below} is a flat Conveyor Belt, which a machine stands over on its posts. */
    public static boolean belt(BlockState below) {
        return below.getBlock() instanceof ConveyorBeltBlock && below.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(ON_BELT, belt(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
        return direction == Direction.DOWN && updated.is(this) ? updated.setValue(ON_BELT, belt(neighborState)) : updated;
    }

    /** The handle on its gearbox, east; the closures' magazine, west; the bottle under its valve between them, to the front it is seen through. */
    @Override
    protected List<Part> parts() {
        return List.of(SIDE_HANDLE, Part.holding(px(1, 5, 5, 4, 9, 11), BottlerBlockEntity.CLOSURES),
                Part.holding(px(4, 0, 1, 12, 9, 12), BottlerBlockEntity.OUTPUT, BottlerBlockEntity.BOTTLES));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_UP;
    }

    /** Its handle and its drive on the east side only, into the gearbox (facing north): the magazine is on the west. */
    @Override
    public boolean drivenFrom(BlockState state, Direction side) {
        return side == state.getValue(FACING).getClockWise();
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 1, 15, 16, 15), Shapes.box(4, 11, 0, 12, 16, 1));
    }
}
