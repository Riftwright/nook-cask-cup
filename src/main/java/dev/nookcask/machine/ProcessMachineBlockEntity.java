package dev.nookcask.machine;

import java.util.Map;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkRecipes.Process;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * A machine that makes one liquid into another with time ({@link Process}): poured into its {@code in} tank, it is worked
 * a batch at a time into its {@code out} tank, so long as what the batch needs is there - heat under a still, charcoal in
 * a filter ({@link #conditions}) - and there is room for what it makes, its byproducts too: it waits rather than lose
 * any. A batch is {@link Process#in} at a time, or the whole tank for a machine that works its whole charge
 * ({@link #wholeCharge}). A batch left half done goes on where it stopped; another liquid poured in starts it over.
 * Its time goes by Nookworks' machine-time setting ({@link MachineTuning#time}), and a redstone signal stops it, as
 * Nookworks' machines stop by default.
 */
public abstract class ProcessMachineBlockEntity extends DrinkMachineBlockEntity {
    /** A full tank worked as one charge takes this many times one batch's time (the Tec session's review, 2026-12-08). */
    public static final int FULL_CHARGE_TIMES = 4;

    protected final Tank in;
    protected final Tank out;
    private final DataMapType<Fluid, Process> map;
    /** Ticks into the batch; mB of the liquid worked since its last byproduct. */
    protected int progress;
    protected int taken;
    /** The liquid the batch under way, and {@link #taken}, are of: another poured in starts both over. */
    private Fluid workingOn = Fluids.EMPTY;
    /** What its item keeps begins so with the name of that liquid after it: its tank may have been emptied of it since. */
    private static final String WORKING_ON = "working_on:";
    private boolean ran;

    protected ProcessMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots,
            DataMapType<Fluid, Process> map, int inCapacity, int outCapacity) {
        super(type, pos, state, slots, 0, 0);
        this.map = map;
        this.in = this.tank("in", inCapacity, fluid -> DrinkRecipes.of(map, fluid) != null, true);
        this.out = this.tank("out", outCapacity, fluid -> true, false);
    }

    /** The tank the work draws from now, and the one what {@code recipe} makes goes into (a still's second run has its own). */
    protected Tank from() {
        return this.in;
    }

    protected Tank into(Process recipe) {
        return this.out;
    }

    public @Nullable Process recipe() {
        return DrinkRecipes.of(this.map, this.from().fluid());
    }

    @Override
    public boolean dregs(Tank tank) {
        Process recipe = DrinkRecipes.of(this.map, tank.fluid());
        return tank == this.in && recipe != null && tank.amount() < recipe.in();
    }

    /** What else a batch needs to go on (heat, charcoal); a machine says why not in its {@link #status}. */
    protected boolean conditions(ServerLevel level) {
        return true;
    }

    /** What it waits for when {@link #conditions} are not met, in Nookworks' words: its stop alert goes by it. */
    protected MachineStatus wanting() {
        return MachineStatus.IDLE;
    }

    /** After a batch of {@code charge} mB: what it used up beside its liquid. */
    protected void batchDone(ServerLevel level, Process recipe, int charge) {}

    /** The slot a byproduct goes into, or -1 for none. */
    protected int byproductSlot() {
        return -1;
    }

    /** Whether a batch is all the tank holds (as a fermenter works its whole charge at once), not one recipe's worth. */
    protected boolean wholeCharge() {
        return false;
    }

    @Override
    protected boolean stopsOnRedstone() {
        return true;
    }

    /**
     * mB the batch works now: one recipe's worth, or for a whole charge all the tank holds, in whole recipes, that its
     * out-tank has room for; 0 for none.
     */
    public int charge(Process recipe) {
        int batches = this.from().amount() / recipe.in();
        if (!this.wholeCharge()) {
            batches = Math.min(batches, 1);
        }
        batches = Math.min(batches, this.into(recipe).room(recipe.fluid()) / recipe.out());
        return Math.max(0, batches) * recipe.in();
    }

    /**
     * Ticks a batch of {@code charge} mB takes: the recipe's time for one recipe's worth; a whole charge takes longer as
     * the tank is fuller, up to {@link #FULL_CHARGE_TIMES} times as long for a full tank, so a full tank is the most
     * made in a day.
     */
    public int batchTime(Process recipe, int charge) {
        int base = recipe.ticks();
        int room = this.from().capacity() - recipe.in();
        if (this.wholeCharge() && room > 0 && charge > recipe.in()) {
            base += (int) ((long) (FULL_CHARGE_TIMES - 1) * recipe.ticks() * Math.min(room, charge - recipe.in()) / room);
        }
        return MachineTuning.time(base);
    }

    /** Byproducts a batch of {@code charge} mB gives at its end. */
    private int due(Process recipe, int charge) {
        return recipe.byproduct().isPresent() && this.byproductSlot() >= 0 ? (this.taken + charge) / recipe.every() : 0;
    }

    /** Whether the byproducts a batch of {@code charge} gives all fit: it waits rather than lose any. */
    protected boolean byproductsFit(Process recipe, int charge) {
        int due = this.due(recipe, charge);
        return due == 0 || this.fits(this.byproductSlot(), new ItemStack(recipe.byproduct().get(), due));
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.ran = false;
        Tank from = this.from();
        Fluid now = from.fluid();
        if (now != Fluids.EMPTY && now != this.workingOn) {
            this.workingOn = now;
            this.progress = 0;
            this.taken = 0;
            this.setChanged();
        }
        Process recipe = this.recipe();
        int charge = recipe == null ? 0 : this.charge(recipe);
        if (recipe == null || charge == 0 || !this.byproductsFit(recipe, charge) || !this.redstoneAllows() || !this.conditions(level)) {
            return;
        }
        this.ran = true;
        if (++this.progress < this.batchTime(recipe, charge)) {
            this.keepProgress(this.progress);
            return;
        }
        this.progress = 0;
        Tank into = this.into(recipe);
        Tanks.set(from.handler(), from.fluid(), from.amount() - charge);
        Tanks.set(into.handler(), recipe.fluid(), into.amount() + charge / recipe.in() * recipe.out());
        int due = this.due(recipe, charge);
        if (recipe.byproduct().isPresent() && this.byproductSlot() >= 0) {
            this.taken = this.taken + charge - due * recipe.every();
            if (due > 0) {
                ItemStack over = this.insert(this.byproductSlot(), new ItemStack(recipe.byproduct().get(), due));
                while (!over.isEmpty()) { // (more than a stack at once, by a pack's numbers)
                    Block.popResource(level, this.getBlockPos().above(), over.split(over.getMaxStackSize()));
                }
            }
        }
        this.batchDone(level, recipe, charge);
        this.setChanged();
    }

    @Override
    protected boolean working() {
        return this.ran;
    }

    @Override
    public int done() {
        return this.progress;
    }

    @Override
    public int all() {
        Process recipe = this.recipe();
        return recipe == null ? 0 : this.batchTime(recipe, Math.max(recipe.in(), this.charge(recipe)));
    }

    /** How far the batch is, in percent. */
    protected int percent() {
        Process recipe = this.recipe();
        if (recipe == null) {
            return 0;
        }
        int charge = Math.max(recipe.in(), this.charge(recipe));
        return Math.min(99, MachineTuning.percent(this.progress, this.batchTime(recipe, charge)));
    }

    @Override
    protected MachineStatus statusKind() {
        Process recipe = this.recipe();
        if (this.from().amount() == 0 || recipe != null && this.from().amount() < recipe.in()) {
            return MachineStatus.IDLE;
        }
        if (this.heldByRedstone()) {
            return MachineStatus.REDSTONE;
        }
        if (recipe == null) {
            return MachineStatus.NO_REAGENT;
        }
        int charge = this.charge(recipe);
        if (charge == 0) {
            return MachineStatus.TANK_FULL;
        }
        if (!this.byproductsFit(recipe, charge)) {
            return MachineStatus.OUTPUT_BLOCKED;
        }
        return this.ran ? MachineStatus.RUNNING : this.wanting();
    }

    /**
     * On a tall machine: whether something that could take what it makes is joined to the upper half, where nothing is let out, and nothing to
     * the lower half's sides or foot, where it is. A pipe set to pull (Nookworks' Wrench) draws from the upper half too.
     */
    private boolean pipedOnlyAbove() {
        if (!(this.level instanceof ServerLevel server) || !(this.getBlockState().getBlock() instanceof TallMachineBlock)) {
            return false;
        }
        BlockPos upper = this.worldPosition.above();
        boolean above = false;
        for (Direction side : Direction.values()) {
            if (this.pushesOut(side) && !this.fedAt(side) && takesLiquid(server, this.worldPosition, side)) {
                return false;
            }
            if (side != Direction.DOWN && takesLiquid(server, upper, side)) {
                if (server.getBlockEntity(upper.relative(side)) instanceof FluidPipeBlockEntity pipe && pipe.pullsFrom(side.getOpposite())) {
                    return false;
                }
                above = true;
            }
        }
        return above;
    }

    /** Whether what stands on {@code side} of {@code pos} has a way in for liquid there: a joined pipe, a tank, a machine. */
    private static boolean takesLiquid(ServerLevel level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return level.isLoaded(next) && level.getCapability(Capabilities.Fluid.BLOCK, next, side.getOpposite()) != null;
    }

    /**
     * The common lines: what it made held in by pipes joined only where nothing is let out ({@link #pipedOnlyAbove}; the
     * user, 2026-12-20), once it has no work to do; what it has made, with nothing left in to work ({@link #readyIn}); nothing in, a tank full (or holding another liquid, to be drawn off), its byproducts with no
     * room, waiting for {@code wanting} ({@code missing} true), else working the liquid in, with how far the batch is.
     */
    protected Component statusFor(String machine, boolean missing, Component wanting) {
        Process recipe = this.recipe();
        if (this.out.amount() > 0 && (recipe == null || this.charge(recipe) == 0) && this.pipedOnlyAbove()) {
            return Component.translatable("nookcask.machine.way_out");
        }
        Tank from = this.from();
        if (from.amount() == 0 || recipe != null && from.amount() < recipe.in()) {
            Component ready = this.readyIn(this.out);
            if (ready == null && this.byproductSlot() >= 0) {
                ready = this.readyAt(this.byproductSlot());
            }
            if (ready != null) {
                return ready;
            }
        }
        if (from.amount() == 0) {
            return Component.translatable("nookcask." + machine + ".idle");
        }
        Component liquid = from.handler().getResource(0).toStack(1).getHoverName();
        if (recipe == null) {
            return Component.translatable("nookcask.machine.not_this_liquid", liquid);
        }
        if (from.amount() < recipe.in()) {
            return Component.translatable("nookcask.machine.needs_more", liquid, Decimals.grouped(recipe.in()));
        }
        int charge = this.charge(recipe);
        if (charge == 0) {
            Tank into = this.into(recipe);
            Fluid held = into.fluid();
            return held != Fluids.EMPTY && held != recipe.fluid()
                    ? Component.translatable("nookcask.machine.tank_holds", Tanks.held(into.handler()).getHoverName())
                    : Component.translatable("nookcask.machine.tank_full");
        }
        if (!this.byproductsFit(recipe, charge)) {
            return Component.translatable("nookcask.machine.output_full");
        }
        if (missing) {
            return wanting;
        }
        return Component.translatable("nookcask." + machine + ".working", liquid, new FluidStack(recipe.fluid(), 1).getHoverName(),
                this.percent());
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        kept.accept("progress", this.progress);
        kept.accept("taken", this.taken);
        if (this.progress > 0 || this.taken > 0) {
            kept.accept(WORKING_ON + BuiltInRegistries.FLUID.getKey(this.workingOn), 1);
        }
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        this.workingOn = kept.keySet().stream().filter(name -> name.startsWith(WORKING_ON)).findFirst()
                .map(name -> Identifier.tryParse(name.substring(WORKING_ON.length()))).map(BuiltInRegistries.FLUID::getValue).orElse(this.from().fluid());
        this.progress = kept.getOrDefault("progress", 0);
        this.taken = kept.getOrDefault("taken", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("taken", this.taken);
        if (this.workingOn != Fluids.EMPTY) {
            output.putString("working_on", BuiltInRegistries.FLUID.getKey(this.workingOn).toString());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.taken = input.getIntOr("taken", 0);
        this.workingOn = input.getString("working_on").map(Identifier::tryParse).map(BuiltInRegistries.FLUID::getValue)
                .orElse(this.from().fluid());
    }
}
