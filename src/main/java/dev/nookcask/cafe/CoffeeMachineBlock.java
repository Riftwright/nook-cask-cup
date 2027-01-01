package dev.nookcask.cafe;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Espresso Machine's block ({@link CoffeeMachineBlockEntity}): a red lever machine behind a drip tray, its group head
 * and portafilter jutting out over the cup set there, a steam wand at its side. A redstone pulse
 * serves a cup as its button does ({@link #TRIGGERED}: the signal's rising edge, as a dispenser fires). While it brews,
 * steam rises from the group head.
 */
public class CoffeeMachineBlock extends DrinkMachineBlock {
    /** Whether a redstone signal reaches it: a brew starts as one comes on, not while it stays on. */
    public static final BooleanProperty TRIGGERED = BlockStateProperties.TRIGGERED;

    public CoffeeMachineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockState extraDefaults(BlockState state) {
        return state.setValue(TRIGGERED, false);
    }

    @Override
    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TRIGGERED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoffeeMachineBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shapeNorth(BlockState state) {
        return Shapes.or(Shapes.box(1, 0, 0, 15, 1, 7), Shapes.box(0, 0, 7, 16, 13, 16), Shapes.box(3, 13, 9, 13, 16, 14),
                Shapes.box(6, 9, 1, 10, 12, 7), Shapes.box(7, 8, 2, 9, 9, 4), Shapes.box(7, 12, 2.5, 9, 16, 4.5), // the group head, its lever
                Shapes.box(2.5, 4, 4.5, 4.5, 11, 7), Shapes.box(10, 8, 6.25, 15, 13, 7)); // the wand, the gauge
    }

    /** Its front: the cup on the drip tray, and the button and the lever that serve it. */
    @Override
    protected List<Part> parts() {
        // its button beside the cup, under the gauge, or its lever: pressed there, it serves, or says what it wants
        return List.of(Part.button(px(10.5, 4.5, 3, 14.5, 8.5, 7.2), px(11, 5, 6, 14, 8, 7)),
                Part.button(px(6, 12.01, 1.5, 10, 16.5, 5.5), px(7, 12, 2.5, 9, 16, 4.5)), cup(7.2));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED_NOT_DOWN;
    }


    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(TRIGGERED)) {
            return;
        }
        level.setBlock(pos, state.setValue(TRIGGERED, powered), Block.UPDATE_CLIENTS);
        if (powered && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof CoffeeMachineBlockEntity machine) {
            machine.pulse(server);
        }
    }

    /** A thread of steam at the group head now and then: none at the wand, it froths no milk. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(12) == 0) {
            steam(state, level, pos, 5.5 + random.nextDouble() * 5, 10.5, 1 + random.nextDouble(), 0.014);
        }
    }
}
