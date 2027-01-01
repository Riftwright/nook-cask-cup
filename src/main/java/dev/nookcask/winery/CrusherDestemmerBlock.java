package dev.nookcask.winery;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Crusher-Destemmer's block: a steel trough on four legs, a hopper above, its handle on the east side ({@link CrusherDestemmerBlockEntity}). */
public class CrusherDestemmerBlock extends DrinkMachineBlock implements DrinkMachineBlock.Cranked {
    public CrusherDestemmerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrusherDestemmerBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(2, 0, 2, 14, 12, 14), Shapes.box(1, 12, 1, 15, 15, 15), Shapes.box(0, 15, 0, 16, 16, 16),
                Shapes.box(5, 4, 0, 11, 7, 2), Shapes.box(5, 4, 14, 11, 7, 16)); // the chutes for the must and the stems
    }

    /** The handle goes round on its east side; a hand takes grapes back out of the hopper. */
    @Override
    protected List<Part> parts() {
        return List.of(SIDE_HANDLE);
    }

    @Override
    protected Direction[] portSides() {
        return PIPED;
    }

    /** Its rollers turn on a shaft across it (x, facing north): a drive meets them at that shaft's ends only. */
    @Override
    public boolean drivenFrom(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getClockWise().getAxis();
    }

}
