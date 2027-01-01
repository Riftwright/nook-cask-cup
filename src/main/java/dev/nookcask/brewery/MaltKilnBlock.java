package dev.nookcask.brewery;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Malt Kiln's block: a timbered kiln, the grain in a copper-rimmed tray on top, its fire behind the door in front ({@link MaltKilnBlockEntity}). */
public class MaltKilnBlock extends DrinkMachineBlock {
    public MaltKilnBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MaltKilnBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(0, 0, 0, 16, 2, 16), Shapes.box(1, 2, 1, 15, 14, 15), Shapes.box(4, 2, 0, 12, 9, 1), Shapes.box(0, 10, 0, 16, 11, 16));
    }

    /** The door of its fire in front; the tray on top, the grain spread on its slats. */
    @Override
    protected List<Part> parts() {
        return List.of(Part.holding(px(4, 2, -1, 12, 9, 1.5), MaltKilnBlockEntity.FUEL),
                Part.holding(px(1, 11, 1, 15, 14, 15), MaltKilnBlockEntity.OUTPUT, MaltKilnBlockEntity.INPUT));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }

    /** The damp of the green malt, up through the grain. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(8) == 0) {
            steam(state, level, pos, 3 + random.nextDouble() * 10, 14, 3 + random.nextDouble() * 10, 0.02);
        }
    }

    /** Its fire, seen behind its door ({@link #RUNNING}): heard as long as it burns, with grain over it or none. */
    @Override
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return state.getValue(RUNNING) ? DrinkSounds.MALT_KILN_BURN.get() : null;
    }
}
