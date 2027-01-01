package dev.nookcask.winery;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Oak Cask's block: a barrel lying on its cradle, its head and tap to the front ({@link OakCaskBlockEntity}). */
public class OakCaskBlock extends DrinkMachineBlock {
    public OakCaskBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OakCaskBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 3, 15, 4, 13), Shapes.box(2, 2, 0, 14, 14, 16), Shapes.box(1, 1, 3, 15, 15, 13));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED;
    }

}
