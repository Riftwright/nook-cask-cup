package dev.nookcask.bottling;

import dev.nookcask.registry.DrinkBottling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The bottles standing on a block ({@link StandingBottlesBlock}), one to a place, each kept as it was set down (a bottle
 * of wine with two glasses left in it is one with two glasses when it is taken back up).
 */
public class StandingBottlesBlockEntity extends BlockEntity {
    private final NonNullList<ItemStack> bottles = NonNullList.withSize(StandingBottlesBlock.MOST, ItemStack.EMPTY);

    public StandingBottlesBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBottling.STANDING_BOTTLES_ENTITY.get(), pos, state);
    }

    /** How many stand. */
    public int count() {
        int n = 0;
        while (n < this.bottles.size() && !this.bottles.get(n).isEmpty()) {
            n++;
        }
        return n;
    }

    /** The bottle at {@code place}, or empty. */
    public ItemStack bottle(int place) {
        return place >= 0 && place < this.bottles.size() ? this.bottles.get(place) : ItemStack.EMPTY;
    }

    /** One of {@code stack} set down in the next place; false when they are all taken. */
    boolean add(ItemStack stack) {
        int n = this.count();
        if (n >= this.bottles.size()) {
            return false;
        }
        this.bottles.set(n, stack.copyWithCount(1));
        this.updated();
        return true;
    }

    /** The bottle at {@code place} taken up, the last one set down taking its place, as Nookworks' set-down bottles close up. */
    ItemStack take(int place) {
        int last = this.count() - 1;
        if (place < 0 || place > last) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = this.bottles.get(place);
        this.bottles.set(place, this.bottles.get(last));
        this.bottles.set(last, ItemStack.EMPTY);
        this.updated();
        return taken;
    }

    /** All of them gone elsewhere (a mixed set of small things, {@link BottlesTogether}): nothing drops as the block goes. */
    void leave() {
        this.bottles.clear();
        this.setChanged();
    }

    private void updated() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && this.level.restoringBlockSnapshots) {
            return; // its setting down refused by a protection: the bottle is back in the hand (as Nookworks' Plate)
        }
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            for (ItemStack bottle : this.bottles) {
                Containers.dropItemStack(this.level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, bottle.copy());
            }
            this.bottles.clear();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.bottles, true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.bottles.clear();
        ContainerHelper.loadAllItems(input, this.bottles);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
