package dev.nookcask.winery;

import java.util.List;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Basket Press's block: a tray, a slatted basket and the screw with its bar ({@link BasketPressBlockEntity}). */
public class BasketPressBlock extends DrinkMachineBlock implements DrinkMachineBlock.Cranked {
    public BasketPressBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasketPressBlockEntity(pos, state);
    }

    @Override
    protected boolean showsRunning() {
        return false;
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(0, 0, 0, 16, 3, 16), Shapes.box(2, 3, 2, 14, 12, 14), Shapes.box(5.5, 12, 5.5, 10.5, 15.25, 10.5));
    }

    /** The bar across its screw, on top; the basket under it. */
    @Override
    protected List<Part> parts() {
        return List.of(Part.handle(px(-1, 11.5, -1, 17, 17, 17), px(0, 13.5, 6.5, 16, 15.5, 9.5)));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED;
    }

    /** Its screw stands upright: a drive meets it from above, onto the ratchet's head, as Nookworks' Hand Quern's spindle. */
    @Override
    protected boolean drivenVertically() {
        return true;
    }

    @Override
    public boolean drivenFrom(BlockState state, Direction side) {
        return side == Direction.UP;
    }

}
