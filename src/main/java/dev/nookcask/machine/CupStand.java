package dev.nookcask.machine;

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.Steaming;
import dev.nookcask.machine.DrinkMachineBlockEntity.Tank;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * The cup set into a machine that pours - the Samovar, the Espresso Machine, the Cocoa Pot, the Beer Tap, the Fermentation Tank (the user,
 * 2026-12-20: 「1っ個前のブロックに置くんじゃなくて、サモワールにカップをセットするっていう挙動が必要じゃない？」, 「ちゃんと蛇口の下に
 * 持っていくモーションが欲しい」): any of Nookworks' tableware or ours, one at a time. Set in, it slides under the spout
 * ({@link #SLIDE} ticks); poured into, the stream runs and the drink rises in it ({@link #POUR} ticks), and then it can be
 * taken full into the hand.
 * <p>
 * Its machine keeps the cup itself ({@code held}, {@code hold}: a slot, so a hopper sets cups in and takes full ones
 * out); this keeps how far it has slid and been poured. The drink is the cup's from the moment it is poured: a machine
 * broken in mid-pour drops it full.
 */
public final class CupStand {
    /** A cup: what a vessel holds, as a bottle (Nookworks' bottle table). */
    public static final int CUP = 250;
    /**
     * Where it stands in the machine, facing north, in pixels: its middle, its foot on the plate, and the spout's mouth
     * over it - the tallest vessel, seven pixels, goes between (the same numbers in tools/models/gen_cafe.py, gen_machines.py and
     * gen_bar_more.py).
     */
    public static final float X = 8;
    public static final float Z = 3;
    public static final float FOOT = 1;
    public static final float SPOUT = 8;
    /** Ticks a cup takes to slide under the spout, and to be poured. */
    public static final int SLIDE = 8;
    public static final int POUR = 24;
    /**
     * How a pour goes, in its ticks, as it is drawn: the tap is open from {@link #OPENED}, the stream's foot leaves it at
     * {@link #FALLS} and is on the cup's floor at {@link #LANDS}; the tap begins to shut at {@link #SHUTS}, and the last of
     * the stream leaves it then and is down at {@link #DOWN}, the cup full.
     */
    private static final double OPENED = 4;
    private static final double FALLS = 1.5;
    private static final double LANDS = 4;
    private static final double SHUTS = POUR - 4;
    private static final double DOWN = POUR - 1.5;

    private final Supplier<ItemStack> held;
    private final Consumer<ItemStack> hold;
    /** The cup as last looked at: another there has just been set in. */
    private ItemStack last = ItemStack.EMPTY;
    private int slid = SLIDE;
    /** Ticks of the pour left. */
    private int left;
    private boolean changed;

    // on the client, as last told
    private ItemStack seen = ItemStack.EMPTY;
    private @Nullable Fluid seenDrink;
    private long setAt;
    private long pouredAt;

    public CupStand(Supplier<ItemStack> held, Consumer<ItemStack> hold) {
        this.held = held;
        this.hold = hold;
    }

    /** Whether {@code stack} is an empty vessel: any tableware with nothing in it. */
    public static boolean vessel(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof TablewareBlock && !stack.has(ModDataComponents.POURED.get());
    }

    // ---- the server ----

    public ItemStack cup() {
        return this.held.get();
    }

    public boolean isEmpty() {
        return this.held.get().isEmpty();
    }

    /** Whether a cup stands there, full or empty, on the server as on a client. */
    public boolean stands() {
        return !this.isEmpty() || !this.seen.isEmpty();
    }

    /** Whether an empty cup stands under the spout, ready to be poured into. */
    public boolean waits() {
        return this.slid >= SLIDE && vessel(this.held.get());
    }

    /** Whether the cup in it is being poured into. */
    public boolean pouring() {
        return this.left > 0;
    }

    /** Whether the cup in it is full, and the pour done. */
    public boolean full() {
        ItemStack cup = this.held.get();
        return !this.pouring() && !cup.isEmpty() && !vessel(cup);
    }

    /** What a machine with a drink ready says of the cup in it, a wine glass by its name: it is being poured, or stands there full; null when neither. */
    public @Nullable Component said() {
        String said = this.pouring() ? "nookcask.cafe.pouring" : this.full() ? "nookcask.cafe.cup_full" : null;
        return said == null ? null : Component.translatable(said, this.held.get().getHoverName());
    }

    /** How far the cup is poured, in percent: 100 for a full one, 0 for an empty one or none. */
    public int poured() {
        return this.pouring() ? Math.max(1, (POUR - this.left) * 100 / POUR) : this.full() ? 100 : 0;
    }

    /** Pours {@code fluid} into the cup that {@link #waits}; the drink is the caller's to take from where it was. */
    public void pour(ServerLevel level, BlockPos pos, Fluid fluid) {
        this.pour(level, pos, fluid, DrinkSounds.POUR.get());
    }

    /** {@link #pour(ServerLevel, BlockPos, Fluid)}, heard as {@code sound}. */
    public void pour(ServerLevel level, BlockPos pos, Fluid fluid, SoundEvent sound) {
        this.hold.accept(HandDrinks.filled(this.held.get(), fluid));
        this.last = this.held.get().copy();
        this.left = POUR;
        this.changed = true;
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8F, 0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    /** A cup poured from {@code tank}, if one waits and there is a cup of it: true when it was. */
    public boolean pourFrom(ServerLevel level, BlockPos pos, Tank tank) {
        Fluid fluid = tank.fluid();
        if (!this.waits() || tank.amount() < CUP || !TablewareDrinks.servable(fluid)) {
            return false;
        }
        Tanks.set(tank.handler(), fluid, tank.amount() - CUP);
        this.pour(level, pos, fluid);
        return true;
    }

    /** Takes the cup out, full or empty; nothing while it is being poured into. */
    public ItemStack take() {
        if (this.pouring()) {
            return ItemStack.EMPTY;
        }
        ItemStack cup = this.held.get();
        this.hold.accept(ItemStack.EMPTY);
        return cup;
    }

    /** A tick: a cup set in since the last one starts to slide, a pour runs on. */
    public void tick(ServerLevel level, BlockPos pos) {
        ItemStack now = this.held.get();
        if (now.isEmpty() ? !this.last.isEmpty() : !ItemStack.isSameItemSameComponents(now, this.last)) {
            this.slid = now.isEmpty() || !vessel(now) ? SLIDE : 0;
            this.left = 0;
            this.last = now.copy();
            this.changed = true;
            if (!now.isEmpty()) {
                level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
            }
            return;
        }
        if (this.slid < SLIDE) {
            this.slid++;
        }
        if (this.left > 0) {
            this.left--;
        }
    }

    /** Whether what is drawn of it changed since last asked: the client is told at once. */
    public boolean takeChanged() {
        boolean was = this.changed;
        this.changed = false;
        return was;
    }

    /** Loaded from a save: the cup in it stands where it stood. */
    public void loaded() {
        this.last = this.held.get().copy();
        this.slid = SLIDE;
        this.left = 0;
    }

    /** What a client is told of it. */
    public void tell(CompoundTag tag) {
        ItemStack cup = this.held.get();
        if (cup.isEmpty()) {
            return;
        }
        tag.putString("cup", BuiltInRegistries.ITEM.getKey(cup.getItem()).toString());
        tag.putInt("cup_slid", this.slid);
        Fluid drink = HandDrinks.in(cup);
        if (drink != null) {
            tag.putString("cup_drink", BuiltInRegistries.FLUID.getKey(drink).toString());
            tag.putInt("cup_left", this.left);
        }
    }

    // ---- the client ----

    /** On the client: what {@link #tell} said, at game time {@code now}. */
    public void told(ValueInput input, long now) {
        Identifier id = Identifier.tryParse(input.getStringOr("cup", ""));
        this.seen = id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        this.setAt = now - input.getIntOr("cup_slid", SLIDE);
        Identifier drink = Identifier.tryParse(input.getStringOr("cup_drink", ""));
        Fluid fluid = drink == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getOptional(drink).orElse(Fluids.EMPTY);
        this.seenDrink = fluid == Fluids.EMPTY ? null : fluid;
        this.pouredAt = now - (POUR - input.getIntOr("cup_left", 0));
    }

    /** On the client: the empty vessel in it, or empty. */
    public ItemStack shown() {
        return this.seen;
    }

    /** On the client: what is in the cup, or being poured into it. */
    public @Nullable Fluid shownDrink() {
        return this.seenDrink;
    }

    /** On the client: how far it has slid in, 0 to 1, easing to a stop. */
    public float slide(double now) {
        float t = (float) Math.clamp((now - this.setAt) / SLIDE, 0.0, 1.0);
        return 1 - (1 - t) * (1 - t);
    }

    /** On the client: how far the tap over it is open, 0 to 1: turned as a pour begins, and shut again as it ends. */
    public float open(double now) {
        double t = now - this.pouredAt;
        return this.seenDrink == null || t <= 0 || t >= POUR ? 0 : Eased.smooth(t / OPENED) * Eased.smooth((POUR - t) / (POUR - SHUTS));
    }

    /** On the client: how far the pour under way is, 0 to 1; 1 while none is. */
    public float run(double now) {
        return this.seenDrink == null ? 1 : (float) Math.clamp((now - this.pouredAt) / POUR, 0.0, 1.0);
    }

    /** On the client: how full it is, 0 to 1, from where the stream lands to where the last of it does. */
    public float level(double now) {
        return this.seenDrink == null ? 0 : (float) Math.clamp((now - this.pouredAt - LANDS) / (DOWN - LANDS), 0.0, 1.0);
    }

    /** On the client: whether there is a stream, from its foot leaving the spout to its end reaching the drink. */
    public boolean streams(double now) {
        double t = now - this.pouredAt;
        return this.seenDrink != null && t > FALLS && t < DOWN;
    }

    /** On the client: how far down the stream's foot is, 0 at the spout, 1 in the cup: it falls faster and faster. */
    public float foot(double now) {
        return fallen(now - this.pouredAt - FALLS, LANDS - FALLS);
    }

    /** On the client: how far down the stream's upper end is, 0 while the tap runs. */
    public float tail(double now) {
        return fallen(now - this.pouredAt - SHUTS, DOWN - SHUTS);
    }

    private static float fallen(double since, double takes) {
        double part = Math.clamp(since / takes, 0.0, 1.0);
        return (float) (part * part);
    }

    /** On the client, each tick: drops thrown up where the stream meets the drink, and the steam off a hot one. */
    public void clientTick(Level level, BlockPos pos, Direction facing) {
        double now = level.getGameTime();
        float full = this.level(now);
        if (full <= 0 || !(this.seen.getItem() instanceof BlockItem item)) {
            return;
        }
        RandomSource random = level.getRandom();
        double[] at = Shapes.point(facing, X / 16.0, Z / 16.0);
        double rim = TablewareBlock.rim(item.getBlock().defaultBlockState());
        if (full < 1) {
            if (random.nextInt(2) == 0) {
                double drink = FOOT + 1 + (rim - 1.5) * full;
                level.addParticle(DrinkParticles.drop(this.seenDrink), pos.getX() + at[0], pos.getY() + drink / 16, pos.getZ() + at[1],
                        (random.nextDouble() - 0.5) * 0.05, 0.06 + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.05);
            }
        } else if (Steaming.hot(this.seenDrink) && random.nextInt(STEAMS) == 0) {
            DrinkParticles.wisp(level, new Vec3(pos.getX() + at[0], pos.getY() + (FOOT + rim) / 16, pos.getZ() + at[1]), 0.05, random);
        }
    }

    /** A hot drink lets a wisp of steam go once in so many ticks, one after another. */
    private static final int STEAMS = 13;
}
