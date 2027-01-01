package dev.nookcask.brewery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.Shapes;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Pot Still's block, two tall: the copper pot below, its swan neck and lyne arm above ({@link PotStillBlockEntity}).
 * While it runs, a wisp of steam rises over its middle.
 */
public class PotStillBlock extends TallMachineBlock {
    public PotStillBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockEntity newMachine(BlockPos pos, BlockState state) {
        return new PotStillBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape lowerShape() {
        return Shapes.or(Shapes.box(2, 0, 2, 14, 2, 14), Shapes.box(1, 2, 1, 15, 12, 15),
                Shapes.box(3, 12, 3, 13, 14, 13), Shapes.box(4, 14, 4, 12, 16, 12), Shapes.box(12, 12, 6, 16, 16, 10),
                Shapes.box(4, 3, 0, 12, 10, 1));
    }

    @Override
    protected VoxelShape upperShape() {
        return Shapes.or(Shapes.box(5, 0, 5, 11, 3, 11), Shapes.box(6, 3, 6, 10, 10, 10), Shapes.box(5, 9, 5, 11, 15, 11),
                Shapes.box(11, 10, 7, 15, 13, 9), Shapes.box(12, 0, 6, 16, 10, 10));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }


    /** A little steam off its head. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(12) == 0) {
            steam(state, level, pos, 7 + random.nextDouble() * 2, 31, 7 + random.nextDouble() * 2, 0.02);
        }
    }

    /** The boil in its pot, the lower half. */
    @Override
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return !upper(state) && this.atWork(level, pos, state) ? DrinkSounds.POT_STILL_RUN.get() : null;
    }
}
