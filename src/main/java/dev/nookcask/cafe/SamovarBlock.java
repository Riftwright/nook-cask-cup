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
 * The Samovar's block ({@link SamovarBlockEntity}): a fluted brass urn on a footed base whose vents show the fire in
 * the chimney's foot, two turned handles, the tap at its front over the plate a cup is set on, and on its crown the teapot.
 * Lit ({@link #RUNNING}), its vents glow and give a little light, and steam curls up round the teapot as it boils.
 */
public class SamovarBlock extends DrinkMachineBlock {
    public SamovarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SamovarBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(3, 0, 0, 13, 1, 16), Shapes.box(4.5, 1, 7, 11.5, 4, 14.5), Shapes.box(4, 4, 6.5, 12, 6, 14.5),
                Shapes.box(3, 6, 5.5, 13, 13, 15.5), Shapes.box(1, 8, 10, 15, 12, 11), Shapes.box(5, 13, 7.5, 11, 15.5, 13.5),
                Shapes.box(3.25, 13.5, 10, 12.75, 15.25, 11), Shapes.box(7, 8, 2, 9, 11, 6), Shapes.box(6, 11, 2.5, 10, 13, 3.5));
    }

    /** The cup under its tap; the teapot on its crown, the leaves in it; the fire box at its foot. */
    @Override
    protected List<Part> parts() {
        return List.of(cup(7.2), Part.holding(px(3, 13, 7.5, 13, 16, 14), SamovarBlockEntity.LEAVES),
                Part.holding(px(3, 1, 6, 13, 4.5, 16), SamovarBlockEntity.FUEL));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }

    /** Steam from the porcelain pot on its crown, most of it out of the spout. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(7) == 0) {
            steam(state, level, pos, 3.6, 15.4, 10.5, 0.016);
        } else if (random.nextInt(24) == 0) {
            steam(state, level, pos, 7 + random.nextDouble() * 2, 16, 9.5 + random.nextDouble() * 2, 0.014);
        }
    }

    @Override
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return this.atWork(level, pos, state) ? DrinkSounds.SAMOVAR_BOIL.get() : null;
    }
}
