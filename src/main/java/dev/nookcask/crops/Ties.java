package dev.nookcask.crops;

import java.util.Map;
import java.util.function.BiPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The four ties a block has to those beside it - a trellis's wires drawn up to their post, a hop yard's top wire to the
 * next pole, a tea hedge grown into the next bush - as vanilla's fence and pipe properties name them.
 */
public final class Ties {
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final Map<Direction, BooleanProperty> BY_DIRECTION = Map.of(Direction.NORTH, NORTH, Direction.EAST, EAST,
            Direction.SOUTH, SOUTH, Direction.WEST, WEST);

    private Ties() {}

    /** {@code state} with each side tied where {@code tiesTo} says of the block on that side (its state, the side seen from it). */
    public static BlockState tie(BlockState state, LevelReader level, BlockPos pos, BiPredicate<BlockState, Direction> tiesTo) {
        for (Map.Entry<Direction, BooleanProperty> side : BY_DIRECTION.entrySet()) {
            BlockState beside = level.getBlockState(pos.relative(side.getKey()));
            state = state.setValue(side.getValue(), tiesTo.test(beside, side.getKey().getOpposite()));
        }
        return state;
    }

    public static BlockState untied(BlockState state) {
        return state.setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false);
    }

    /** {@code state} with its ties turned with it. */
    public static BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(BY_DIRECTION.get(rotation.rotate(side)), state.getValue(BY_DIRECTION.get(side)));
        }
        return turned;
    }

    /** {@code state} with its ties mirrored with it. */
    public static BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(BY_DIRECTION.get(mirror.mirror(side)), state.getValue(BY_DIRECTION.get(side)));
        }
        return turned;
    }
}
