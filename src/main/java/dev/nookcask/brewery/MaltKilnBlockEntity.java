package dev.nookcask.brewery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Treatment;
import dev.nookcask.machine.Firebox;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Malt Kiln: barley on the slats of its tray is steeped in its water, let sprout and then dried over its fire into malt
 * ({@code nookcask:malting}) - the three steps of a maltings in one, as Nook Technology folds the fine steps of its works. It
 * needs water (by bucket or pipe) and heat: fuel behind its door ({@link Firebox}; the user, 2026-12-25: the door was drawn, and
 * nothing went in), or heat under it, as Nookworks' Iron Pot, or a lit campfire - then it burns none of its own.
 */
public class MaltKilnBlockEntity extends DrinkMachineBlockEntity implements HeatUser {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int FUEL = 2;
    public static final int WATER = 2_000;
    /** Ticks it waits for an Electric Stove under it before it lights fuel of its own: with power, that comes on a tick after it is asked. */
    private static final int STOVE_COMES_ON = 5;

    private final Tank water;
    private final Firebox fire = new Firebox(this, FUEL);
    private int progress;
    /** The grain the batch under way is of: other grain starts it over. */
    private @Nullable Item malting;
    private boolean ran;
    /** Ticks it has had work and no heat under it (not saved). */
    private int cold;

    public MaltKilnBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.MALT_KILN_ENTITY.get(), pos, state, 3, 0, 0);
        this.water = this.tank("water", WATER, fluid -> fluid == Fluids.WATER, true);
    }

    private @Nullable Treatment recipe() {
        return DrinkRecipes.of(DrinkRecipes.MALTING, this.items.get(INPUT));
    }

    /** Grain, the water to steep it and room for the malt: work for its fire, or for heat under it. */
    @Override
    public boolean wantsHeat() {
        Treatment recipe = this.recipe();
        return recipe != null && this.water.amount() >= recipe.water() && this.fits(OUTPUT, recipe.output()) && this.redstoneAllows();
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.ran = false;
        Item grain = this.items.get(INPUT).isEmpty() ? null : this.items.get(INPUT).getItem();
        if (grain != this.malting) {
            this.malting = grain;
            this.progress = 0;
        }
        Treatment recipe = this.recipe();
        boolean wants = recipe != null && this.wantsHeat();
        boolean under = wants && Heat.under(level, pos);
        this.cold = wants && !under ? this.cold + 1 : 0;
        this.fire.tick(level, this.cold > 0 && (this.cold > STOVE_COMES_ON || !Heat.coming(level, pos)));
        if (!wants || !under && !this.fire.burns()) {
            return;
        }
        this.ran = true;
        if (++this.progress < MachineTuning.time(recipe.ticks())) {
            this.keepProgress(this.progress);
            return;
        }
        this.progress = 0;
        this.items.get(INPUT).shrink(1);
        Tanks.set(this.water.handler(), Fluids.WATER, this.water.amount() - recipe.water());
        this.insert(OUTPUT, recipe.output());
        this.setChanged();
    }

    /** Its lamp, the fire behind its door: while it works, and while the piece of fuel lit for that burns on. */
    @Override
    protected boolean working() {
        return this.ran || this.fire.burns();
    }

    @Override
    protected boolean stopsOnRedstone() {
        return true;
    }

    @Override
    protected MachineStatus statusKind() {
        Treatment recipe = this.recipe();
        if (recipe == null) {
            return MachineStatus.IDLE;
        }
        if (this.heldByRedstone()) {
            return MachineStatus.REDSTONE;
        }
        if (this.water.amount() < recipe.water()) {
            return MachineStatus.LOW_WATER;
        }
        if (!this.fits(OUTPUT, recipe.output())) {
            return MachineStatus.OUTPUT_BLOCKED;
        }
        return this.ran ? MachineStatus.RUNNING : MachineStatus.NO_FUEL;
    }

    @Override
    protected int[] shownSlots() {
        return new int[] {INPUT, OUTPUT};
    }

    /** None over an empty tray, its fire burning on. */
    @Override
    public boolean steams() {
        return !this.shownItem(INPUT).isEmpty();
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.MALT_KILN;
    }

    @Override
    public int done() {
        return this.progress;
    }

    @Override
    public int all() {
        Treatment recipe = this.recipe();
        return recipe == null ? 0 : MachineTuning.time(recipe.ticks());
    }

    @Override
    public boolean fire() {
        return this.fire.burns() || this.level != null && Heat.under(this.level, this.worldPosition);
    }

    @Override
    public Component status() {
        Treatment recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyAt(OUTPUT);
            return ready != null ? ready : Component.translatable(this.water.amount() > 0 ? "nookcask.malt_kiln.no_barley" : "nookcask.malt_kiln.idle");
        }
        if (this.water.amount() < recipe.water()) {
            return Component.translatable("nookcask.machine.no_water");
        }
        if (!this.fits(OUTPUT, recipe.output())) {
            return Component.translatable("nookcask.machine.output_full");
        }
        if (this.level != null && !this.fire() && !this.fire.laid()) {
            return Component.translatable("nookcask.malt_kiln.no_heat");
        }
        ItemStack in = this.items.get(INPUT);
        return Component.translatable("nookcask.malt_kiln.working", in.getCount(), in.getHoverName(),
                Math.min(99, MachineTuning.percent(this.progress, MachineTuning.time(recipe.ticks()))));
    }

    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkMachines.MALT) && DrinkRecipes.of(DrinkRecipes.MALTING, stack) == null
                ? Component.translatable("nookcask.malt_kiln.malted") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        boolean grain = DrinkRecipes.of(DrinkRecipes.MALTING, stack) != null;
        return slot == INPUT && grain || slot == FUEL && !grain && Firebox.fuel(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[] {OUTPUT, FUEL} : new int[] {INPUT, OUTPUT, FUEL};
    }

    /** Its malt, and what a burnt fuel leaves (a lava bucket's bucket). */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT || this.fire.leaves(slot, stack);
    }

    @Override
    public int[] takeOrder() {
        return new int[] {OUTPUT, INPUT, FUEL};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        this.fire.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.fire.load(input);
        this.malting = this.items.get(INPUT).isEmpty() ? null : this.items.get(INPUT).getItem();
    }
}
