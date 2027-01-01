package dev.nookcask.brewery;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Brew Kettle's block: a copper kettle under a square lid and its vapour stack ({@link BrewKettleBlockEntity}); steam rises from the stack while it boils. */
public class BrewKettleBlock extends DrinkMachineBlock {
    public BrewKettleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BrewKettleBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 1, 15, 12, 15), Shapes.box(3, 12, 3, 13, 13, 13),
                Shapes.box(5, 13, 5, 11, 16, 11), Shapes.box(4, 3, 0, 12, 10, 1));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_UP;
    }


    /** The vapour of the boil, thick, out of its stack. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            steam(state, level, pos, 7 + random.nextDouble() * 2, 16, 7 + random.nextDouble() * 2, 0.045);
        }
    }
}
