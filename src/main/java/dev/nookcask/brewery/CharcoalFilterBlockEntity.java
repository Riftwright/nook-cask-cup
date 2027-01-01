package dev.nookcask.brewery;

import java.util.Map;
import java.util.function.BiConsumer;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Process;
import dev.nookcask.machine.ProcessMachineBlockEntity;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkTags;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Charcoal Filter: a tall column packed with charcoal, through which new make spirit is let down slowly and comes
 * out clean and soft as vodka ({@code nookcask:filtering}) - as vodka is made, filtered through birch charcoal. A piece
 * of charcoal does for a bucket of spirit; then the bed is spent and the next is taken from its hopper. The bed is kept
 * in its item when it is broken.
 */
public class CharcoalFilterBlockEntity extends ProcessMachineBlockEntity {
    public static final int CAPACITY = 2_000;
    public static final int CHARCOAL = 0;
    /** mB a piece of charcoal filters. */
    public static final int PER_CHARCOAL = 1_000;

    /** What {@link #look} adds while spirit is on its way down through the bed. */
    public static final int FILTERING = 32;

    /** mB the bed in the column can still filter. */
    private int bed;

    public CharcoalFilterBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.CHARCOAL_FILTER_ENTITY.get(), pos, state, 1, DrinkRecipes.FILTERING, CAPACITY, CAPACITY);
    }

    /** Whether the bed, and the charcoal waiting on it, do for all of {@code charge} mB. */
    private boolean does(int charge) {
        return this.bed + this.items.get(CHARCOAL).getCount() * PER_CHARCOAL >= charge;
    }

    @Override
    protected boolean conditions(ServerLevel level) {
        Process recipe = this.recipe();
        return recipe != null && this.does(this.charge(recipe));
    }

    @Override
    protected void batchDone(ServerLevel level, Process recipe, int charge) {
        this.bed -= charge;
        while (this.bed <= 0 && !this.items.get(CHARCOAL).isEmpty()) {
            this.items.get(CHARCOAL).shrink(1);
            this.bed += PER_CHARCOAL;
        }
        this.bed = Math.max(0, this.bed);
    }

    @Override
    protected MachineStatus wanting() {
        return MachineStatus.NO_REAGENT;
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        super.keep(kept);
        kept.accept("bed", this.bed);
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        super.restoreKept(kept);
        this.bed = kept.getOrDefault("bed", 0);
    }

    /**
     * How high the charcoal stands behind its window, in sixteenths: the bed at work, and whole ones waiting on it; and
     * {@link #FILTERING} while it works.
     */
    @Override
    protected int look() {
        int waiting = this.items.get(CHARCOAL).getCount();
        int high = waiting > 0 ? 16 : Math.min(16, (this.bed * 12 + PER_CHARCOAL - 1) / PER_CHARCOAL);
        return this.working() ? high | FILTERING : high;
    }

    /** On the client: how high its charcoal is seen to stand, 0 to 1. */
    public float high() {
        return (this.seenLook() & ~FILTERING) / 16.0F;
    }

    /** On the client: whether it is seen to work. */
    public boolean filters() {
        return (this.seenLook() & FILTERING) != 0;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.CHARCOAL_FILTER;
    }

    @Override
    public Component status() {
        Process recipe = this.recipe();
        return this.statusFor("charcoal_filter", recipe != null && !this.does(this.charge(recipe)), Component.translatable("nookcask.charcoal_filter.no_charcoal"));
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == CHARCOAL && stack.is(DrinkTags.FILTER_CHARCOAL);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {CHARCOAL};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {CHARCOAL};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("bed", this.bed);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.bed = input.getIntOr("bed", 0);
    }
}
