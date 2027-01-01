package dev.nookcask.brewery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Charcoal Filter's block: a steel column on legs, a window onto its bed of charcoal ({@link CharcoalFilterBlockEntity}). */
public class CharcoalFilterBlock extends DrinkMachineBlock {
    public CharcoalFilterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CharcoalFilterBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 1, 15, 1, 15), Shapes.box(2, 1, 2, 14, 14, 14), Shapes.box(3, 14, 3, 13, 15, 13), Shapes.box(5, 15, 5, 11, 16, 11));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }

    /** The drops falling behind its window. */
    @Override
    public @Nullable SoundEvent workSound(Level level, BlockPos pos, BlockState state) {
        return this.machine(level, pos, state) instanceof CharcoalFilterBlockEntity filter && filter.filters() ? DrinkSounds.CHARCOAL_FILTER_DRIP.get() : null;
    }
}
