package dev.nookcask.bar;

import dev.nookworks.furniture.SeatEntity;
import dev.nookworks.furniture.StoolBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Bar Stool: a round wooden seat on four tall legs with wooden rungs between them, as high as a Bar Counter wants (a
 * counter a block high, the seat three quarters of that). Sat on and got off as Nookworks' Chairs and Stools are - it is
 * one of them, ridden through Nookworks' own seat, so it does all theirs (a low ceiling seats its rider lower, a seat taken
 * is refused, its rider gets up in front of it) - only higher.
 */
public class BarStoolBlock extends StoolBlock {
    /** The seat's top, in pixels. */
    public static final int SEAT_TOP = 12;
    /** Where the rider sits: as far under the seat's top as on a Nookworks chair. */
    public static final double SEAT_HEIGHT = SeatEntity.SEAT_HEIGHT - (CHAIR_SEAT_TOP - SEAT_TOP) / 16.0;

    /** The seat, and the legs and ring under it (one box: a stool is walked round, not between its legs). */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3.0, 10.5, 3.0, 13.0, SEAT_TOP, 13.0), Block.box(3.0, 0.0, 3.0, 13.0, 10.5, 13.0));

    public BarStoolBlock(Properties properties) {
        super(properties);
    }

    @Override
    public double seatHeight() {
        return SEAT_HEIGHT;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /**
     * Twelve pixels tall, it is no seat a step high to walk over, as Nookworks' stool is: no way through to mobs'
     * pathfinding (Nookworks' DECISIONS, "Mobs' way through").
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
