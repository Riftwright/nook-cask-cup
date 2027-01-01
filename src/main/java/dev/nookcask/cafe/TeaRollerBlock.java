package dev.nookcask.cafe;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Tea Roller's block ({@link TeaRollerBlockEntity}): a round wooden table on four legs, a ribbed brass plate in it,
 * the drum going round over the leaves under a beam on two posts (tools/models/gen_cafe.py); its handle on the east side.
 */
public class TeaRollerBlock extends DrinkMachineBlock implements DrinkMachineBlock.Cranked {
    public TeaRollerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TeaRollerBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(3, 0, 3, 13, 6, 13), Shapes.box(1, 6, 1, 15, 9, 15), Shapes.box(4, 9, 4, 12, 13, 12),
                Shapes.box(2, 9, 7, 3, 15, 9), Shapes.box(13, 9, 7, 14, 15, 9), Shapes.box(1.5, 15, 6.5, 14.5, 16, 9.5));
    }

    /** The handle on its east side; the table, leaves on it, the drum over them. */
    @Override
    protected List<Part> parts() {
        return List.of(SIDE_HANDLE, Part.holding(px(1, 6, 1, 15, 13, 15), px(1, 6, 1, 15, 9, 15), TeaRollerBlockEntity.OUTPUT, TeaRollerBlockEntity.INPUT));
    }

    /** Its shaft runs across it (x, facing north): a drive meets it at that shaft's ends only. */
    @Override
    public boolean drivenFrom(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getClockWise().getAxis();
    }
}
