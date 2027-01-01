package dev.nookcask.machine;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkMachineBlockEntity.Tank;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.rope.HeldClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * A bucket or a bottle used on a drink machine by hand: a full one is poured into the first tank that takes its liquid
 * and has room for all of it; an empty one is filled from what the machine has made, or - with nothing made - from what
 * it was given, so a liquid poured in by mistake can be taken back. Bottles are Nookworks' bottle table's
 * ({@link Bottles}): a quarter of a bucket each. A bottle at a machine with only a liquid with no bottle to give (must, wort)
 * is told so, rather than that there is too little. A press held on does not take back what it poured in, nor pour back what
 * it drew ({@link #heldOn}).
 */
public final class Pouring {
    public static final int BUCKET = 1_000;

    /** Each player's slot in the hand as a click last poured, drew, or turned a handle with a bucket or a bottle held ({@link #pressed}). */
    private static final Map<Player, Integer> PRESSED = new WeakHashMap<>();

    private Pouring() {}

    /** What a full bucket or bottle holds, how much, and which of the two it is. */
    public record Full(Fluid fluid, int amount, boolean bucket) {
        /** What {@code full} leaves, poured out. */
        public ItemStack left(ItemStack full) {
            return this.bucket ? emptied(full) : new ItemStack(Items.GLASS_BOTTLE);
        }

        public SoundEvent sound() {
            return this.bucket ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY;
        }
    }

    /** {@code stack} as a full bucket or bottle; null for anything else, an empty one too. */
    public static @Nullable Full full(ItemStack stack) {
        if (bucketed(stack) instanceof Fluid fluid) {
            return new Full(fluid, BUCKET, true);
        }
        if (stack.is(Items.MILK_BUCKET) && NeoForgeMod.MILK.isBound()) {
            return new Full(NeoForgeMod.MILK.get(), BUCKET, true); // vanilla's milk bucket is no BucketItem
        }
        return Bottles.fluidOf(stack) instanceof Fluid fluid ? new Full(fluid, Bottles.AMOUNT, false) : null;
    }

    /**
     * Whether {@code stack} is a bucket or a bottle that has nothing to do at the machine: a full one with no room for it, an
     * empty one with too little made to fill it. At a handle with work on it such a click turns the handle: the bucket just
     * emptied into a Bottler, still in the hand that went to its handle, took the wine out again (a newcomer, 2026-12-25).
     */
    public static boolean idle(DrinkMachineBlockEntity machine, ItemStack stack) {
        if (full(stack) instanceof Full full) {
            return machine.tanks().stream().noneMatch(tank -> tank.input() && tank.handler().isValid(0, FluidResource.of(full.fluid()))
                    && (tank.room(full.fluid()) >= full.amount() || tank.fluid() != full.fluid() && machine.washesOut(tank)));
        }
        boolean bucket = stack.is(Items.BUCKET);
        return (bucket || stack.is(Items.GLASS_BOTTLE)) && machine.tanks().stream().noneMatch(tank -> !tank.input()
                && tank.amount() >= (bucket ? BUCKET : Bottles.AMOUNT) && !filled(tank.fluid(), bucket).isEmpty());
    }

    /**
     * Whether {@code player}'s click now is the button held on, after the one that filled or emptied what is in this hand: it
     * would only undo it, and a press a moment long poured a bucket in and had it out again. (A stack of bottles goes on being
     * filled: the hand still holds an empty one.) So too after a turn of a handle, bucket in hand: held on past the last turn,
     * it would have drawn what the machine was given. Server side.
     */
    public static boolean heldOn(Player player) {
        return !player.level().isClientSide() && Integer.valueOf(player.getInventory().getSelectedSlot()).equals(PRESSED.get(player))
                && HeldClick.repeats(player);
    }

    /** {@code player}'s hand has poured out or filled one of {@code before}: with no more of the same in it, {@link #heldOn} tells the same press. */
    public static void swapped(Player player, InteractionHand hand, ItemStack before) {
        if (!ItemStack.isSameItemSameComponents(player.getItemInHand(hand), before)) {
            pressed(player);
        }
    }

    /** {@code player}'s click did what the same press, held on, is not to go on from ({@link #heldOn}). */
    public static void pressed(Player player) {
        if (!player.level().isClientSide() && !(player instanceof FakePlayer)) { // a machine that clicks has no button to hold
            PRESSED.put(player, player.getInventory().getSelectedSlot());
            HeldClick.mark(player);
        }
    }

    /** What using {@code stack} on the machine did, or null when it is no container of liquid. */
    public static @Nullable InteractionResult use(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
            DrinkMachineBlockEntity machine) {
        if (machine.tanks().isEmpty()) {
            return null;
        }
        Full full = full(stack);
        if ((full != null || stack.is(Items.BUCKET) || stack.is(Items.GLASS_BOTTLE)) && heldOn(player)) {
            return InteractionResult.SUCCESS;
        }
        if (full != null) {
            return pourIn(level, pos, player, hand, stack, machine, full);
        }
        if (stack.is(Items.BUCKET)) {
            return drawOut(level, pos, player, hand, stack, machine, BUCKET, true);
        }
        if (stack.is(Items.GLASS_BOTTLE)) {
            return drawOut(level, pos, player, hand, stack, machine, Bottles.AMOUNT, false);
        }
        return stack.getItem() instanceof BucketItem || ItemAccess.forPlayerInteraction(player, hand).getCapability(Capabilities.Fluid.ITEM) == null
                ? null : holder(level, pos, player, hand, stack, machine);
    }

    /**
     * Anything else that holds liquid - the Teapot, another mod's canteen: filled from what the machine has made, else
     * emptied into what it takes, as at the Keg. (Its tanks let nothing in where they give, and nothing out where they take.)
     */
    private static InteractionResult holder(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
            DrinkMachineBlockEntity machine) {
        if (level.isClientSide() || heldOn(player)) {
            return InteractionResult.SUCCESS; // what the tanks hold is the server's to know
        }
        ItemStack before = stack.copy();
        for (boolean made : new boolean[] {true, false}) {
            for (Tank tank : machine.tanks()) {
                if (tank.input() != made && FluidUtil.interactWithFluidHandler(player, hand, pos, tank.handler(), null)) {
                    swapped(player, hand, before);
                    return InteractionResult.SUCCESS;
                }
            }
        }
        FluidStack held = FluidUtil.getFirstStackContained(stack);
        if (held.isEmpty()) {
            return say(level, player, Component.translatable("nookcask.machine.too_little"));
        }
        for (Tank tank : machine.tanks()) {
            if (tank.input() && tank.handler().isValid(0, FluidResource.of(held))) {
                return say(level, player, tank.amount() > 0 && tank.fluid() != held.getFluid() ? holding(tank)
                        : Component.translatable("nookcask.machine.no_room"));
            }
        }
        return say(level, player, refused(machine, held.getHoverName()));
    }

    /**
     * The liquid a full bucket holds, or null for any other item: an empty bucket, or one with a creature in it (a fish,
     * an axolotl, a tadpole: its water poured into a machine, the creature would be lost; vanilla's cauldron takes none).
     */
    public static @Nullable Fluid bucketed(ItemStack stack) {
        return stack.getItem() instanceof BucketItem item && !(item instanceof MobBucketItem) && item.getContent() != Fluids.EMPTY
                ? item.getContent() : null;
    }

    /** The empty bucket {@code full} leaves: its own kind, where another mod has one. */
    public static ItemStack emptied(ItemStack full) {
        ItemStackTemplate left = full.getCraftingRemainder();
        return left == null ? new ItemStack(Items.BUCKET) : left.create();
    }

    /** That it still holds another liquid: that is why, not the one in hand. */
    private static Component holding(Tank tank) {
        return Component.translatable("nookcask.machine.tank_holds", Tanks.held(tank.handler()).getHoverName());
    }

    /** That {@code what}, a liquid, does not go in; and while the machine waits for something, what does, in its own words. */
    private static Component refused(DrinkMachineBlockEntity machine, Component what) {
        Component refused = Component.translatable("nookcask.machine.not_this_liquid", what);
        return machine.asks() instanceof Component asks ? Component.translatable("nookcask.machine.not_this_but", refused, asks) : refused;
    }

    private static @Nullable InteractionResult pourIn(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
            DrinkMachineBlockEntity machine, Full full) {
        Fluid fluid = full.fluid();
        for (Tank tank : machine.tanks()) {
            if (!tank.input() || !tank.handler().isValid(0, FluidResource.of(fluid))) {
                continue;
            }
            if (!level.isClientSide() && tank.amount() > 0 && tank.fluid() != fluid) {
                if (!machine.washesOut(tank)) {
                    return say(level, player, holding(tank));
                }
                Tanks.set(tank.handler(), Fluids.EMPTY, 0);
            }
            if (tank.room(fluid) < full.amount()) {
                say(level, player, Component.translatable("nookcask.machine.no_room"));
                return InteractionResult.CONSUME;
            }
            if (!level.isClientSide()) {
                Tanks.set(tank.handler(), fluid, tank.amount() + full.amount());
                ItemStack before = stack.copy();
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, full.left(stack)));
                swapped(player, hand, before);
                sound(level, pos, full.sound());
                level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (machine.takes(stack)) {
            return null; // not poured in, put in: a lava bucket is fuel to a Samovar or a Malt Kiln
        }
        if (level.isClientSide()) {
            return InteractionResult.CONSUME; // why, the server works out and says
        }
        return say(level, player, machine.takesWhenEmpty(fluid) ? holding(machine.tanks().getFirst()) : refused(machine, fluid.getDescription()));
    }

    private static InteractionResult drawOut(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
            DrinkMachineBlockEntity machine, int amount, boolean bucket) {
        if (level.isClientSide()) {
            // what the tanks hold is the server's to know, as at the Keg: an answer of PASS here has the client use the
            // bucket on, and the server, its bucket just filled, pour it out beside the machine
            return InteractionResult.SUCCESS;
        }
        // what it has made, if anything; what it was given only when it holds nothing made - a cup of coffee too little
        // for a bucket does not let the bucket take the water instead
        boolean hasMade = machine.tanks().stream().anyMatch(tank -> !tank.input() && tank.amount() > 0);
        Tank from = null;
        for (Tank tank : machine.tanks()) {
            if (tank.input() != hasMade && tank.amount() >= amount && !filled(tank.fluid(), bucket).isEmpty()) {
                from = tank;
                break;
            }
        }
        if (from == null) {
            List<Tank> holding = machine.tanks().stream().filter(tank -> tank.amount() > 0 && tank.input() != hasMade).toList();
            if (holding.isEmpty()) {
                return InteractionResult.PASS;
            }
            // a bottle at a machine that has made only what has no bottle (must, wort): that is why, not the amount in it
            if (!bucket && holding.stream().allMatch(tank -> filled(tank.fluid(), false).isEmpty())) {
                Tank most = holding.stream().max(Comparator.comparingInt(Tank::amount)).orElseThrow();
                Component liquid = most.fluid().getDescription();
                return say(level, player, most.amount() >= BUCKET ? Component.translatable("nookcask.machine.no_bottle", liquid) // (nor is it sent to a bucket in vain)
                        : Component.translatable("nookcask.machine.no_bottle_nor_bucket", liquid, Decimals.grouped(most.amount()), Decimals.grouped(BUCKET)));
            }
            Tank most = holding.stream().filter(tank -> !filled(tank.fluid(), bucket).isEmpty()).max(Comparator.comparingInt(Tank::amount)).orElse(holding.getFirst());
            return say(level, player, tooLittle(most.fluid(), most.amount(), amount));
        }
        Fluid fluid = from.fluid();
        Tanks.set(from.handler(), fluid, from.amount() - amount);
        ItemStack before = stack.copy();
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled(fluid, bucket)));
        swapped(player, hand, before);
        sound(level, pos, bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        return InteractionResult.SUCCESS;
    }

    /** That {@code held} mB of {@code fluid} do not fill what takes {@code amount}: at a bucket, that a glass bottle takes some, where it does. */
    public static Component tooLittle(Fluid fluid, int held, int amount) {
        return Component.translatable(amount == BUCKET && held >= Bottles.AMOUNT && !filled(fluid, false).isEmpty()
                ? "nookcask.machine.too_little_for_bucket" : "nookcask.machine.too_little_for", Decimals.grouped(held), Decimals.grouped(amount));
    }

    /** A bucket or bottle of {@code fluid}; empty when there is none. */
    public static ItemStack filled(Fluid fluid, boolean bucket) {
        if (bucket) {
            // the fluid names its bucket by key since 26.4; by its id, an unknown one is air (by the key it is null)
            Item item = BuiltInRegistries.ITEM.getValue(fluid.getBucket().identifier());
            return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        }
        return Bottles.filled(fluid);
    }

    private static InteractionResult say(Level level, Player player, Component line) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(line);
        }
        return InteractionResult.CONSUME;
    }

    private static void sound(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
