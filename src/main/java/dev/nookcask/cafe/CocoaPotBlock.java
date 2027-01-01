package dev.nookcask.cafe;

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

/**
 * The Cocoa Pot's block ({@link CocoaPotBlockEntity}): a tall copper chocolate pot on a little iron trivet, a tap
 * at its front over the plate a cup is set on, a turned wooden handle out to the side, a hinged lid with the whisk's handle up through it - drawn
 * twirling to and fro while it works (client/CafeClient). Steam comes up round its lid as it whisks.
 */
public class CocoaPotBlock extends DrinkMachineBlock {
    public CocoaPotBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CocoaPotBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(3, 0, 0, 13, 1, 16), Shapes.box(4.5, 1, 7, 11.5, 4, 14.5), Shapes.box(3, 4, 6, 13, 13, 16),
                Shapes.box(13, 10, 10, 16, 12, 12), Shapes.box(4, 13, 7, 12, 14, 15),
                Shapes.box(7, 8, 2, 9, 11, 6), Shapes.box(6, 11, 2.5, 10, 13, 3.5));
    }

    /** The cup under its tap. */
    @Override
    protected List<Part> parts() {
        return List.of(cup(7.2));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }


    /** Steam up round its lid. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(7) == 0) {
            steam(state, level, pos, 5 + random.nextDouble() * 6, 14.2, 8 + random.nextDouble() * 6, 0.014);
        }
    }

    @Override
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return this.atWork(level, pos, state) ? DrinkSounds.COCOA_POT_BUBBLE.get() : null;
    }
}
