package dev.nookcask.cafe;

import java.util.Map;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.Eased;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * The Espresso Machine: an electric machine on a counter, fed Forge Energy (a Nookworks Generator and its Energy Cables,
 * or any mod's), water (a bucket, a pipe) and Ground Coffee (by hand, a hopper). With a cup set under its spout
 * ({@link CupStand}) its button, pressed, serves one: coffee it has standing in its tank is poured at once; with none, it
 * brews - one Ground Coffee and {@link CupStand#CUP} mB of water, pressed through by its boiler in a few seconds - and
 * pours that. A redstone pulse presses it too, and with no cup there brews into the tank, which pipes, bottles and a
 * teapot draw from. A brew is made only with power for all of it; one cut short by the power going waits for more.
 * Broken mid-brew, it keeps the brew in its item - the coffee and water it took - and finishes it where it is set down.
 */
public class CoffeeMachineBlockEntity extends DrinkMachineBlockEntity {
    public static final int COFFEE = 0;
    public static final int CUP = 1;
    public static final int WATER = 2_000;
    public static final int TANK = 1_000;
    public static final int CAPACITY = 8_000;
    public static final int INTAKE = 200;
    /** Power a tick of a brew takes, and the ticks a brew takes, before the server's machine settings. */
    public static final int FE_PER_TICK = 30;
    public static final int BREW_TICKS = 60;
    /**
     * Its pump is heard in pieces a second and a half long, the next laid over the end of the last after so many ticks, and none
     * begun with fewer than so many to go.
     */
    private static final int PIECE = 28;
    private static final int PIECE_LEAST = 20;

    private final Tank water;
    private final Tank coffee;
    private final CupStand cup;
    /** Ticks into the brew under way; -1 for none. */
    private int brewing = -1;
    /** Which of the pump's takes this brew is heard in: the same from its first piece to its last. */
    private long take;
    /** Pressed for a cup of what stands in its tank: poured as soon as the cup has slid under the spout. */
    private boolean serving;
    private boolean ran;

    public CoffeeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.COFFEE_MACHINE_ENTITY.get(), pos, state, 2, CAPACITY, INTAKE);
        this.water = this.tank("water", WATER, fluid -> fluid == Fluids.WATER, true);
        this.coffee = this.tank("coffee", TANK, fluid -> fluid == coffeeFluid(), false);
        this.cup = this.cupStand(CUP);
    }

    private static Fluid coffeeFluid() {
        return DrinkLiquids.fluid(Liquid.COFFEE);
    }

    public boolean brewing() {
        return this.brewing >= 0;
    }

    /** What a whole brew costs in power at the settings now. */
    private int brewCost() {
        return (int) Math.ceil(MachineTuning.workEnergyExact(FE_PER_TICK) * this.brewTicks());
    }

    private int brewTicks() {
        return Math.max(1, MachineTuning.time(BREW_TICKS));
    }

    /** Whether a cup brewed now has somewhere to go: the cup under the spout, else room in its tank. */
    private boolean somewhere() {
        return this.cup.waits() || this.coffee.room(coffeeFluid()) >= CupStand.CUP;
    }

    /** Its button, by hand: a cup served into the one set under its spout; with none there it says so. */
    @Override
    public @Nullable Component press(ServerLevel level) {
        if (this.brewing()) {
            return this.status(); // how far the cup is, or why it is stuck
        }
        Component cup = this.cup.said();
        if (cup != null) {
            return cup;
        }
        return !CupStand.vessel(this.cup.cup()) ? Component.translatable("nookcask.cafe.no_cup") : this.pulse(level);
    }

    /** The button pressed, by a hand with a cup there or by redstone: what stands in the tank is poured, else it brews. */
    public @Nullable Component pulse(ServerLevel level) {
        if (!this.brewing() && this.coffee.amount() >= CupStand.CUP && CupStand.vessel(this.cup.cup())) {
            level.playSound(null, this.worldPosition, DrinkSounds.COFFEE_MACHINE_BUTTON.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
            this.serving = true;
            return null;
        }
        return this.brew(level);
    }

    @Override
    public boolean hasButton() {
        return true;
    }

    /** Carried off with its signal on, it would take the first pulse where it stands now for that one, and brew nothing. */
    @Override
    public void afterPut(ServerLevel level, Rotation rotation) {
        super.afterPut(level, rotation);
        level.setBlock(this.worldPosition, this.getBlockState().setValue(CoffeeMachineBlock.TRIGGERED, level.hasNeighborSignal(this.worldPosition)),
                Block.UPDATE_CLIENTS);
    }

    /** Starts a brew: null when it started, else why not. */
    public @Nullable Component brew(ServerLevel level) {
        if (this.brewing()) {
            return this.status(); // how far the cup is, or why it is stuck
        }
        if (this.items.get(COFFEE).isEmpty()) {
            return Component.translatable("nookcask.coffee_machine.no_coffee");
        }
        if (this.water.amount() < CupStand.CUP) {
            return Component.translatable("nookcask.machine.no_water");
        }
        if (this.energyStored() < this.brewCost()) {
            return this.noPower();
        }
        if (!this.somewhere()) {
            return Component.translatable("nookcask.machine.tank_full");
        }
        // the shot: the coffee in the basket, the water in the boiler
        this.items.get(COFFEE).shrink(1);
        Tanks.set(this.water.handler(), Fluids.WATER, this.water.amount() - CupStand.CUP);
        this.brewing = 0;
        level.playSound(null, this.worldPosition, DrinkSounds.COFFEE_MACHINE_BUTTON.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
        this.take = level.getRandom().nextLong();
        this.pump(level);
        this.setChanged();
        return null;
    }

    private void pump(ServerLevel level) {
        level.playSeededSound(null, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5,
                DrinkSounds.COFFEE_MACHINE_BREW.get(), SoundSource.BLOCKS, 0.5F, 1.0F, this.take);
    }

    /** Its gauge and lamp: 2 pressing a cup, 1 ready to serve one, 0 wanting something. */
    @Override
    protected int look() {
        if (this.brewing()) {
            return 2;
        }
        return this.coffee.amount() >= CupStand.CUP || !this.items.get(COFFEE).isEmpty() && this.water.amount() >= CupStand.CUP
                && this.energyStored() >= this.brewCost() ? 1 : 0;
    }

    /** On the client, each frame: how far round its dial the needle is, 0 at rest .. 1 at the brewing pressure. */
    public float needle(double now) {
        return this.eased("needle", switch (this.seenLook()) {
            case 2 -> 0.92 + 0.08 * Math.sin(now * 0.9);
            case 1 -> 0.45;
            default -> 0;
        }, 0.15, now);
    }

    /**
     * On the client, each frame: how far down its lever is, 0 to 1: pulled as a cup is begun and down while it brews, its
     * spring lifts it as the coffee runs.
     */
    public float lever(double now) {
        return this.eased("lever", this.seenLook() == 2 ? 1 : 1 - Eased.smooth(this.cups().run(now)), 0.35, now);
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.COFFEE_MACHINE;
    }

    @Override
    public int done() {
        return Math.max(0, this.brewing);
    }

    @Override
    public int all() {
        return this.brewTicks();
    }

    /** A signal brews a cup; it stops nothing. */
    @Override
    public boolean hasRedstoneMode() {
        return false;
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.ran = false;
        if (this.serving && (this.cup.waits() || this.cup.isEmpty())) {
            this.serving = false;
            this.cup.pourFrom(level, pos, this.coffee);
        }
        if (!this.brewing()) {
            return;
        }
        int ticks = this.brewTicks();
        if (this.brewing < ticks) {
            if (this.energyStored() < this.workCost(FE_PER_TICK)) {
                return; // the power gone: it waits
            }
            this.payWork(FE_PER_TICK);
            this.brewing++;
            this.ran = true;
            if (this.brewing % PIECE == 0 && ticks - this.brewing >= PIECE_LEAST) {
                this.pump(level);
            }
            if (this.brewing < ticks) {
                return;
            }
        }
        // done: into the cup under the spout, or its own tank; with neither, it holds the brew until there is room, looking
        // again now and then (as it pushes), and changes nothing meanwhile
        if (this.ran || (level.getGameTime() + pos.hashCode()) % 10 == 0) {
            if (this.cup.waits()) {
                this.cup.pour(level, pos, coffeeFluid());
                this.brewing = -1;
                this.setChanged();
            } else if (this.coffee.room(coffeeFluid()) >= CupStand.CUP) {
                Tanks.set(this.coffee.handler(), coffeeFluid(), this.coffee.amount() + CupStand.CUP);
                this.brewing = -1;
                this.setChanged();
            }
        }
    }

    @Override
    protected boolean working() {
        return this.ran;
    }

    /** It serves into the cup under its spout, else its own tank, which pipes draw from: it pushes nothing out. */
    @Override
    protected boolean pushesOut(Direction side) {
        return false;
    }

    /** Red while there is not enough for the next cup, or to go on with this one. */
    @Override
    public MachineStatus.Tone powerTone() {
        return this.energyStored() < (this.brewing() ? this.workCost(FE_PER_TICK) : this.brewCost()) ? MachineStatus.Tone.BAD : MachineStatus.Tone.GOOD;
    }

    @Override
    protected MachineStatus statusKind() {
        if (!this.brewing()) {
            return MachineStatus.IDLE;
        }
        if (this.brewing >= this.brewTicks()) {
            return MachineStatus.OUTPUT_BLOCKED;
        }
        return this.ran ? MachineStatus.RUNNING : MachineStatus.NO_POWER;
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        kept.accept("brewing", this.brewing + 1);
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        this.brewing = kept.getOrDefault("brewing", 0) - 1;
    }

    @Override
    public Component status() {
        if (this.brewing()) {
            int ticks = this.brewTicks();
            if (this.brewing >= ticks) {
                return Component.translatable("nookcask.machine.tank_full");
            }
            if (!this.ran && this.energyStored() < this.workCost(FE_PER_TICK)) {
                return this.noPower();
            }
            return Component.translatable("nookcask.coffee_machine.brewing", MachineTuning.percent(this.brewing, ticks));
        }
        Component cup = this.cup.said();
        if (cup != null) {
            return cup;
        }
        boolean set = CupStand.vessel(this.cup.cup());
        if (this.coffee.amount() >= CupStand.CUP) {
            return set ? Component.translatable("nookcask.coffee_machine.ready")
                    : Component.translatable("nookcask.coffee_machine.has_coffee", Decimals.grouped(this.coffee.amount()));
        }
        if (this.items.get(COFFEE).isEmpty()) {
            return Component.translatable("nookcask.coffee_machine.no_coffee");
        }
        if (this.water.amount() < CupStand.CUP) {
            return Component.translatable("nookcask.machine.no_water");
        }
        if (this.energyStored() < this.brewCost()) {
            return this.noPower();
        }
        return Component.translatable(set ? "nookcask.coffee_machine.ready" : "nookcask.cafe.no_cup");
    }

    /** How much power it has of what a cup takes; with none, and nothing beside it to bring any, how it is had. */
    private Component noPower() {
        return this.energyStored() == 0 && !this.powered()
                ? Component.translatable("nookcask.cafe.no_cable", ModBlocks.ENERGY_CABLE.get().getName(), ModBlocks.GENERATOR.get().getName())
                : Component.translatable("nookcask.cafe.no_power", Decimals.grouped(this.energyStored()), Decimals.grouped(this.brewCost()));
    }

    /** Whether something with power of its own stands beside it: a cable, a generator, a battery. */
    private boolean powered() {
        for (Direction side : Direction.values()) {
            BlockPos next = this.worldPosition.relative(side);
            if (this.level != null && this.level.isLoaded(next)
                    && this.level.getCapability(Capabilities.Energy.BLOCK, next, side.getOpposite()) != null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void readout(java.util.function.Consumer<Component> lines) {
        super.readout(lines);
        lines.accept(this.energyText());
    }

    /** Whole roasted beans are not for its basket: a player might well try them. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkCafe.ROASTED_COFFEE_BEANS.get()) || stack.is(DrinkCafe.GREEN_COFFEE_BEANS.get())
                ? Component.translatable("nookcask.coffee_machine.grind_first") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return this.takesCup(slot, stack) || slot == COFFEE && stack.is(DrinkCafe.GROUND_COFFEE.get());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {COFFEE, CUP};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return this.cupDone(slot);
    }

    @Override
    public int[] takeOrder() {
        return new int[] {CUP, COFFEE};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("brewing", this.brewing);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.brewing = input.getIntOr("brewing", -1);
    }
}
