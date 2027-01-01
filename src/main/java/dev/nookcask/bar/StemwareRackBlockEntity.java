package dev.nookcask.bar;

import dev.nookcask.registry.DrinkBar;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The glasses hanging in a {@link StemwareRackBlock}: two slots between its slats, three glasses down each, each kept as
 * it was slid in.
 */
public class StemwareRackBlockEntity extends ShownSlotsBlockEntity {
    public StemwareRackBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.STEMWARE_RACK_ENTITY.get(), pos, state, StemwareRackBlock.PLACES);
    }

    @Override
    public boolean holds(ItemStack stack) {
        return stack.is(DrinkBar.STEMWARE) && !stack.has(dev.nookworks.registry.ModDataComponents.POURED.get());
    }

    @Override
    public AABB room(int place) {
        BlockState state = this.getBlockState();
        return StemwareRackBlock.room(state.hasProperty(StemwareRackBlock.AXIS) ? state.getValue(StemwareRackBlock.AXIS) : Direction.Axis.Z, place);
    }

    @Override
    protected boolean tiered() {
        return false;
    }

    @Override
    public double[] spot(int place) {
        Direction.Axis axis = this.getBlockState().hasProperty(StemwareRackBlock.AXIS)
                ? this.getBlockState().getValue(StemwareRackBlock.AXIS) : Direction.Axis.Z;
        return StemwareRackBlock.spot(axis, place);
    }
}
