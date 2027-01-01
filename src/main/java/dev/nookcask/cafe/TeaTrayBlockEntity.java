package dev.nookcask.cafe;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Treatment;
import dev.nookcask.registry.DrinkCafe;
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
 * The Tea Tray: rolled leaves spread thin in the air, their juice oxidizing - the step that makes black tea of a green leaf
 * ({@code nookcask:oxidizing}, an entry's {@code ticks} for all that lies on it together). Leaves added to some already
 * turning take the whole back by their share. When they are done they lie there until they are taken: fired in a furnace
 * next, which stops it, they keep.
 */
public class TeaTrayBlockEntity extends DrinkMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    /** Leaves that lie on it in one layer. */
    public static final int HOLDS = 16;
    /** Shades the leaves are seen to go through on the way, the first green. */
    public static final int SHADES = 4;

    private int progress;
    /** Leaves turning at the last look, to share their progress with any added. */
    private int turning;

    public TeaTrayBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.TEA_TRAY_ENTITY.get(), pos, state, 2, 0, 0);
    }

    private @Nullable Treatment recipe() {
        return DrinkRecipes.of(DrinkRecipes.OXIDIZING, this.items.get(INPUT));
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack leaves = this.items.get(INPUT);
        Treatment recipe = this.recipe();
        if (recipe == null) {
            this.turning = 0;
            this.progress = 0;
            return;
        }
        if (leaves.getCount() > this.turning) {
            this.progress = this.progress * this.turning / leaves.getCount();
        }
        this.turning = leaves.getCount();
        if (++this.progress >= this.all()) {
            this.items.set(OUTPUT, recipe.output().copyWithCount(leaves.getCount()));
            this.items.set(INPUT, ItemStack.EMPTY);
            this.progress = 0;
            this.turning = 0;
            this.setChanged();
        }
        this.keepProgress(this.progress);
    }

    @Override
    protected boolean working() {
        return this.recipe() != null;
    }

    @Override
    protected MachineStatus statusKind() {
        return this.working() ? MachineStatus.RUNNING : MachineStatus.IDLE;
    }

    /** What lies on it: 0 nothing, 1 to {@link #SHADES} leaves turning, from green, one more for leaves that are done. */
    @Override
    protected int look() {
        return !this.items.get(OUTPUT).isEmpty() ? SHADES + 1 : this.recipe() == null ? 0 : Math.clamp(1 + this.progress * SHADES / this.all(), 1, SHADES);
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.TEA_TRAY;
    }

    @Override
    public int done() {
        return this.progress;
    }

    @Override
    public int all() {
        Treatment recipe = this.recipe();
        return recipe == null ? 0 : recipe.ticks();
    }

    @Override
    public boolean hasRedstoneMode() {
        return false;
    }

    @Override
    public Component status() {
        if (!this.items.get(OUTPUT).isEmpty()) {
            return Component.translatable("nookcask.tea_tray.done");
        }
        return this.recipe() == null ? Component.translatable("nookcask.tea_tray.idle")
                : Component.translatable("nookcask.tea_tray.turning", this.progress * 100 / this.all());
    }

    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkCafe.TEA_LEAVES) ? Component.translatable("nookcask.tea.wither_first")
                : stack.is(DrinkCafe.WITHERED_TEA_LEAVES.get()) ? Component.translatable("nookcask.tea.roll_first")
                : DrinkRecipes.of(DrinkRecipes.OXIDIZING, stack) != null && this.covered()
                        ? Component.translatable("nookcask.tea_tray.done") : null;
    }

    @Override
    public int getMaxStackSize() {
        return HOLDS;
    }

    /** Whether leaves that are done lie on it: on the client too, as it is seen there. */
    private boolean covered() {
        return this.seenLook() > SHADES;
    }

    /** Fresh rolled leaves wait until the ones that are done are off it. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && !this.covered() && DrinkRecipes.of(DrinkRecipes.OXIDIZING, stack) != null;
    }

    /** A hopper would lay a whole stack on it: it asks no container how much a slot takes. */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return super.canPlaceItemThroughFace(slot, stack, side) && this.items.get(slot).getCount() < HOLDS;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {INPUT, OUTPUT};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {OUTPUT, INPUT};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("turning", this.turning);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.turning = input.getIntOr("turning", 0);
    }
}
