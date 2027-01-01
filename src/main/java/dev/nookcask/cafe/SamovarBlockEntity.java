package dev.nookcask.cafe;

import org.jspecify.annotations.Nullable;

import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.Firebox;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Samovar: a brass urn with a chimney up its middle, its fire in the chimney's foot - charcoal, coal, peat, any of a
 * furnace's fuels, put in by hand or a hopper - heating the water round it, and a small teapot of strong tea on its
 * crown, warmed by what comes up the chimney. Black Tea Leaves go in the teapot; once the urn is on the boil, each
 * spoonful brews {@link #PER_LEAVES} mB of black tea - the strong brew let down with boiling water from the urn, two
 * cups to a spoon - into its tea tank. A cup set under its tap ({@link CupStand}) is poured full as soon as there is tea
 * for it. Pipes, bottles and a teapot draw the tea too.
 * <p>
 * Lit, it burns a piece of fuel through as a furnace does, and lights another only while there is tea to brew; it
 * comes to the boil in a few seconds and goes off it as slowly once the fire is out.
 */
public class SamovarBlockEntity extends DrinkMachineBlockEntity {
    public static final int FUEL = 0;
    public static final int LEAVES = 1;
    public static final int CUP = 2;
    public static final int WATER = 2_000;
    public static final int TEA = 2_000;
    /** mB of tea - and of water - a spoonful of leaves brews. */
    public static final int PER_LEAVES = 500;
    /** Ticks of fire it takes to come to the boil from cold; ticks a pot of tea takes to brew on the boil. */
    public static final int BOIL = 100;
    public static final int BREW = 160;

    private final Tank water;
    private final Tank tea;
    private final CupStand cup;
    private final Firebox fire = new Firebox(this, FUEL);
    /** How hot the urn is, up to {@link #boilTicks}; ticks into the brewing pot. */
    private int heat;
    private int progress;
    private boolean lit;

    public SamovarBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.SAMOVAR_ENTITY.get(), pos, state, 3, 0, 0);
        this.water = this.tank("water", WATER, fluid -> fluid == Fluids.WATER, true);
        this.tea = this.tank("tea", TEA, fluid -> fluid == teaFluid(), false);
        this.cup = this.cupStand(CUP);
    }

    private static Fluid teaFluid() {
        return DrinkLiquids.fluid(Liquid.BLACK_TEA);
    }

    /** Ticks it heats up for, and brews a pot, by Nookworks' work time setting as every machine's. */
    private static int boilTicks() {
        return MachineTuning.time(BOIL);
    }

    private static int brewTicks() {
        return MachineTuning.time(BREW);
    }

    /** Whether there is a pot of tea to brew: leaves, water for it and room for the tea. */
    private boolean wantsFire() {
        return !this.items.get(LEAVES).isEmpty() && this.water.amount() >= PER_LEAVES && this.tea.room(teaFluid()) >= PER_LEAVES
                && this.redstoneAllows();
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.cup.pourFrom(level, pos, this.tea);
        boolean wants = this.wantsFire();
        this.fire.tick(level, wants);
        this.lit = this.fire.burns();
        this.heat = this.lit ? Math.min(boilTicks(), this.heat + 1) : Math.max(0, this.heat - 1);
        if (this.lit && this.heat >= boilTicks() && wants) {
            if (++this.progress >= brewTicks()) {
                this.progress = 0;
                this.items.get(LEAVES).shrink(1);
                Tanks.set(this.water.handler(), Fluids.WATER, this.water.amount() - PER_LEAVES);
                Tanks.set(this.tea.handler(), teaFluid(), this.tea.amount() + PER_LEAVES);
            }
            this.keepProgress(this.progress);
        }
    }

    @Override
    protected boolean working() {
        return this.lit;
    }

    @Override
    protected boolean stopsOnRedstone() {
        return true;
    }

    /** It serves by its tap: pipes draw its tea, it pushes none out (onto a Keg it stood on, it emptied itself). */
    @Override
    protected boolean pushesOut(Direction side) {
        return false;
    }

    @Override
    protected MachineStatus statusKind() {
        if (this.items.get(LEAVES).isEmpty()) {
            return MachineStatus.IDLE;
        }
        if (this.heldByRedstone()) {
            return MachineStatus.REDSTONE;
        }
        if (this.water.amount() < PER_LEAVES) {
            if (this.tea.amount() >= CupStand.CUP) {
                return MachineStatus.IDLE; // there is tea to serve, and its line says that
            }
            return MachineStatus.LOW_WATER;
        }
        if (this.tea.room(teaFluid()) < PER_LEAVES) {
            return MachineStatus.FULL;
        }
        return this.fire.burns() ? MachineStatus.RUNNING : MachineStatus.NO_FUEL;
    }

    /** Not with neither water nor tea in it, its fire burning on. */
    @Override
    public boolean steams() {
        return !this.shown(0).isEmpty() || !this.shown(1).isEmpty();
    }

    /** Whether its fire burns now. */
    public boolean lit() {
        return this.lit;
    }

    public boolean boiling() {
        return this.heat >= boilTicks();
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.SAMOVAR;
    }

    /** The pot brewing; while the urn heats, its fire says so and the arrow waits. */
    @Override
    public int done() {
        return this.progress;
    }

    @Override
    public int all() {
        return brewTicks();
    }

    @Override
    public boolean fire() {
        return this.fire.burns();
    }

    @Override
    public Component status() {
        // as every machine that pours: the cup in it, then what it has to serve, then its work, then what it wants
        Component cup = this.cup.said();
        if (cup != null) {
            return cup;
        }
        if (this.tea.amount() >= CupStand.CUP) {
            return Component.translatable("nookcask.samovar.has_tea", Decimals.grouped(this.tea.amount()));
        }
        if (this.items.get(LEAVES).isEmpty()) {
            // what it has already is not asked for again
            boolean bare = this.water.amount() == 0 && !this.fire.burns() && this.items.get(FUEL).isEmpty();
            return Component.translatable(bare ? "nookcask.samovar.idle" : "nookcask.samovar.no_leaves");
        }
        if (this.water.amount() < PER_LEAVES) {
            return Component.translatable("nookcask.machine.no_water");
        }
        if (this.tea.room(teaFluid()) < PER_LEAVES) {
            return Component.translatable("nookcask.machine.tank_full");
        }
        if (!this.fire.burns()) {
            return Component.translatable("nookcask.samovar.no_fuel");
        }
        if (this.heat < boilTicks()) {
            return Component.translatable("nookcask.samovar.heating", MachineTuning.percent(this.heat, boilTicks()));
        }
        return Component.translatable("nookcask.samovar.brewing", Math.min(99, MachineTuning.percent(this.progress, brewTicks())));
    }

    /** Leaves on their way are not black tea yet: a player might well try them. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkCafe.TEA_LEAVES) || stack.is(DrinkCafe.WITHERED_TEA_LEAVES.get()) || stack.is(DrinkCafe.ROLLED_TEA_LEAVES.get())
                || stack.is(DrinkCafe.OXIDIZED_TEA_LEAVES.get()) ? Component.translatable("nookcask.samovar.fresh_leaves") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == CUP) {
            return this.takesCup(slot, stack);
        }
        if (slot == LEAVES) {
            return stack.is(DrinkCafe.BLACK_TEA_LEAVES.get());
        }
        return slot == FUEL && Firebox.fuel(stack) && !stack.is(DrinkCafe.BLACK_TEA_LEAVES.get());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {LEAVES, FUEL, CUP};
    }

    /** What a burnt fuel leaves (a lava bucket's bucket) is taken out, and a cup poured full; the fuel and leaves are not. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return this.fire.leaves(slot, stack) || this.cupDone(slot);
    }

    @Override
    public int[] takeOrder() {
        return new int[] {CUP, LEAVES, FUEL};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.fire.save(output);
        output.putInt("heat", this.heat);
        output.putInt("progress", this.progress);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fire.load(input);
        this.heat = input.getIntOr("heat", 0);
        this.progress = input.getIntOr("progress", 0);
        this.lit = this.fire.burns();
    }
}
