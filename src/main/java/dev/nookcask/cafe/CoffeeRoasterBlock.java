package dev.nookcask.cafe;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Coffee Roaster's block ({@link CoffeeRoasterBlockEntity}): an iron drum lying between two cast-iron cheeks, a hood
 * over it with a little hopper and a chimney, the crank on its east side. Smoke rises from the chimney while it turns
 * over heat. The drum is drawn turning with the crank (client/CafeClient).
 */
public class CoffeeRoasterBlock extends DrinkMachineBlock implements DrinkMachineBlock.Cranked {
    public CoffeeRoasterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoffeeRoasterBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 3, 15, 13, 13), Shapes.box(2, 0, 0, 14, 3, 4), Shapes.box(4, 13, 5, 10, 16, 11), Shapes.box(11, 13, 9, 13, 16, 11));
    }

    /** The handle on its east side; the hopper on top, green beans in it; the cooling tray in front, the roasted ones in it. */
    @Override
    protected List<Part> parts() {
        return List.of(SIDE_HANDLE, Part.holding(px(4, 13, 5, 10, 16, 11), CoffeeRoasterBlockEntity.INPUT),
                Part.holding(px(2, 0, -1, 14, 3.5, 4), CoffeeRoasterBlockEntity.OUTPUT));
    }

    /** Its drum's turn on a shaft across it (x, facing north): a drive meets them at that shaft's ends only. */
    @Override
    public boolean drivenFrom(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getClockWise().getAxis();
    }

    /** The smoke of the beans, out of the chimney at its back on the east side. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double[] at = Shapes.point(state.getValue(FACING), 12 / 16.0, 10 / 16.0);
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + at[0], pos.getY() + 1.02, pos.getZ() + at[1], 0, 0.02, 0);
        }
    }
}
