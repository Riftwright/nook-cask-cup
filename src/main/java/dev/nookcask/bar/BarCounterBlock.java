package dev.nookcask.bar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Bar Counter: a counter a block high, a polished top over a panelled front set two pixels back under it, and
 * under the front a toe space for the customers' feet, a thin brass foot rail in its mouth. It faces its customers ({@link #FACING}: whoever set it down, as a
 * chair is set out, or as the run it is set into does), and joins the counters beside it as stairs join theirs: in a straight run the rail runs on from one
 * to the next, the toe space closed by a foot only where the run ends ({@link #END_LEFT}, {@link #END_RIGHT}); where
 * the run turns, the counter at the turn takes the corner's shape ({@link #SHAPE}) - an outer corner with its front on two
 * sides and the rail round them, or an inner corner with a notch where the two fronts meet.
 * Its top is a whole face, so glasses, mugs, bottles and a Beer Tap stand on it.
 * <p>
 * Left and right are as a customer in front of it sees them: for a counter facing north, its left is east.
 */
public class BarCounterBlock extends HorizontalDirectionalBlock {
    /** The counter's shape where the run turns, as a customer in front sees it. */
    public enum Shape implements StringRepresentable {
        STRAIGHT("straight"),
        /** The run turns towards the customers: the fronts meet in a notch at its front left corner. */
        INNER_LEFT("inner_left"),
        INNER_RIGHT("inner_right"),
        /** The run turns away from them: its front goes round its front left corner onto its left side. */
        OUTER_LEFT("outer_left"),
        OUTER_RIGHT("outer_right");

        private final String name;

        Shape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        Shape mirrored() {
            return switch (this) {
                case INNER_LEFT -> INNER_RIGHT;
                case INNER_RIGHT -> INNER_LEFT;
                case OUTER_LEFT -> OUTER_RIGHT;
                case OUTER_RIGHT -> OUTER_LEFT;
                default -> this;
            };
        }
    }

    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);
    /** The foot rail ends on that side: no counter beside it there. */
    public static final BooleanProperty END_LEFT = BooleanProperty.create("end_left");
    public static final BooleanProperty END_RIGHT = BooleanProperty.create("end_right");

    public BarCounterBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, Shape.STRAIGHT)
                .setValue(END_LEFT, true).setValue(END_RIGHT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE, END_LEFT, END_RIGHT);
    }

    /** Its left, as a customer in front of it sees it. */
    public static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    /**
     * It faces whoever sets it down - but set from the bar's side into a run, or on at its end, it faces as the run does: it had turned
     * its panels to the barman between two that face the guests (a newcomer's play, 2026-12-25). Sneaking, it faces its setter.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!context.isSecondaryUseActive() && !inRun(context.getLevel(), context.getClickedPos(), facing)
                && inRun(context.getLevel(), context.getClickedPos(), facing.getOpposite())) {
            facing = facing.getOpposite();
        }
        return joined(this.defaultBlockState().setValue(FACING, facing), context.getLevel(), context.getClickedPos());
    }

    /** Whether a counter beside {@code pos}, on one side or the other, faces {@code facing}. */
    private static boolean inRun(BlockGetter level, BlockPos pos, Direction facing) {
        return facesAs(level, pos.relative(left(facing)), facing) || facesAs(level, pos.relative(right(facing)), facing);
    }

    /** Its shape and rail ends, as the counters round it have them. */
    public static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return state.setValue(SHAPE, shapeAt(level, pos, facing))
                .setValue(END_LEFT, !(level.getBlockState(pos.relative(left(facing))).getBlock() instanceof BarCounterBlock))
                .setValue(END_RIGHT, !(level.getBlockState(pos.relative(right(facing))).getBlock() instanceof BarCounterBlock));
    }

    /**
     * Where the run turns: a counter behind it (on the bar's side) facing across makes this the outer corner, its front
     * going round onto the side that one faces - unless a counter facing as this one does stands there, and the run goes
     * straight on past a counter that only meets it. A counter in front facing across makes it the inner corner, the
     * fronts meeting at that side - unless the run goes on, the other way, past it.
     */
    static Shape shapeAt(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState behind = level.getBlockState(pos.relative(facing.getOpposite()));
        if (behind.getBlock() instanceof BarCounterBlock) {
            Direction across = behind.getValue(FACING);
            if (across.getAxis() != facing.getAxis() && !facesAs(level, pos.relative(across), facing)) {
                return across == left(facing) ? Shape.OUTER_LEFT : Shape.OUTER_RIGHT;
            }
        }
        BlockState front = level.getBlockState(pos.relative(facing));
        if (front.getBlock() instanceof BarCounterBlock) {
            Direction across = front.getValue(FACING);
            if (across.getAxis() != facing.getAxis() && !facesAs(level, pos.relative(across.getOpposite()), facing)) {
                return across == left(facing) ? Shape.INNER_LEFT : Shape.INNER_RIGHT;
            }
        }
        return Shape.STRAIGHT;
    }

    private static boolean facesAs(BlockGetter level, BlockPos at, Direction facing) {
        BlockState there = level.getBlockState(at);
        return there.getBlock() instanceof BarCounterBlock && there.getValue(FACING) == facing;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side.getAxis().isHorizontal() ? joined(state, level, pos) : state;
    }

    /** A whole block to stand things on and to walk against; the recess under the top is only seen. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        // seen in a mirror, left is right
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(SHAPE, state.getValue(SHAPE).mirrored())
                .setValue(END_LEFT, state.getValue(END_RIGHT)).setValue(END_RIGHT, state.getValue(END_LEFT));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
