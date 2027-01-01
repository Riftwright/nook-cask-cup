package dev.nookcask.bar;

import dev.nookcask.registry.DrinkBar;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The bottles on a {@link BackBarShelfBlock}: three to a tier, two tiers, each kept as it was put there. */
public class BackBarShelfBlockEntity extends ShownSlotsBlockEntity {
    public BackBarShelfBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.BACK_BAR_SHELF_ENTITY.get(), pos, state, BackBarShelfBlock.PLACES);
    }

    @Override
    public boolean holds(ItemStack stack) {
        return dev.nookcask.bottling.StandingBottleItem.shelved(stack);
    }

    @Override
    public AABB room(int place) {
        BlockState state = this.getBlockState();
        return BackBarShelfBlock.room(state.hasProperty(BackBarShelfBlock.FACING) ? state.getValue(BackBarShelfBlock.FACING) : Direction.NORTH, place);
    }

    /** The bottles stand on their tier: its middle is halfway up to the board over it. */
    @Override
    protected double middle() {
        return 3.25;
    }

    @Override
    public double[] spot(int place) {
        BlockState state = this.getBlockState();
        return BackBarShelfBlock.spot(state.hasProperty(BackBarShelfBlock.FACING) ? state.getValue(BackBarShelfBlock.FACING) : Direction.NORTH, place);
    }
}
