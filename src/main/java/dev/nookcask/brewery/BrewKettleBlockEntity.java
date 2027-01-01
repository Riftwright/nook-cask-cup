package dev.nookcask.brewery;

import java.util.Map;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Mashing;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkTags;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The Brew Kettle: a copper kettle under a domed lid with its vapour stack. Malt grist (malt cracked on Nookworks' Hand
 * Quern) and water put in are mashed into wort ({@code nookcask:mashing}) - mash tun, lauter tun and kettle of a brewhouse
 * in one, and its screen tells the two steps apart. With hops in its hop basket the wort is boiled with them after the
 * mash, takes their bitterness and comes out hopped, for beer; without, it comes out as soon as it is mashed, unboiled, as
 * a distiller's is, for the wash a whisky is distilled from (the user, 2026-12-21: 「ウイスキーの工程も増やして」). A
 * handful of hops does for a bucket of wort. It needs water and heat under it.
 * <p>
 * Once it has brewed hopped wort it goes on so: out of hops, it waits and says so rather than brew plain wort into a
 * beer line (the Tec session's review, 2026-12-08). Emptied of its grain by hand, that brew is over - the hops in the boil
 * go with it - and the next is plain if no hops are put in. Taking some of either out, to have it back, changes nothing;
 * nor do the hops taken out of the basket take those already in the boil with them.
 * <p>
 * Hops put in once there is plain wort in its tank are boiled into that wort, all of it at once, a handful a bucket as ever
 * ({@link #boilIn}); before, the kettle stood still until the wort was drawn off (a newcomer's snag; the user, 2026-12-22).
 * No pipe has that wort until it is hopped: it ran off plain while it boiled (a review, 2026-12-26).
 */
public class BrewKettleBlockEntity extends DrinkMachineBlockEntity implements HeatUser {
    public static final int GRAIN = 0;
    public static final int HOPS = 1;
    public static final int CAPACITY = 2_000;
    /** mB of wort a handful of hops seasons. */
    public static final int PER_HOPS = 1_000;

    private final Tank water;
    private final Tank wort;
    private int progress;
    /** mB of wort the hops in the boil still season. */
    private int hopsLeft;
    /** Ticks the hops put in late have boiled in the plain wort of its tank. */
    private int lateBoil;
    /** It has brewed hopped wort since a hand last emptied it: it brews no plain wort until one does. */
    private boolean hoppedRun;
    /** The grain the boil under way is of: other grain starts it over. */
    private @Nullable Item boiling;
    private boolean ran;

    public BrewKettleBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.BREW_KETTLE_ENTITY.get(), pos, state, 2, 0, 0);
        this.water = this.tank("water", CAPACITY, fluid -> fluid == Fluids.WATER, true);
        this.wort = this.tank("wort", CAPACITY, fluid -> true, false);
    }

    private @Nullable Mashing recipe() {
        return DrinkRecipes.of(DrinkRecipes.MASHING, this.items.get(GRAIN));
    }

    private boolean hopped() {
        return this.hopsLeft > 0 || !this.items.get(HOPS).isEmpty();
    }

    /** Whether the next wort of {@code recipe} is hopped: there are hops, or this brew has been. */
    private boolean brewsHopped(Mashing recipe) {
        return recipe.hopped().isPresent() && (this.hoppedRun || this.hopped());
    }

    /** Whether it waits for hops: a hopped brew with too few left. */
    private boolean outOfHops(Mashing recipe) {
        return this.brewsHopped(recipe) && this.hopsFor(recipe) > this.items.get(HOPS).getCount();
    }

    /** Handfuls of hops to go in for a brew of {@code recipe}: one for every bucket begun, beyond what is in the boil still. */
    private int hopsFor(Mashing recipe) {
        return Math.max(0, Math.ceilDiv(recipe.amount(), PER_HOPS) - Math.ceilDiv(this.hopsLeft, PER_HOPS));
    }

    /** How the plain wort in its tank was made, when there are hops to boil into it now; else null. */
    private @Nullable Mashing late() {
        return this.wort.amount() > 0 && this.hopped() ? DrinkRecipes.mashedInto(this.wort.fluid()) : null;
    }

    /** The plain wort in its tank, while there are hops for it: short of a handful, or of a fire, it waits for that. */
    @Override
    protected boolean unfinished(Tank tank) {
        return tank == this.wort && this.late() != null;
    }

    /** Handfuls of hops the plain wort in its tank takes beyond those there are. */
    private int hopsShort() {
        int wanted = (Math.max(0, this.wort.amount() - this.hopsLeft) + PER_HOPS - 1) / PER_HOPS;
        return Math.max(0, wanted - this.items.get(HOPS).getCount());
    }

    /** Ticks the plain wort in its tank boils with its hops: as long as its brews would have, had the hops been in from the start. */
    private int lateTicks(Mashing late) {
        int brews = (this.wort.amount() + late.amount() - 1) / late.amount();
        return Math.max(1, MachineTuning.time(late.boil()) * brews);
    }

    /** A brew it has the grist, the water and the hops for, and room; or, for the plain wort in its tank, all the hops that takes. */
    @Override
    public boolean wantsHeat() {
        if (!this.redstoneAllows()) {
            return false;
        }
        if (this.late() != null) {
            return this.hopsShort() == 0;
        }
        Mashing recipe = this.recipe();
        return recipe != null && this.water.amount() >= recipe.water() && !this.outOfHops(recipe)
                && this.wort.room(recipe.fluid(this.brewsHopped(recipe))) >= recipe.amount();
    }

    private void boilIn(ServerLevel level, BlockPos pos, Mashing late) {
        if (!this.wantsHeat() || !Heat.under(level, pos)) {
            return;
        }
        this.ran = true;
        if (++this.lateBoil < this.lateTicks(late)) {
            this.keepProgress(this.lateBoil);
            return;
        }
        this.lateBoil = 0;
        int amount = this.wort.amount();
        while (this.hopsLeft < amount) {
            this.items.get(HOPS).shrink(1);
            this.hopsLeft += PER_HOPS;
        }
        this.hopsLeft -= amount;
        this.hoppedRun = true;
        Tanks.set(this.wort.handler(), late.fluid(true), amount);
        this.setChanged();
    }

    @Override
    public void takenByHand(int slot) {
        if (!this.items.get(slot).isEmpty()) {
            return;
        }
        this.hoppedRun = false;
        if (this.items.get(GRAIN).isEmpty()) {
            this.hopsLeft = 0;
        }
        if (!this.hopped()) {
            this.progress = 0;
        }
        this.setChanged();
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.ran = false;
        Item grain = this.items.get(GRAIN).isEmpty() ? null : this.items.get(GRAIN).getItem();
        if (grain != this.boiling) {
            this.boiling = grain;
            this.progress = 0;
        }
        Mashing late = this.late();
        if (late != null) {
            this.boilIn(level, pos, late);
            return;
        }
        this.lateBoil = 0;
        Mashing recipe = this.recipe();
        if (recipe == null || !this.wantsHeat() || !Heat.under(level, pos)) {
            return;
        }
        boolean hops = this.brewsHopped(recipe);
        Fluid made = recipe.fluid(hops);
        this.ran = true;
        if (++this.progress < MachineTuning.time(recipe.ticks(hops))) {
            this.keepProgress(this.progress);
            return;
        }
        this.progress = 0;
        this.items.get(GRAIN).shrink(1);
        Tanks.set(this.water.handler(), Fluids.WATER, this.water.amount() - recipe.water());
        Tanks.set(this.wort.handler(), made, this.wort.amount() + recipe.amount());
        if (hops) {
            int more = this.hopsFor(recipe);
            if (more > 0) {
                this.hoppedRun = true; // (not from what is left of hops whose fellows were taken out: that ends with them)
                this.items.get(HOPS).shrink(more);
                this.hopsLeft += more * PER_HOPS;
            }
            this.hopsLeft = Math.max(0, this.hopsLeft - recipe.amount());
        }
        this.setChanged();
    }

    @Override
    protected boolean working() {
        return this.ran;
    }

    @Override
    protected boolean stopsOnRedstone() {
        return true;
    }

    @Override
    protected MachineStatus statusKind() {
        Mashing recipe = this.recipe();
        boolean late = this.late() != null;
        if (recipe == null && !late) {
            return MachineStatus.IDLE;
        }
        if (this.heldByRedstone()) {
            return MachineStatus.REDSTONE;
        }
        if (late) {
            return this.hopsShort() > 0 ? MachineStatus.NO_REAGENT : this.ran ? MachineStatus.RUNNING : MachineStatus.NO_FUEL;
        }
        if (this.water.amount() < recipe.water()) {
            return MachineStatus.LOW_WATER;
        }
        if (this.outOfHops(recipe)) {
            return MachineStatus.NO_REAGENT;
        }
        if (this.wort.room(recipe.fluid(this.brewsHopped(recipe))) < recipe.amount()) {
            return MachineStatus.TANK_FULL;
        }
        return this.ran ? MachineStatus.RUNNING : MachineStatus.NO_FUEL;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.BREW_KETTLE;
    }

    @Override
    public int done() {
        return this.late() != null ? this.lateBoil : this.progress;
    }

    @Override
    public int all() {
        Mashing late = this.late();
        if (late != null) {
            return this.lateTicks(late);
        }
        Mashing recipe = this.recipe();
        return recipe == null ? 0 : MachineTuning.time(recipe.ticks(this.brewsHopped(recipe)));
    }

    @Override
    public boolean fire() {
        return this.level != null && Heat.under(this.level, this.worldPosition);
    }

    @Override
    public Component status() {
        Mashing late = this.late();
        if (late != null) {
            return this.hopsShort() > 0 ? Component.translatable("nookcask.brew_kettle.more_hops", this.hopsShort())
                    : !this.fire() ? Component.translatable("nookcask.machine.no_heat")
                    : Component.translatable("nookcask.brew_kettle.boiling", new FluidStack(late.fluid(true), 1).getHoverName(),
                            Math.min(99, MachineTuning.percent(this.lateBoil, this.lateTicks(late))));
        }
        Mashing recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyIn(this.wort);
            return ready != null ? ready : Component.translatable(this.water.amount() > 0 ? "nookcask.brew_kettle.no_grist" : "nookcask.brew_kettle.idle");
        }
        if (this.water.amount() < recipe.water()) {
            return Component.translatable("nookcask.machine.no_water");
        }
        if (this.outOfHops(recipe)) {
            return Component.translatable("nookcask.brew_kettle.no_hops");
        }
        Fluid made = recipe.fluid(this.brewsHopped(recipe));
        if (this.wort.room(made) < recipe.amount()) {
            return noRoom(this.wort, made);
        }
        if (this.level != null && !Heat.under(this.level, this.worldPosition)) {
            return Component.translatable("nookcask.machine.no_heat");
        }
        boolean hops = this.brewsHopped(recipe);
        boolean boiling = hops && this.progress >= MachineTuning.time(recipe.ticks());
        return Component.translatable(boiling ? "nookcask.brew_kettle.boiling" : "nookcask.brew_kettle.mashing",
                new FluidStack(made, 1).getHoverName(),
                Math.min(99, MachineTuning.percent(this.progress, MachineTuning.time(recipe.ticks(hops)))));
    }

    /** It takes the grist: barley is malted first, and malt ground. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        if (DrinkRecipes.of(DrinkRecipes.MASHING, stack) != null) {
            return null;
        }
        return stack.is(DrinkTags.BARLEY) ? Component.translatable("nookcask.brew_kettle.malt_first")
                : stack.is(DrinkMachines.MALT) ? Component.translatable("nookcask.brew_kettle.grind_first") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == GRAIN ? DrinkRecipes.of(DrinkRecipes.MASHING, stack) != null : slot == HOPS && stack.is(DrinkTags.HOPS);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {GRAIN, HOPS};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {HOPS, GRAIN};
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        kept.accept("hops_left", this.hopsLeft);
        kept.accept("hopped_run", this.hoppedRun ? 1 : 0);
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        this.hopsLeft = kept.getOrDefault("hops_left", 0);
        this.hoppedRun = kept.getOrDefault("hopped_run", 0) != 0;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("hops_left", this.hopsLeft);
        output.putInt("late_boil", this.lateBoil);
        output.putBoolean("hopped_run", this.hoppedRun);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.hopsLeft = input.getIntOr("hops_left", 0);
        this.lateBoil = input.getIntOr("late_boil", 0);
        this.hoppedRun = input.getBooleanOr("hopped_run", false);
        this.boiling = this.items.get(GRAIN).isEmpty() ? null : this.items.get(GRAIN).getItem();
    }
}
