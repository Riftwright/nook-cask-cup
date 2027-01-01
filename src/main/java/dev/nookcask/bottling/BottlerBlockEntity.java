package dev.nookcask.bottling;

import java.util.List;
import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.OneTank;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The Bottler: a drink poured into its reservoir runs down into the bottle standing under its filler, and its handle,
 * turned, fills the bottle and presses home its cork or crimps on its cap ({@link Bottling}: wine and spirits in a
 * corked bottle of three glasses, beer in a capped one). Empty bottles and corks or caps go in by hand, by hopper or by
 * belt; the bottled drinks come out below, or into a sneaking empty hand. One bottle takes {@link #TURNS} turns. Shared
 * by the winery, the brewery and the distillery, as a real bottling line is.
 * <p>
 * A line changes drink without a hand (the Tec session's review, 2026-12-08): bottles and closures that are not for the
 * drink in the reservoir come out below as its bottled drinks do, and what is left short of a bottle, with no bottles for
 * it, may be drawn off by a pipe - so the next drink can come in.
 * <p>
 * Over a Nook Technology Conveyor Belt ({@link BottlerBlock#ON_BELT}) it is a bottling line's filler (the user,
 * 2026-12-09: 「コンベアから流れてきた瓶に自動で詰めていく」): the belt holds the empty bottles for its drink before it
 * ({@link #holdsBack}), it takes the next as it is ready to fill it ({@link #takeWaiting}), and the bottles it fills - and
 * anything not for its drink - go back onto the belt ahead of it, one at a time at the belt's own pace
 * ({@link #setBackOnBelt}), to ride on to whatever stands at the line's end. The drink comes in by pipe, the corks by
 * hopper, by pipe or on the same belt; a Motor, a Drive Wheel or Tec's Shaft on its east side turns it.
 */
public class BottlerBlockEntity extends CrankedMachineBlockEntity {
    public static final int BOTTLES = 0;
    public static final int CLOSURES = 1;
    public static final int OUTPUT = 2;
    public static final int CAPACITY = 4_000;
    public static final int TURNS = 3;

    private final Tank drink;
    private int turns;
    /** The drink the turns so far were for; another drink in the reservoir starts them over (unknown after loading: kept). */
    private @Nullable Fluid turnedFor;
    private boolean drinkKnown;
    /** On the client: the bottle under the filler, as last told. */
    private ItemStack seenBottle = ItemStack.EMPTY;
    /** On the client: what it shuts bottles with, as last told ({@link #holdsBack}). */
    private ItemStack seenClosure = ItemStack.EMPTY;
    /**
     * The drink it last held: run dry, it goes on holding that drink's bottles back on its belt ({@link #holdsBack}) until
     * there is more of it, rather than let them by unfilled. Told to the client, whose belts must move as the server's.
     */
    private Fluid lastDrink = Fluids.EMPTY;
    /** How many bottles it has filled since it was loaded: told to the client, where the filler comes down for each ({@link #fillerDown}). */
    private int filled;
    private int seenFilled = -1;
    private long downUntil;
    /** How far into the belt before its own, from their seam, a bottle held back is reached for: it waits against the seam. */
    private static final double REACH = 0.35;
    /** A belt's bare pace, ticks a block: what it sets back on the belt goes no faster, so it rides off one by one. */
    private static final int SET_DOWN_EVERY = 8;
    /** The bottle, closure and drink the client is told of ({@link #tellClient}), as they last were. */
    private List<Object> toldLook = List.of();
    /** The game tick it last set something on the belt (not saved). */
    private long setDownAt = -SET_DOWN_EVERY;

    public BottlerBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBottling.BOTTLER_ENTITY.get(), pos, state, 3);
        OneTank handler = new OneTank(CAPACITY) {
            @Override
            public boolean isValid(int index, FluidResource resource) {
                return Bottling.of(resource.getFluid()) != null;
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return BottlerBlockEntity.this.leftOver() ? super.extract(index, resource, amount, transaction) : 0;
            }

            @Override
            protected void onContentsChanged(int index, FluidStack previous) {
                BottlerBlockEntity.this.tankChanged();
            }
        };
        this.drink = this.tank("drink", handler, true);
    }

    /** Whether what is in is short of a bottle with no bottles for it here: a pipe may draw it off. */
    public boolean leftOver() {
        Bottling bottling = this.bottling();
        return bottling != null && this.drink.amount() < bottling.amount() && !this.items.get(BOTTLES).is(bottling.bottle());
    }

    @Override
    public boolean dregs(Tank tank) {
        return this.leftOver();
    }

    /** Whether {@code stack} in {@code slot} is a bottle or a closure that is not for the drink in the reservoir. */
    private boolean notForThis(int slot, ItemStack stack) {
        Bottling bottling = this.bottling();
        if (bottling == null || stack.isEmpty()) {
            return false;
        }
        return slot == BOTTLES ? !stack.is(bottling.bottle()) : slot == CLOSURES && !bottling.closure().test(stack);
    }

    /**
     * A bottle or closure for the drink in it, given by hand where one for another drink stands: the two change places. (Its line said
     * that it needed a spirits bottle, and with a wine bottle left in it a click with one, that there was no room: a newcomer, 2026-12-25.)
     */
    @Override
    public ItemStack makeWay(ItemStack stack) {
        for (int slot : new int[] {BOTTLES, CLOSURES}) {
            ItemStack held = this.items.get(slot);
            if (this.canPlaceItem(slot, stack) && this.notForThis(slot, held) && !this.notForThis(slot, stack)) {
                this.setItem(slot, ItemStack.EMPTY);
                return held;
            }
        }
        return ItemStack.EMPTY;
    }

    /** How the drink in the reservoir is bottled, or null for none. */
    public @Nullable Bottling bottling() {
        return this.drink.amount() == 0 ? null : Bottling.of(this.drink.fluid());
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.drink.amount() > 0 && this.drink.fluid() != this.lastDrink) {
            this.lastDrink = this.drink.fluid();
            this.setChanged();
        }
        if (state.getValue(BottlerBlock.ON_BELT)) {
            this.setBackOnBelt(level, pos);
            this.takeFromBelt(level, pos);
            this.takeWaiting(level, pos);
        }
    }

    /**
     * Whether the belt carrying into the one under it keeps {@code stack} at its end (ConveyorBeltMixin): an empty bottle
     * for the drink it fills - or last filled, run dry - always. It takes them one at a time from there as it is ready for
     * them ({@link #takeWaiting}), so none rides by unfilled while it is busy with one, short of drink or out of corks (the
     * user, 2026-12-20: 「処理している間は、手前で瓶を待たせる機能が必要だと思う」), as a Loading Arm's machine has its belt hold
     * what it takes. One that has had no drink yet holds back every bottle its corks or caps shut, or with none of those
     * every bottle: set going from its harvest, a line's empties were all in the chest at its end before the first wine
     * came (a whole line built and run, 2026-12-21). Asked alike on the server and on a client, which is told of both.
     */
    public boolean holdsBack(ItemStack stack) {
        if (!this.onBelt()) {
            return false;
        }
        Fluid now = this.shown(0).isEmpty() ? this.lastDrink : this.shown(0).getFluid();
        if (now == Fluids.EMPTY) {
            ItemStack closure = this.level != null && this.level.isClientSide() ? this.seenClosure : this.items.get(CLOSURES);
            return Bottling.isBottle(stack) && (closure.isEmpty() || Bottling.shuts(closure, stack));
        }
        Bottling bottling = Bottling.of(now);
        return bottling != null && stack.is(bottling.bottle());
    }

    /** The next of the bottles held back before it, once none stands under its valve and it can fill one more; none off a belt that stands. */
    private void takeWaiting(ServerLevel level, BlockPos pos) {
        Bottling bottling = this.bottling();
        if (bottling == null || !this.items.get(BOTTLES).isEmpty() || this.drink.amount() < bottling.amount()
                || !bottling.closure().test(this.items.get(CLOSURES))) {
            return;
        }
        BlockPos under = pos.below();
        double top = under.getY() + ConveyorBeltBlock.HEIGHT / 16.0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos before = under.relative(side);
            if (!level.isLoaded(before) || !(level.getBlockEntity(before) instanceof BeltOnward belt)
                    || !belt.nookcask$carries() || !under.equals(belt.nookcask$carriesTo(level))) {
                continue;
            }
            // the strip of that belt against the seam, where what is held back lies
            AABB strip = new AABB(under.getX() + 0.1, top - 0.1, under.getZ() + 0.1, under.getX() + 0.9, top + 0.5, under.getZ() + 0.9)
                    .move(side.getStepX() * (0.5 + REACH / 2), 0, side.getStepZ() * (0.5 + REACH / 2))
                    .inflate(side.getStepX() != 0 ? (REACH - 0.8) / 2 : 0, 0, side.getStepZ() != 0 ? (REACH - 0.8) / 2 : 0);
            for (ItemEntity waiting : level.getEntitiesOfClass(ItemEntity.class, strip, ItemEntity::isAlive)) {
                ItemStack stack = waiting.getItem().copy();
                if (!this.holdsBack(stack) || !this.insert(BOTTLES, stack.copyWithCount(1)).isEmpty()) {
                    continue;
                }
                stack.shrink(1);
                if (stack.isEmpty()) {
                    waiting.discard();
                } else {
                    waiting.setItem(stack);
                }
                return;
            }
        }
    }

    /** Over a belt, its bottles are kept in it by a signal, as another machine's liquid is. */
    @Override
    protected boolean heldIn() {
        return this.stalled() == MachineStatus.OUTPUT_BLOCKED && this.onBelt() && this.holdsOutput();
    }

    /** Whether it stands over a belt: the bottle under its valve is drawn standing on the belt. */
    public boolean onBelt() {
        return this.getBlockState().getOptionalValue(BottlerBlock.ON_BELT).orElse(false);
    }

    /**
     * What it is done with, onto the belt under it through the belt's top (Tec sets it down a little ahead of the
     * middle, so it rides on and is not taken again): a filled bottle, else a bottle or closure not for its drink.
     */
    private void setBackOnBelt(ServerLevel level, BlockPos pos) {
        if (level.getGameTime() - this.setDownAt < SET_DOWN_EVERY || this.holdsOutput() || MotorBlockEntity.holdsHandOut(this)) {
            return; // (a signal, on it or on its Motor, keeps what it has made in it: Nookworks' rule for a machine's own way out)
        }
        int slot = !this.items.get(OUTPUT).isEmpty() ? OUTPUT
                : this.notForThis(BOTTLES, this.items.get(BOTTLES)) ? BOTTLES
                : this.notForThis(CLOSURES, this.items.get(CLOSURES)) ? CLOSURES : -1;
        if (slot < 0) {
            return;
        }
        var belt = level.getCapability(Capabilities.Item.BLOCK, pos.below(), Direction.UP);
        if (belt == null) {
            return;
        }
        ItemStack left = ItemUtil.insertItemReturnRemaining(belt, this.items.get(slot).copyWithCount(1), false, null);
        if (left.isEmpty()) {
            this.items.get(slot).shrink(1);
            this.setDownAt = level.getGameTime();
            this.setChanged();
        }
    }

    /**
     * Closures for its drink riding the belt under its valve, and empty bottles for it set down there (those coming along
     * the belt wait before it: {@link #takeWaiting}), taken off it: a bottle only while it has the drink and a closure for
     * one more, so every bottle it takes it fills. Closures it takes run dry too, for the drink it last held, and before
     * its first drink whichever come first: they come along the belt but once, with the bottles.
     */
    private void takeFromBelt(ServerLevel level, BlockPos pos) {
        Bottling bottling = this.bottling();
        Bottling last = bottling != null || this.lastDrink == Fluids.EMPTY ? bottling : Bottling.of(this.lastDrink);
        double top = pos.getY() - 1 + ConveyorBeltBlock.HEIGHT / 16.0;
        AABB under = new AABB(pos.getX() + 0.3, top - 0.05, pos.getZ() + 0.3, pos.getX() + 0.7, top + 0.4, pos.getZ() + 0.7);
        for (ItemEntity riding : level.getEntitiesOfClass(ItemEntity.class, under, ItemEntity::isAlive)) {
            ItemStack stack = riding.getItem().copy(); // a copy: the entity tells its clients only of another stack
            int room = 0;
            int slot = -1;
            if (bottling != null && stack.is(bottling.bottle())) {
                int bottles = this.items.get(BOTTLES).is(bottling.bottle()) ? this.items.get(BOTTLES).getCount() : this.items.get(BOTTLES).isEmpty() ? 0 : -1;
                int closures = bottling.closure().test(this.items.get(CLOSURES)) ? this.items.get(CLOSURES).getCount() : 0;
                if (bottles >= 0) {
                    room = Math.min(this.drink.amount() / bottling.amount(), closures) - bottles;
                    slot = BOTTLES;
                }
            } else if ((last == null ? Bottling.isClosure(stack) : last.closure().test(stack)) && (this.items.get(CLOSURES).isEmpty() || ItemStack.isSameItemSameComponents(this.items.get(CLOSURES), stack))) {
                room = stack.getMaxStackSize() - this.items.get(CLOSURES).getCount();
                slot = CLOSURES;
            }
            int taking = Math.min(room, stack.getCount());
            if (slot < 0 || taking <= 0) {
                continue;
            }
            int taken = taking - this.insert(slot, stack.copyWithCount(taking)).getCount();
            if (taken <= 0) {
                continue; // a bottle with a name of its own does not go on the plain ones: it rides on
            }
            stack.shrink(taken);
            if (stack.isEmpty()) {
                riding.discard();
            } else {
                riding.setItem(stack);
            }
            this.setChanged();
        }
    }

    @Override
    protected boolean ready() {
        Bottling bottling = this.bottling();
        return bottling != null && this.drink.amount() >= bottling.amount() && this.items.get(BOTTLES).is(bottling.bottle())
                && bottling.closure().test(this.items.get(CLOSURES)) && this.fits(OUTPUT, new ItemStack(bottling.result()));
    }

    @Override
    protected @Nullable MachineStatus stalled() {
        Bottling bottling = this.bottling();
        if (bottling == null || this.drink.amount() < bottling.amount()) {
            return null;
        }
        if (!this.items.get(BOTTLES).is(bottling.bottle()) || !bottling.closure().test(this.items.get(CLOSURES))) {
            return MachineStatus.NO_REAGENT;
        }
        return this.fits(OUTPUT, new ItemStack(bottling.result())) ? null : MachineStatus.OUTPUT_BLOCKED;
    }

    @Override
    protected void turned(ServerLevel level) {
        Bottling bottling = this.bottling();
        Fluid drink = bottling == null ? null : this.drink.fluid();
        boolean sameDrink = !this.drinkKnown || drink == this.turnedFor;
        this.drinkKnown = true;
        this.turnedFor = drink;
        // another bottle, or another drink in the reservoir (red wine drawn off and white poured in): the turns start over
        if (!this.sameAsBefore(this.items.get(BOTTLES)) | !sameDrink) {
            this.turns = 0;
        }
        if (bottling == null || ++this.turns < TURNS) {
            return;
        }
        this.turns = 0;
        this.filled++;
        boolean corked = this.items.get(CLOSURES).is(DrinkBottling.CORK.get());
        this.items.get(BOTTLES).shrink(1);
        this.items.get(CLOSURES).shrink(1);
        Tanks.set(this.drink.handler(), this.drink.fluid(), this.drink.amount() - bottling.amount());
        this.insert(OUTPUT, new ItemStack(bottling.result()));
        level.playSound(null, this.worldPosition, (corked ? DrinkSounds.BOTTLER_CORK : DrinkSounds.BOTTLER_CAP).get(), SoundSource.BLOCKS,
                1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        this.lookChanged();
    }

    @Override
    protected SoundEvent turnSound() {
        return DrinkSounds.BOTTLER_TURN.get();
    }

    /** The bottle standing under the filler, as drawn: a finished one before the next empty one; on the client as told. */
    public ItemStack shownBottle() {
        if (this.level != null && this.level.isClientSide()) {
            return this.seenBottle;
        }
        ItemStack done = this.items.get(OUTPUT);
        return done.isEmpty() || this.turns > 0 ? this.items.get(BOTTLES) : done;
    }

    @Override
    protected int[] shownSlots() {
        return new int[] {CLOSURES};
    }

    /** The turns so far on the bottle under the filler: while there are any, the filler is down on it. */
    @Override
    protected int look() {
        return this.turns;
    }

    /**
     * On the client: whether the filler is down on its bottle - while that is being filled, and for a moment as it is shut; so it
     * is seen to come down too where a geared Motor gives all of a bottle's turns at once.
     */
    public boolean fillerDown() {
        return this.seenLook() > 0 || this.level != null && this.level.getGameTime() < this.downUntil;
    }

    /** At the filler, the bottle drawn there comes out first: a finished one, or the empty one being filled. */
    @Override
    public int[] takeFrom(int[] slots) {
        ItemStack done = this.items.get(OUTPUT);
        boolean empties = done.isEmpty() || this.turns > 0;
        return slots.length == 2 && slots[0] == OUTPUT && slots[1] == BOTTLES && empties ? new int[] {BOTTLES, OUTPUT} : slots;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.BOTTLER;
    }

    @Override
    public int done() {
        return this.turns;
    }

    @Override
    public int all() {
        return TURNS;
    }

    @Override
    public Component status() {
        Bottling bottling = this.bottling();
        if (bottling == null || this.drink.amount() < bottling.amount()) {
            Component ready = this.readyAt(OUTPUT);
            if (ready != null) {
                return ready;
            }
        }
        if (bottling == null) {
            return Component.translatable("nookcask.bottler.idle");
        }
        if (this.drink.amount() < bottling.amount()) {
            return Component.translatable("nookcask.bottler.too_little", Decimals.grouped(bottling.amount()));
        }
        if (!this.items.get(BOTTLES).is(bottling.bottle())) {
            return Component.translatable("nookcask.bottler.needs", new ItemStack(bottling.bottle()).getHoverName());
        }
        if (!bottling.closure().test(this.items.get(CLOSURES))) {
            ItemStack[] closures = bottling.closure().items().map(ItemStack::new).toArray(ItemStack[]::new);
            return Component.translatable("nookcask.bottler.needs", closures.length == 0 ? Component.literal("?") : closures[0].getHoverName());
        }
        if (!this.fits(OUTPUT, new ItemStack(bottling.result()))) {
            return Component.translatable("nookcask.bottler.full");
        }
        int bottles = Math.min(this.drink.amount() / bottling.amount(), Math.min(this.items.get(BOTTLES).getCount(), this.items.get(CLOSURES).getCount()));
        return this.turns(new ItemStack(bottling.result()).getHoverName(), bottles, this.turns, TURNS); // (as many as it makes with what is in it)
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == BOTTLES ? Bottling.isBottle(stack) : slot == CLOSURES && Bottling.isClosure(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[] {OUTPUT, BOTTLES, CLOSURES} : new int[] {BOTTLES, CLOSURES, OUTPUT};
    }

    /** What it made, and bottles and closures not for the drink in it, come out below; the rest stays for the filler. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT || side == Direction.DOWN && this.notForThis(slot, this.items.get(slot));
    }

    @Override
    public int[] takeOrder() {
        return new int[] {OUTPUT, BOTTLES, CLOSURES};
    }

    /** Whatever changed, the bottle under the filler, the closure or its drink may have: the client is told when one did. */
    @Override
    public void setChanged() {
        super.setChanged();
        List<Object> now = List.of(this.shownBottle().getItem(), this.items.get(CLOSURES).getItem(), this.lastDrink);
        if (!now.equals(this.toldLook)) {
            this.toldLook = now;
            this.lookChanged();
        }
    }

    @Override
    protected void tellClient(CompoundTag tag) {
        ItemStack bottle = this.shownBottle();
        tag.putInt("filled", this.filled);
        if (this.lastDrink != Fluids.EMPTY) {
            tag.putString("last_drink", net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(this.lastDrink).toString());
        }
        if (!bottle.isEmpty()) {
            tag.putString("bottle", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(bottle.getItem()).toString());
        }
        ItemStack closure = this.items.get(CLOSURES);
        if (!closure.isEmpty()) {
            tag.putString("closure", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(closure.getItem()).toString());
        }
    }

    @Override
    protected void told(ValueInput input) {
        this.lastDrink = drinkNamed(input);
        this.seenBottle = itemNamed(input, "bottle");
        this.seenClosure = itemNamed(input, "closure");
        int filled = input.getIntOr("filled", 0);
        if (this.seenFilled >= 0 && filled != this.seenFilled && this.level != null) {
            this.downUntil = this.level.getGameTime() + 6;
        }
        this.seenFilled = filled;
    }

    private static ItemStack itemNamed(ValueInput input, String key) {
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(input.getStringOr(key, ""));
        return id == null ? ItemStack.EMPTY
                : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("turns", this.turns);
        if (this.lastDrink != Fluids.EMPTY) {
            output.putString("last_drink", net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(this.lastDrink).toString());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.turns = input.getIntOr("turns", 0);
        this.lastDrink = drinkNamed(input);
    }

    private static Fluid drinkNamed(ValueInput input) {
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(input.getStringOr("last_drink", ""));
        return id == null ? Fluids.EMPTY : net.minecraft.core.registries.BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
    }
}
