package dev.nookcask.bar;

import dev.nookcask.registry.DrinkBar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The bottles in a {@link WineRackBlock}, one to a cubby; a container of six places, one bottle each, so hoppers and
 * pipes take them out and put them in as from a chest - only bottles that can be set down go in.
 */
public class WineRackBlockEntity extends ShownSlotsBlockEntity implements Container {
    public WineRackBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.WINE_RACK_ENTITY.get(), pos, state, WineRackBlock.PLACES);
    }

    @Override
    public boolean holds(ItemStack stack) {
        return dev.nookcask.bottling.StandingBottleItem.shelved(stack);
    }

    @Override
    public AABB room(int place) {
        BlockState state = this.getBlockState();
        return WineRackBlock.room(state.hasProperty(WineRackBlock.FACING) ? state.getValue(WineRackBlock.FACING) : Direction.NORTH, place);
    }

    @Override
    public double[] spot(int place) {
        BlockState state = this.getBlockState();
        return WineRackBlock.spot(state.hasProperty(WineRackBlock.FACING) ? state.getValue(WineRackBlock.FACING) : Direction.NORTH, place);
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.item(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = ContainerHelper.removeItem(this.items, slot, count);
        if (!taken.isEmpty()) {
            this.updated();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack was = this.item(slot);
        if (slot >= 0 && slot < this.items.size()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        return was;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < this.items.size()) {
            this.items.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            this.updated();
        }
    }

    /** From a pipe, which may only be asking: seen on the client once it is done ({@link #setChanged}). */
    @Override
    public void setItem(int slot, ItemStack stack, boolean insideTransaction) {
        if (!insideTransaction) {
            this.setItem(slot, stack);
        } else if (slot >= 0 && slot < this.items.size()) {
            this.items.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
    }

    @Override
    protected void updated() {
        this.setChanged();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** One bottle to a cubby. */
    @Override
    public int getMaxStackSize() {
        return 1;
    }

    /** An empty cubby only: a hopper adds to what lies there by the bottle's own stack size, whatever {@link #getMaxStackSize} says. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return this.item(slot).isEmpty() && dev.nookcask.bottling.StandingBottleItem.shelved(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.updated();
    }
}
