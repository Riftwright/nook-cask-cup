package dev.nookcask.machine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.Decimals;
import dev.nookworks.carry.CarryAware;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.LiquidOutlet;
import dev.nookworks.fluid.OneTank;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A drink machine: Nookworks' machine (its slots open to hoppers, Tec's belts and any mod's pipes, its status line read
 * by Jade and on a click, its owner's claim rights, power if it takes any) with liquid tanks of its own, kept in its item
 * when it is broken, as Nookworks' machines keep theirs. What it holds and how it is going is seen on it, on its screen
 * ({@link DrinkMenu}, laid out by its {@link #layout}) and by Jade; it is filled and emptied in the world - by hand with
 * buckets and bottles ({@link Pouring}), by pipes, hoppers and belts - or on the screen. One that pours has a cup set into
 * it ({@link CupStand}, in a slot of its own: {@link #cupStand}).
 * <p>
 * Each tank is named; the names are its save keys ({@code tank_<name>}) and what the client is told for drawing it.
 */
public abstract class DrinkMachineBlockEntity extends MachineBlockEntity implements CarryAware {
    /** One tank: its name, the tank, whether it is one the machine works from (an input) or puts out into. */
    public record Tank(String name, OneTank handler, boolean input) {
        public int amount() {
            return this.handler.getAmountAsInt(0);
        }

        public Fluid fluid() {
            return this.amount() > 0 ? this.handler.getResource(0).getFluid() : Fluids.EMPTY;
        }

        public int capacity() {
            return this.handler.capacity();
        }

        public int room(Fluid fluid) {
            Fluid held = this.fluid();
            if (held != Fluids.EMPTY && held != fluid) {
                return 0;
            }
            return this.capacity() - this.amount();
        }
    }

    private final List<Tank> tanks = new ArrayList<>();
    /** One a tank: an outlet remembers whether a pipe leads to something that takes its liquid. */
    private final List<LiquidOutlet> outlets = new ArrayList<>();
    /** While its item is set down: the tanks that held something, a bit each, in the order of what is given back. */
    private int restoring;
    /**
     * The sides liquid has come in at (bits by {@link Direction#get3DDataValue}): what it makes is never pushed out
     * there, back up the line that feeds it (an emptied buffer tank on a must line took wine and jammed it: the Tec
     * session's review, 2026-12-08). A side is forgotten when nothing that holds liquid is there any more.
     */
    private int fedSides;
    /**
     * The sides it has pushed out at something it would work itself, a still its low wines: the pipe there, asked who takes
     * them, found the still they came from, and they ran back into its pot ({@link #comesBack}). Forgotten as the others are.
     */
    private int gaveSides;
    /** When a rope or a Hand Truck last set it down, in the level's ticks; not saved. */
    private int setDown = -1;
    /** How far along a pipe line it looks, as {@link LiquidOutlet} does. */
    private static final int LINE_LOOK = 512;
    /** How the keys of the lines end that ask for something to be put in ({@link #asks}). */
    private static final List<String> ASKING = List.of(".idle", ".no_milk", ".no_water");
    /** By side, a tall machine's upper half's after: whether {@link #comesBack} liquid may go out there ({@link #goesOn}), and when that was last looked at. */
    private final boolean[] goesOn = new boolean[12];
    private final long[] goesOnAt = new long[12];
    /** {@link #fedSides} kept with the transaction that marked a side: an empty pipe asking what would go in (every tick, for
     * each liquid it carries) leaves it as it was. */
    private final SnapshotJournal<Integer> fedJournal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return DrinkMachineBlockEntity.this.fedSides;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            DrinkMachineBlockEntity.this.fedSides = snapshot;
        }
    };
    /** The cup under its spout, and the slot it is in; null for a machine that pours none. */
    private @Nullable CupStand cups;
    private int cupSlot = -1;
    /** What the client was last told its slots show ({@link #shownSlots}). */
    private int shownItems;
    /** On the client: what each of {@link #shownSlots} holds, as last told. */
    private final Map<Integer, ItemStack> seenItems = new HashMap<>();
    /** On the client: {@link #look}, as last told. */
    private int seenLook;
    /** Something the client draws has changed since it was last told. */
    private boolean lookChanged;
    /** On the client: what each tank holds, as last told. */
    private final List<FluidStack> seen = new ArrayList<>();

    protected DrinkMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int energy, int maxInsert) {
        super(type, pos, state, slots, energy, maxInsert, 0);
    }

    /**
     * Adds a tank of {@code capacity} mB for the liquids {@code holds} takes: an {@code input} is filled from outside and
     * never drawn (but by hand, to take back a mistake), an output the other way round. A tank added to a machine later goes
     * after those it has: its item keeps which tanks held something by their order ({@link #restoring}).
     */
    protected final Tank tank(String name, int capacity, Predicate<Fluid> holds, boolean input) {
        return this.tank(name, (OneTank) Tanks.tank(capacity, holds, input, !input, this::tankChanged), input);
    }

    /** Adds a tank made with rules of its own; it calls {@link #tankChanged} when what it holds changes. */
    protected final Tank tank(String name, OneTank handler, boolean input) {
        Tank tank = new Tank(name, handler, input);
        this.tanks.add(tank);
        this.outlets.add(new LiquidOutlet(false));
        this.seen.add(FluidStack.EMPTY);
        return tank;
    }

    /** Makes {@code slot} the place of the cup under its spout (in a constructor). */
    protected final CupStand cupStand(int slot) {
        this.cupSlot = slot;
        this.cups = new CupStand(() -> this.items.get(slot), cup -> this.setItem(slot, cup));
        return this.cups;
    }

    /** The cup under its spout, or null for a machine that pours none. */
    public @Nullable CupStand cups() {
        return this.cups;
    }

    /** The slot its cup is in, or -1 for a machine that pours none. */
    public int cupSlot() {
        return this.cupSlot;
    }

    /** Whether {@code stack} is a cup that could be set in now: an empty vessel, with none there. */
    protected final boolean takesCup(int slot, ItemStack stack) {
        return slot == this.cupSlot && this.items.get(slot).isEmpty() && CupStand.vessel(stack);
    }

    /** Whether {@code slot} holds a cup poured full: a hopper takes that out, not an empty one waiting. */
    protected final boolean cupDone(int slot) {
        return slot == this.cupSlot && this.cups != null && this.cups.full();
    }

    /** A cup at a time goes under a spout, from a hopper or a pipe too. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        return this.cups != null && CupStand.vessel(stack) ? 1 : super.getMaxStackSize(stack);
    }

    // ---- its screen ----

    /** Where everything sits on its screen. */
    public abstract DrinkLayout layout();

    /** How far its work is, of {@link #all} (ticks, or turns of a handle): the screen's arrow. */
    public int done() {
        return 0;
    }

    public int all() {
        return 0;
    }

    /** The colour of its power gauge: by the power in it, not by its status (one at rest on a full store is not short of any). */
    public MachineStatus.Tone powerTone() {
        return this.energyStored() > 0 ? MachineStatus.Tone.GOOD : MachineStatus.Tone.BAD;
    }

    /** Whether it has the heat it wants: the fire on its screen. */
    public boolean fire() {
        return false;
    }

    /** Whether its redstone mode means anything: its screen has the choice then. */
    public boolean hasRedstoneMode() {
        return true;
    }

    /** Its button pressed, by hand, for a machine that has one: null when it did as asked, else why not. */
    public @Nullable Component press(ServerLevel level) {
        return null;
    }

    /** Whether an empty hand at its front presses a button there. */
    public boolean hasButton() {
        return false;
    }

    /** The slots whose contents are seen on the machine itself: the client is told what is in them. */
    protected int[] shownSlots() {
        return new int[0];
    }

    /** What {@code slot}, one of {@link #shownSlots}, holds: on the client, as last told. */
    public ItemStack shownItem(int slot) {
        if (this.level != null && this.level.isClientSide()) {
            return this.seenItems.getOrDefault(slot, ItemStack.EMPTY);
        }
        return this.items.get(slot);
    }

    /**
     * How the machine's own look stands, as one small number its renderer reads ({@link #seenLook}): how far a press's plate
     * is down, how much of a bed is left. Told to the client as it changes, a few times a second at most.
     */
    protected int look() {
        return 0;
    }

    /** {@link #look}, on the client as last told. */
    public int seenLook() {
        return this.level != null && this.level.isClientSide() ? this.seenLook : this.look();
    }

    private int shownNow() {
        int hash = 1 + 31 * this.look();
        for (int slot : this.shownSlots()) {
            ItemStack stack = this.items.get(slot);
            hash = hash * 31 + (stack.isEmpty() ? 0 : System.identityHashCode(stack.getItem()) * 67 + stack.getCount());
        }
        return hash;
    }

    public List<Tank> tanks() {
        return this.tanks;
    }

    /**
     * Whether what is left in {@code tank} is too little for the machine ever to work by itself, so another liquid poured in
     * by hand may wash it out: without this a tank with a cupful of must left in it took nothing else again.
     */
    public boolean dregs(Tank tank) {
        return false;
    }

    /** Whether {@code tank}'s dregs may be washed out: not while a bottle of them could still be drawn (wine in a Bottler). */
    public final boolean washesOut(Tank tank) {
        return this.dregs(tank) && (tank.amount() < Bottles.AMOUNT || Pouring.filled(tank.fluid(), false).isEmpty());
    }

    /** Why a cup set in would stay empty: what the machine has made is no drink. Null when it is, or there is none yet. */
    public @Nullable Component undrinkable() {
        return null;
    }

    /** Whether {@code fluid} would go in were the machine empty: what it holds is then what keeps it out. */
    public boolean takesWhenEmpty(Fluid fluid) {
        return this.tanks.stream().anyMatch(tank -> tank.input() && tank.handler().isValid(0, FluidResource.of(fluid)));
    }

    /** A comparator beside a tall machine's upper half is told too: vanilla tells only those beside this one. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level != null && this.getBlockState().getBlock() instanceof TallMachineBlock tall) {
            this.level.updateNeighbourForOutputSignal(this.worldPosition.above(), tall);
        }
    }

    /** What a tall machine's upper half offers is this one's: whoever keeps it is told there too. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        this.tellAbove();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        this.tellAbove();
    }

    private void tellAbove() {
        if (this.level != null && this.getBlockState().getBlock() instanceof TallMachineBlock) {
            this.level.invalidateCapabilities(this.worldPosition.above());
        }
    }

    protected void tankChanged() {
        this.lookChanged = true;
        this.setChanged();
    }

    /** What the client draws (the running lamp aside) changed: it is told at the next tick. */
    protected void lookChanged() {
        this.lookChanged = true;
    }

    /**
     * What a pipe, a tank or another mod sees on {@code side}: every tank, each by its own fill and drain rule; what goes
     * into an input from a side marks it as a side it is fed from ({@link #fedSides}).
     */
    public @Nullable ResourceHandler<FluidResource> fluids(@Nullable Direction side) {
        if (this.tanks.isEmpty()) {
            return null;
        }
        List<ResourceHandler<FluidResource>> handlers = new ArrayList<>();
        for (Tank tank : this.tanks) {
            handlers.add(!tank.input() ? this.givenAt(side, tank, false) : side == null ? tank.handler() : this.fedAt(side, tank));
        }
        return new CombinedResourceHandler<>(handlers);
    }

    /**
     * The same at a tall machine's upper half. No side is marked as fed there: it pushes out of its lower half, and a line
     * feeding the upper must not stop it pushing out at the lower half's same side.
     */
    public ResourceHandler<FluidResource> fluidsAbove(@Nullable Direction side) {
        return new CombinedResourceHandler<>(this.tanks.stream()
                .map(tank -> tank.input() ? tank.handler() : this.givenAt(side, tank, true)).toList());
    }

    /** {@code tank} as what stands on {@code side} feeds it: all it takes but what the machine itself sent out there. */
    private ResourceHandler<FluidResource> fedAt(Direction side, Tank tank) {
        return new DelegatingResourceHandler<>(Tanks.noting(tank.handler(), transaction -> this.fedFrom(side, transaction))) {
            private boolean own(FluidResource resource) {
                return DrinkMachineBlockEntity.this.gaveAt(side) && DrinkMachineBlockEntity.this.comesBack(resource.getFluid());
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                return !this.own(resource) && super.isValid(index, resource);
            }

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return this.own(resource) ? 0 : super.insert(index, resource, amount, transaction);
            }

            @Override
            public int insert(FluidResource resource, int amount, TransactionContext transaction) {
                return this.own(resource) ? 0 : super.insert(resource, amount, transaction);
            }
        };
    }

    /**
     * {@code tank} as what stands on {@code side} (of its upper half, for {@code above}) draws from it: all it gives but what
     * is not done yet ({@link #unfinished}), and what the machine is to work again itself - never given to one who asks from
     * no side.
     */
    private ResourceHandler<FluidResource> givenAt(@Nullable Direction side, Tank tank, boolean above) {
        return new DelegatingResourceHandler<>(tank.handler()) {
            /** Nothing is ever put in where it gives out. */
            @Override
            public boolean isValid(int index, FluidResource resource) {
                return false;
            }

            private boolean kept(FluidResource resource) {
                return DrinkMachineBlockEntity.this.unfinished(tank) || DrinkMachineBlockEntity.this.comesBack(resource.getFluid())
                        && DrinkMachineBlockEntity.this.level instanceof ServerLevel server
                        && (side == null || !DrinkMachineBlockEntity.this.goesOn(server, side, above, resource));
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return this.kept(resource) ? 0 : super.extract(index, resource, amount, transaction);
            }

            @Override
            public int extract(FluidResource resource, int amount, TransactionContext transaction) {
                return this.kept(resource) ? 0 : super.extract(resource, amount, transaction);
            }
        };
    }

    /**
     * Whether {@code resource}, which it would work again itself ({@link #comesBack}), may leave at {@code side}: another
     * machine there works it, or one at the end of the pipe line there - and nothing else would take it. A Copper Tank takes
     * any liquid: a still's low wines ran off into one before their second run, and not a drop of new make was made (seen in
     * the game, 2026-12-22). Looked at once a second at most.
     */
    private boolean goesOn(ServerLevel level, Direction side, boolean above, FluidResource resource) {
        int i = side.get3DDataValue() + (above ? 6 : 0);
        long now = level.getGameTime();
        if (now - this.goesOnAt[i] >= 20 || now < this.goesOnAt[i]) {
            this.goesOnAt[i] = now;
            this.goesOn[i] = this.leadsToItsLike(level, above ? this.worldPosition.above() : this.worldPosition, side, resource);
        }
        return this.goesOn[i];
    }

    private boolean leadsToItsLike(ServerLevel level, BlockPos from, Direction side, FluidResource resource) {
        BlockPos next = from.relative(side);
        if (!level.isLoaded(next)) {
            return false;
        }
        Map<BlockPos, Set<Direction>> ends = level.getBlockEntity(next) instanceof FluidPipeBlockEntity pipe
                ? pipe.line(level, from, LINE_LOOK).ends() : Map.of(next, Set.of(side.getOpposite()));
        boolean leads = false;
        for (var end : ends.entrySet()) {
            BlockState state = level.getBlockState(end.getKey());
            DrinkMachineBlockEntity machine = state.getBlock() instanceof DrinkMachineBlock block ? block.machine(level, end.getKey(), state) : null;
            if (machine == this) {
                continue;
            }
            if (machine != null && machine.comesBack(resource.getFluid())) {
                leads = true;
            } else if (machine != null) { // (what it has made is in a tank that nothing is put into: a filter's was taken for a place)
                if (machine.tanks.stream().anyMatch(tank -> tank.input() && hasPlaceFor(tank.handler(), resource))) {
                    return false;
                }
            } else if (end.getValue().stream().map(face -> level.getCapability(Capabilities.Fluid.BLOCK, end.getKey(), face))
                    .anyMatch(there -> there != null && hasPlaceFor(there, resource))) {
                return false;
            }
        }
        return leads;
    }

    /** Whether {@code handler} could take {@code resource} now, only looked at: a pipe asks in the middle of a transaction of its own. */
    private static boolean hasPlaceFor(ResourceHandler<FluidResource> handler, FluidResource resource) {
        for (int i = 0; i < handler.size(); i++) {
            if (handler.isValid(i, resource) && (handler.getAmountAsLong(i) <= 0 || handler.getResource(i).equals(resource))
                    && handler.getAmountAsLong(i) < handler.getCapacityAsLong(i, resource)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code fluid}, which it makes, is also something it takes in to work. */
    protected boolean comesBack(Fluid fluid) {
        return false;
    }

    private boolean gaveAt(Direction side) {
        return (this.gaveSides & 1 << side.get3DDataValue()) != 0;
    }

    /** Pushes what {@code tank}, the {@code index}th, holds out at every side it may. */
    private void pushOut(ServerLevel level, BlockPos pos, int index, Tank tank) {
        LiquidOutlet outlet = this.outlets.get(index);
        if (!this.comesBack(tank.fluid())) {
            outlet.push(level, pos, this, tank.handler(), side -> this.pushesOut(side) && !this.fedAt(side));
            return;
        }
        for (Direction side : Direction.values()) {
            if (tank.amount() <= 0 || !this.goesOn(level, side, false, tank.handler().getResource(0))) {
                continue;
            }
            int before = tank.amount();
            outlet.push(level, pos, this, tank.handler(), at -> at == side && this.pushesOut(side) && !this.fedAt(side));
            if (tank.amount() < before && !this.gaveAt(side)) {
                this.gaveSides |= 1 << side.get3DDataValue();
                this.setChanged();
            }
        }
    }

    private void fedFrom(Direction side, TransactionContext transaction) {
        int bit = 1 << side.get3DDataValue();
        if ((this.fedSides & bit) == 0) {
            this.fedJournal.updateSnapshots(transaction);
            this.fedSides |= bit; // saved with what came in: the tank says it changed when the transaction is done
        }
    }

    /** Whether liquid has come in at {@code side}: nothing is pushed out there. */
    public boolean fedAt(Direction side) {
        return (this.fedSides & 1 << side.get3DDataValue()) != 0;
    }

    /** Sides marked as fed, or given out at, with nothing that holds liquid there any more are forgotten (the line was taken away). */
    private void forgetGoneFeeds(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            int bit = 1 << side.get3DDataValue();
            if (((this.fedSides | this.gaveSides) & bit) != 0 && level.isLoaded(pos.relative(side))
                    && level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, pos.relative(side), side.getOpposite()) == null) {
                this.fedSides &= ~bit;
                this.gaveSides &= ~bit;
                this.setChanged();
            }
        }
    }

    /** What is held in the tank {@code index} of {@link #tanks()}, or empty: on the client, as last told. */
    public FluidStack shown(int index) {
        if (this.level != null && this.level.isClientSide()) {
            return index < this.seen.size() ? this.seen.get(index) : FluidStack.EMPTY;
        }
        return Tanks.held(this.tanks.get(index).handler());
    }

    // ---- the work ----

    /** A tick on the server. */
    protected abstract void work(ServerLevel level, BlockPos pos, BlockState state);

    /** Whether the work went on this tick: the lamp, steam and the like follow it. */
    protected abstract boolean working();

    /** Liquids put out into what takes them beside the machine (a pipe, a tank), from these sides. */
    protected boolean pushesOut(Direction side) {
        return side != Direction.UP;
    }

    /** Whether a redstone signal stops this machine's work (Nookworks' default mode: a signal stops a machine). */
    protected boolean stopsOnRedstone() {
        return false;
    }

    /** A signal at a tall machine's top - the half at eye level - is a signal at the machine, as at a door's either half. */
    @Override
    protected boolean redstoneAllows() {
        if (this.level == null || !(this.getBlockState().getBlock() instanceof TallMachineBlock)) {
            return super.redstoneAllows();
        }
        return this.redstone.allows(this.level.hasNeighborSignal(this.worldPosition) || this.level.hasNeighborSignal(this.worldPosition.above()));
    }

    /** Whether it stands stopped by redstone now. */
    protected final boolean heldByRedstone() {
        return this.stopsOnRedstone() && !this.redstoneAllows();
    }

    /**
     * The kind of state it is in, in Nookworks' words ({@link MachineStatus}): its stop alert, the Machine Bell and
     * Jade's tone go by it. Held by redstone, working or idle; a machine that can stop for a reason says which. Asked each
     * tick, so the redstone round it is read last, and only where there is something to hold up.
     */
    protected MachineStatus statusKind() {
        return this.working() ? MachineStatus.RUNNING : this.heldByRedstone() ? MachineStatus.REDSTONE : MachineStatus.IDLE;
    }

    /** Whether there is something in it for its heat to drive steam off: a fire of its own burns on when the work is done. */
    public boolean steams() {
        return true;
    }

    /** Each tick on a client: what comes off it while it works, and off the cup in it. */
    static void clientTick(Level level, BlockPos pos, BlockState state, DrinkMachineBlockEntity machine) {
        if (state.getBlock() instanceof DrinkMachineBlock block && state.getOptionalValue(DrinkMachineBlock.RUNNING).orElse(false) && machine.steams()) {
            block.workingTick(state, level, pos, level.getRandom());
        }
        if (machine.cups != null) {
            machine.cups.clientTick(level, pos, state.getValue(DrinkMachineBlock.FACING));
        }
    }

    /** On the client: what is drawn moving to where it should be - a level, a plate, a lever -, each by a name of its own. */
    private final Map<String, Eased> eased = new HashMap<>();

    /**
     * On the client, each frame: where {@code what} is drawn at {@code now}, on its way to {@code goal}; {@code part} of the way
     * still to go in a tick ({@link Eased}).
     */
    public float eased(String what, double goal, double part, double now) {
        return this.eased.computeIfAbsent(what, w -> new Eased(part)).to(goal, now);
    }

    /** On the client: what was last seen in each view of its liquids. */
    private final Map<String, FluidStack> lastSeen = new HashMap<>();

    /** On the client, each frame: {@code in}, or once that is gone what {@code view} last showed, which sinks as the rest did. */
    public FluidStack lastSeen(String view, FluidStack in) {
        if (in.isEmpty()) {
            return this.lastSeen.getOrDefault(view, in);
        }
        this.lastSeen.put(view, in);
        return in;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DrinkMachineBlockEntity machine) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (machine.cups != null) {
            machine.cups.tick(server, pos);
        }
        machine.work(server, pos, state);
        if (machine.cups != null && machine.cups.takeChanged()) {
            machine.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS); // at once: the cup is seen sliding in
        }
        machine.status = machine.statusKind();
        if ((server.getGameTime() + pos.hashCode()) % 10 == 0) {
            machine.forgetGoneFeeds(server, pos);
            if (machine.madeAny() && !machine.holdsOutput()) {
                for (int i = 0; i < machine.tanks.size(); i++) {
                    Tank tank = machine.tanks.get(i);
                    if (!tank.input() && tank.amount() > 0 && !machine.unfinished(tank)) {
                        machine.pushOut(server, pos, i, tank);
                    }
                }
            }
        }
        machine.showLamp(level, pos);
        if (server.getGameTime() % 5 != 0) {
            return;
        }
        int items = machine.shownNow();
        if (machine.lookChanged || items != machine.shownItems) {
            machine.lookChanged = false;
            machine.shownItems = items;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Whether what {@code tank}, one it makes into, holds is not done yet: until it is, none of it is pushed out or drawn at any
     * side. A hand may have it, as it may what a machine works from.
     */
    protected boolean unfinished(Tank tank) {
        return false;
    }

    /** Whether a tank of what it makes holds any. */
    private boolean madeAny() {
        for (Tank tank : this.tanks) {
            if (!tank.input() && tank.amount() > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean lampOn() {
        return this.working();
    }

    // ---- what is said of it ----

    /** Why {@code tank} takes no more {@code made}: it holds another liquid, or it is full. */
    protected static Component noRoom(Tank tank, Fluid made) {
        return tank.amount() > 0 && tank.fluid() != made
                ? Component.translatable("nookcask.machine.tank_holds", Tanks.held(tank.handler()).getHoverName())
                : Component.translatable("nookcask.machine.tank_full");
    }

    /** Its liquids, one line each: a tank's name and what it holds of what. */
    protected void tankLines(Consumer<Component> lines) {
        for (Tank tank : this.tanks) {
            if (tank.amount() > 0) {
                lines.accept(Component.translatable("nookcask.machine.tank", tank.handler().getResource(0).toStack(1).getHoverName(),
                        Decimals.grouped(tank.amount()), Decimals.grouped(tank.capacity())));
            }
        }
    }

    /**
     * What is in {@code tank}, made and ready, and what a hand takes it with: a glass under its tap, a glass bottle, else a
     * bucket; null while there is too little of it for any of them. A machine with nothing left to work says this before it
     * asks for more (the user, 2026-12-22).
     */
    protected final @Nullable Component readyIn(Tank tank) {
        Fluid fluid = tank.fluid();
        String with = this.cups != null && tank.amount() >= CupStand.CUP && TablewareDrinks.servable(fluid) ? "glass"
                : tank.amount() >= Bottles.AMOUNT && !Pouring.filled(fluid, false).isEmpty() ? "bottle"
                : tank.amount() >= Pouring.BUCKET && !Pouring.filled(fluid, true).isEmpty() ? "bucket" : null;
        return with == null ? null : Component.translatable("nookcask.machine.ready." + with, Tanks.held(tank.handler()).getHoverName(),
                Decimals.grouped(tank.amount()));
    }

    /** What is in {@code slot}, made and ready to be taken out; null when it is empty. As {@link #readyIn}. */
    protected final @Nullable Component readyAt(int slot) {
        ItemStack made = this.getItem(slot);
        return made.isEmpty() ? null : Component.translatable("nookcask.machine.ready.items", made.getHoverName(), made.getCount());
    }

    /** What is said of it, on a click and by Jade: held by redstone in Nookworks' words, else its own line ({@link #status}). */
    public Component said() {
        return this.heldByRedstone() ? Component.translatable("gui.nookworks.machine.status.redstone") : this.status();
    }

    /** Its line while it wants something put in, that tells what; null while it says anything else. */
    public @Nullable Component asks() {
        Component line = this.said();
        return line.getContents() instanceof TranslatableContents says && ASKING.stream().anyMatch(says.getKey()::endsWith) ? line : null;
    }

    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(this.said());
        this.tankLines(lines);
    }

    /** Jade shows the tanks itself, from the fluid capability. */
    @Override
    public void jade(Consumer<Component> lines) {
        lines.accept(this.said());
    }

    // ---- kept and told ----

    /** Work under way, {@code done} ticks of it: marked for saving each second, so a chunk unloaded meanwhile keeps it. */
    protected final void keepProgress(int done) {
        if (done % 20 == 0) {
            this.setChanged();
        }
    }

    /** Set down turned by a structure, the sides it is fed at and gives at turn with it. */
    @Override
    public void applyStructureRotation(Mirror mirror, Rotation rotation) {
        super.applyStructureRotation(mirror, rotation);
        this.fedSides = turned(this.fedSides, mirror, rotation);
        this.gaveSides = turned(this.gaveSides, mirror, rotation);
    }

    /**
     * Carried by a rope or a Hand Truck and set down (the user, 2026-12-24): what stood beside it stayed behind, so no
     * side is known to feed it or to have been given at. (Kept, a cask filled from its left by one pipe would never pour out
     * to its left into the next.) The drive that turns it and the belt under it Nookworks asks for anew, as the state has them.
     */
    @Override
    public void afterPut(ServerLevel level, Rotation rotation) {
        this.fedSides = 0;
        this.gaveSides = 0;
        this.setDown = level.getServer().getTickCount();
    }

    /** Whether it was set down so shortly ago that a click on it is the press that did so, held on: a held button clicks every four ticks, and later when the game stutters. */
    boolean justSetDown() {
        return this.setDown >= 0 && this.level instanceof ServerLevel server && server.getServer().getTickCount() - this.setDown <= 10;
    }

    /** What a carried one says of itself, shown as an item: its tanks, and how many stacks are in it, in Nookworks' words. */
    @Override
    public void summary(Consumer<Component> lines) {
        this.tankLines(lines);
        long stacks = this.items.stream().filter(stack -> !stack.isEmpty()).count();
        if (stacks > 0) {
            lines.accept(Component.translatable("tooltip.nookworks.carried.stacks", stacks));
        }
    }

    private static int turned(int sides, Mirror mirror, Rotation rotation) {
        int turned = 0;
        for (Direction side : Direction.values()) {
            if ((sides & 1 << side.get3DDataValue()) != 0) {
                turned |= 1 << rotation.rotate(mirror.mirror(side)).get3DDataValue();
            }
        }
        return turned;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        for (Tank tank : this.tanks) {
            tank.handler().serialize(output.child("tank_" + tank.name()));
        }
        output.putInt("fed_sides", this.fedSides);
        output.putInt("gave_sides", this.gaveSides);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        for (Tank tank : this.tanks) {
            Tanks.set(tank.handler(), Fluids.EMPTY, 0);
            input.child("tank_" + tank.name()).ifPresent(tank.handler()::deserialize);
        }
        this.fedSides = input.getIntOr("fed_sides", 0);
        this.gaveSides = input.getIntOr("gave_sides", 0);
        if (this.cups != null) {
            this.cups.loaded();
        }
    }

    @Override
    protected void heldFluids(Consumer<FluidStack> out) {
        for (Tank tank : this.tanks) {
            out.accept(Tanks.held(tank.handler()));
        }
    }

    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (this.restoring != 0) { // where it was: low wines from a still's receiver would go into its pot, too
            Tank tank = this.tanks.get(Integer.numberOfTrailingZeros(this.restoring));
            this.restoring &= this.restoring - 1;
            Tanks.set(tank.handler(), fluid.getFluid(), Math.min(tank.capacity(), fluid.getAmount()));
            return;
        }
        for (Tank tank : this.tanks) {
            if (tank.amount() == 0 && Tanks.restore(tank.handler(), fluid)) {
                return;
            }
        }
    }

    /**
     * What else it keeps in its item when it is broken, beside its liquids, by name: a cask's age, a filter's bed, a
     * brew under way. Set down again, {@link #restoreKept} has it back.
     */
    protected void keep(BiConsumer<String, Integer> kept) {}

    /** Takes back what {@link #keep} kept (after its liquids); a name missing reads as 0. */
    protected void restoreKept(Map<String, Integer> kept) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        Map<String, Integer> kept = new HashMap<>();
        int held = 0;
        for (int i = 0; i < this.tanks.size(); i++) {
            held |= this.tanks.get(i).amount() > 0 ? 1 << i : 0;
        }
        if (this.tanks.size() > 1 && held != 0) {
            kept.put("tanks", held);
        }
        this.keep((name, value) -> {
            if (value != 0) {
                kept.put(name, value);
            }
        });
        if (!kept.isEmpty()) {
            components.set(DrinkMachines.KEPT.get(), Map.copyOf(kept));
            Tanks.oneToAStack(components);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        Map<String, Integer> kept = components.get(DrinkMachines.KEPT.get());
        this.restoring = kept == null ? 0 : kept.getOrDefault("tanks", 0) & (1 << this.tanks.size()) - 1;
        super.applyImplicitComponents(components);
        this.restoring = 0;
        if (kept != null) {
            this.restoreKept(kept);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        for (Tank tank : this.tanks) {
            if (tank.amount() > 0) {
                tag.putString(tank.name(), BuiltInRegistries.FLUID.getKey(tank.fluid()).toString());
                tag.putInt(tank.name() + "_amount", tank.amount());
            }
        }
        for (int slot : this.shownSlots()) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.putString("slot_" + slot, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                tag.putInt("slot_" + slot + "_count", stack.getCount());
            }
        }
        if (this.look() != 0) {
            tag.putInt("look", this.look());
        }
        if (this.cups != null) {
            this.cups.tell(tag);
        }
        this.tellClient(tag);
        return tag;
    }

    /** More for the client to draw, beside the tanks. */
    protected void tellClient(CompoundTag tag) {}

    /** On the client: the rest of what {@link #tellClient} said. */
    protected void told(ValueInput input) {}

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        this.read(input);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        this.read(input);
    }

    private void read(ValueInput input) {
        for (int i = 0; i < this.tanks.size(); i++) {
            String name = this.tanks.get(i).name();
            Identifier id = Identifier.tryParse(input.getStringOr(name, ""));
            int amount = input.getIntOr(name + "_amount", 0);
            Fluid fluid = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(id);
            this.seen.set(i, fluid == Fluids.EMPTY || amount <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, amount));
        }
        for (int slot : this.shownSlots()) {
            Identifier id = Identifier.tryParse(input.getStringOr("slot_" + slot, ""));
            int count = input.getIntOr("slot_" + slot + "_count", 0);
            this.seenItems.put(slot, id == null || count <= 0 ? ItemStack.EMPTY
                    : BuiltInRegistries.ITEM.getOptional(id).map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY));
        }
        this.seenLook = input.getIntOr("look", 0);
        if (this.cups != null) {
            this.cups.told(input, this.level == null ? 0 : this.level.getGameTime());
        }
        this.told(input);
    }

    // ---- broken ----

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && this.level.restoringBlockSnapshots) {
            return; // its setting down refused by a protection: what is in it is still in its item
        }
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
    }

    /** Puts {@code stack} into {@code slot}, as much as it takes; what is left over. */
    protected ItemStack insert(int slot, ItemStack stack) {
        ItemStack held = this.items.get(slot);
        if (held.isEmpty()) {
            int moved = Math.min(stack.getCount(), this.getMaxStackSize(stack));
            this.items.set(slot, stack.copyWithCount(moved));
            this.setChanged();
            return stack.copyWithCount(stack.getCount() - moved);
        }
        if (!ItemStack.isSameItemSameComponents(held, stack)) {
            return stack;
        }
        int moved = Math.clamp(this.getMaxStackSize(held) - held.getCount(), 0, stack.getCount());
        held.grow(moved);
        this.setChanged();
        return stack.copyWithCount(stack.getCount() - moved);
    }

    /** Whether {@code stack} could all go on top of what {@code slot} holds. */
    protected boolean fits(int slot, ItemStack stack) {
        ItemStack held = this.items.get(slot);
        return held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack) && held.getCount() + stack.getCount() <= held.getMaxStackSize();
    }

    /** Whether what is in {@code slot} is what the machine makes, as its screen has it: an empty hand takes it up where it lies. */
    public final boolean makes(int slot) {
        return this.layout().spots().stream().anyMatch(spot -> spot.slot() == slot && spot.kind() == DrinkLayout.Kind.OUT);
    }

    /** What a sneaking empty hand takes out first: what the machine has made, then what it was given. */
    public abstract int[] takeOrder();

    /** The order a sneaking hand takes from a part holding {@code slots}: the one drawn there first. */
    public int[] takeFrom(int[] slots) {
        return slots;
    }

    /** A hand took something out of {@code slot}: sneaking and empty at the machine, or on its screen. */
    public void takenByHand(int slot) {}

    // ---- used by hand ----

    /** Whether {@code stack} in hand goes into the machine (a click puts in as much of it as there is room for, sneaking one). */
    public boolean takes(ItemStack stack) {
        for (int slot = 0; slot < this.items.size(); slot++) {
            if (this.canPlaceItem(slot, stack)) {
                return true;
            }
        }
        return false;
    }

    /** Puts {@code stack} into the slots that take it; what is left over. */
    public ItemStack giveIn(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int slot = 0; slot < this.items.size() && !left.isEmpty(); slot++) {
            if (this.canPlaceItem(slot, left)) {
                left = this.insert(slot, left);
            }
        }
        return left;
    }

    /**
     * What is in the way of {@code stack}, given by hand, taken out for it: at a Bottler a bottle or closure not for its drink,
     * in the place of one that is. Nothing at any other machine.
     */
    public ItemStack makeWay(ItemStack stack) {
        return ItemStack.EMPTY;
    }

    /** Why nothing of {@code stack}, which the machine does take, went in: something else has its place, which is named, or that is full. */
    public Component noRoomFor(ItemStack stack) {
        ItemStack other = ItemStack.EMPTY;
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack held = this.canPlaceItem(slot, stack) ? this.items.get(slot) : ItemStack.EMPTY;
            if (ItemStack.isSameItemSameComponents(held, stack)) {
                return Component.translatable("nookcask.machine.full");
            }
            other = held.isEmpty() ? other : held;
        }
        return other.isEmpty() ? Component.translatable("nookcask.machine.full") : Component.translatable("nookcask.machine.slot_holds", other.getHoverName());
    }

    /**
     * Why {@code stack}, which the machine does not take, is not for it, when a player might well think it is (white
     * grapes at a crusher: they are pressed whole); null to let the item be used as on any block.
     */
    public @Nullable Component refuses(ItemStack stack) {
        return null;
    }

    /** What a comparator reads: how full its first output tank is, else its output slots. */
    public int signal() {
        for (Tank tank : this.tanks) {
            if (!tank.input()) {
                return tank.amount() == 0 ? 0 : 1 + tank.amount() * 14 / tank.capacity();
            }
        }
        int[] slots = this.takeOrder();
        if (slots.length == 0) {
            return 0;
        }
        ItemStack out = this.items.get(slots[0]);
        return out.isEmpty() ? 0 : 1 + out.getCount() * 14 / this.getMaxStackSize(out);
    }
}
