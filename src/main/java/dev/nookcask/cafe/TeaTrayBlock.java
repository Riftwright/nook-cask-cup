package dev.nookcask.cafe;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Tea Tray ({@link TeaTrayBlockEntity}): a shallow wooden tray rolled tea leaves are spread on, turning from green to
 * copper brown as one watches (client/CafeClient).
 */
public class TeaTrayBlock extends DrinkMachineBlock {
    public TeaTrayBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TeaTrayBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.box(1, 0, 1, 15, 2, 15);
    }

    /** All of it: the leaves lie on the whole tray. */
    @Override
    protected List<Part> parts() {
        return List.of(Part.holding(px(1, 0, 1, 15, 2, 15), TeaTrayBlockEntity.OUTPUT, TeaTrayBlockEntity.INPUT));
    }
}
