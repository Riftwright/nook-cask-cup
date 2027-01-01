package dev.nookcask.machine;

import dev.nookcask.registry.DrinkMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A tall machine's upper half's (the Fermentation Tank's, the Pot Still's): it holds nothing, draws nothing and does
 * nothing - the machine is the lower half's ({@link TallMachineBlock#machine}), and a pipe or hopper at the top reaches
 * it there through the block's own capabilities. It is there because the game expects a block entity in every state of a
 * block that has them: world generation (a structure's template, as an add-on's towns may set our blocks) puts a
 * placeholder at each, and the loaded chunk asks the block for its entity there - an upper half with none left "Tried to
 * load a block entity ... but failed" in the server's log (Nookworks found it in its own, 2026-12-09). Vanilla's beds
 * have one in both halves for the same reason.
 */
public class UpperHalfBlockEntity extends BlockEntity {
    public UpperHalfBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.UPPER_HALF_ENTITY.get(), pos, state);
    }
}
