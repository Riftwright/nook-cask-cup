package dev.nookcask.brewery;

import java.util.Map;
import java.util.function.BiConsumer;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Process;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.machine.ProcessMachineBlockEntity;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Pot Still: a copper pot, two blocks tall with its swan neck, over a fire. It runs twice, as a pot still is run
 * ({@code nookcask:distilling}): the wash in the pot boils off as low wines, half as much, into a receiver of their own;
 * when the pot has no more wash to run, the low wines go back over the fire and come off as new make, a third of the wash
 * in all, into the spirit receiver. Nobody carries the low wines between: a full pot's are a bucket and a half, which no
 * bucket takes up whole, and by hand the still stood stuck there (a reviewer, 2026-12-21). A pipe that leads to another
 * still takes them there instead, a wash still beside a spirit still; one that leads elsewhere - to a cask, to a tank
 * that would take anything - takes the new make alone, and so does a pipe that draws from it.
 * It needs heat under it, as Nookworks' Iron Pot does, or a lit campfire.
 */
public class PotStillBlockEntity extends ProcessMachineBlockEntity implements HeatUser {
    public static final int WASH = 3_000;
    /** The low wines of a full pot. */
    public static final int LOW_WINES = 1_500;
    /**
     * New make: those give a bucket, and there is room beyond one, so that whatever a pipe has left in it a full bucket
     * still comes together (with room for a bucket alone, 900 mB of it was too much for a batch more and too little to draw).
     */
    public static final int SPIRIT = 1_500;

    private final Tank low;
    /** Whether it is on its second run, over the low wines. */
    private boolean again;

    public PotStillBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.POT_STILL_ENTITY.get(), pos, state, 0, DrinkRecipes.DISTILLING, WASH, SPIRIT);
        this.low = this.tank("low", LOW_WINES, fluid -> true, false);
    }

    @Override
    protected Tank from() {
        return this.again ? this.low : this.in;
    }

    /** What can be distilled again waits for that; the rest is spirit. */
    @Override
    protected Tank into(Process recipe) {
        return distilled(recipe.fluid()) ? this.low : this.out;
    }

    private static boolean distilled(Fluid fluid) {
        return DrinkRecipes.of(DrinkRecipes.DISTILLING, fluid) != null;
    }

    /** Low wines: made here, and run again. */
    @Override
    protected boolean comesBack(Fluid fluid) {
        Process recipe = DrinkRecipes.of(DrinkRecipes.DISTILLING, fluid);
        return recipe != null && !distilled(recipe.fluid());
    }

    /** Whether {@code tank} holds a batch to run, and - {@code room} - there is room for what it gives. */
    private boolean batch(Tank tank, boolean room) {
        Process recipe = DrinkRecipes.of(DrinkRecipes.DISTILLING, tank.fluid());
        return recipe != null && tank.amount() >= recipe.in() && (!room || this.into(recipe).room(recipe.fluid()) >= recipe.out());
    }

    /**
     * Which run is on: the pot's wash first, all it can; then the low wines, and once begun on those until they are gone -
     * or, the spirit receiver full, back to the wash there is still room for.
     */
    private void chooseRun() {
        boolean first = this.batch(this.in, true);
        boolean second = this.batch(this.low, true);
        boolean waiting = this.batch(this.low, false);
        if (this.again ? !second && (first || !waiting) : !first && (second || waiting && !this.batch(this.in, false))) {
            this.again = !this.again;
            this.setChanged();
        }
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.chooseRun();
        super.work(level, pos, state);
    }

    @Override
    protected boolean conditions(ServerLevel level) {
        return Heat.under(level, this.worldPosition);
    }

    /** Either run it can do, whichever is on: between the two its heat stays on. */
    @Override
    public boolean wantsHeat() {
        return (this.batch(this.in, true) || this.batch(this.low, true)) && this.redstoneAllows();
    }

    @Override
    protected MachineStatus wanting() {
        return MachineStatus.NO_FUEL;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.POT_STILL;
    }

    @Override
    public boolean fire() {
        return this.level != null && Heat.under(this.level, this.worldPosition);
    }

    @Override
    public Component status() {
        boolean cold = this.level != null && !Heat.under(this.level, this.worldPosition);
        return this.statusFor("pot_still", cold, Component.translatable("nookcask.machine.no_heat"));
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[0];
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int[] takeOrder() {
        return new int[0];
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        super.keep(kept);
        kept.accept("again", this.again ? 1 : 0);
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        this.again = kept.getOrDefault("again", 0) != 0;
        super.restoreKept(kept);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("again", this.again);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        this.again = input.getBooleanOr("again", false);
        super.loadAdditional(input);
    }
}
