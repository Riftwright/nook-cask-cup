package dev.nookcask.bar;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.machine.Pouring;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.Decimals;
import dev.nookworks.cooking.GrillBlock;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * A Teapot: holds a bucket of one drink - tea, coffee, cocoa, anything a glass may hold, or water - in Nookworks' fluid
 * contents, as its tanks' items do, and pours it a cup at a time.
 * <ul>
 * <li>Filled at a Keg, a Copper Tank or any tank by clicking it with the teapot (the tank's own way with anything that
 * holds liquid, through the teapot's fluid capability, {@link BarCapabilities}); or in the inventory, as a bundle is
 * filled, by right-clicking it with a bottle or bucket of a drink held on the cursor (the empty bottle or bucket comes
 * back to the cursor).</li>
 * <li>Used on a glass, mug or cup standing on a table ({@link TablewareBlock}), it pours {@link #CUP} mB into the empty
 * one nearest where it is aimed, through Nookworks' own pouring ({@link TablewareBlock#fill}).</li>
 * <li>Sneaking, it is set down on a table as a block ({@link TeapotBlock}), keeping what is in it; broken, it is taken
 * back as it was. Without sneaking it is not set down: a click is for pouring (and with nothing there to pour into, says so).</li>
 * </ul>
 * How full it is shows as a bar under it in its slot, in the drink's colour, and in its tooltip.
 */
public class TeapotItem extends BlockItem {
    /** A bucket. */
    public static final int CAPACITY = 1000;
    /** A cup's worth: a bottle's, as Nookworks pours one bottle into one glass. */
    public static final int CUP = Bottles.AMOUNT;

    public TeapotItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** What a teapot holds, or empty; never more than a pot full, whatever a command or a creative client wrote. */
    public static FluidStack contents(ItemStack stack) {
        return bounded(stack.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY));
    }

    static FluidStack bounded(SimpleFluidContent kept) {
        FluidStack held = kept.copy();
        return held.getAmount() > CAPACITY ? held.copyWithAmount(CAPACITY) : held;
    }

    static void setContents(ItemStack stack, FluidStack contents) {
        if (contents.isEmpty()) {
            stack.remove(ModDataComponents.FLUID_CONTENTS.get());
        } else {
            stack.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(contents));
        }
    }

    /** What a teapot holds: a drink that may be poured into a glass, or water. */
    public static boolean holds(Fluid fluid) {
        return fluid != Fluids.EMPTY && TablewareDrinks.servable(fluid);
    }

    /** {@code held} and {@code amount} of {@code fluid} more in a pot, if it all fits; null when it does not go in. */
    static @Nullable FluidStack poured(FluidStack held, Fluid fluid, int amount) {
        return !holds(fluid) || (!held.isEmpty() && held.getFluid() != fluid) || held.getAmount() + amount > CAPACITY ? null
                : new FluidStack(TablewareDrinks.source(fluid), held.getAmount() + amount);
    }

    /** {@code amount} of {@code fluid} poured into the teapot {@code stack}, if it all fits; whether it did. */
    static boolean pourIn(ItemStack stack, Fluid fluid, int amount) {
        FluidStack filled = poured(contents(stack), fluid, amount);
        if (filled == null) {
            return false;
        }
        setContents(stack, filled);
        return true;
    }

    /** What a pot holds and how much it can, in Nookworks' own words for a tank. */
    static Component reads(FluidStack held) {
        return held.isEmpty() ? Component.translatable("nookworks.copper_tank.empty", Decimals.grouped(CAPACITY))
                : Component.translatable("nookworks.copper_tank.holds", held.getHoverName(), Decimals.grouped(held.getAmount()), Decimals.grouped(CAPACITY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TablewareBlock || level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set
                && set.things().stream().anyMatch(SmallThings.VESSEL::is)) {
            return this.pour(context.getItemInHand(), level, pos, context.getClickLocation(), player);
        }
        boolean sneaking = player != null && player.isSecondaryUseActive(), onTop = context.getClickedFace() == Direction.UP;
        BlockPlaceContext there = new BlockPlaceContext(context);
        if (state.is(BlockTags.CAMPFIRES) && !onTop) { // a look at a campfire from beside it lands on its logs: over the fire all the same
            BlockPlaceContext over = BlockPlaceContext.at(there, pos, Direction.UP);
            if (this.stands(over)) {
                there = over;
                onTop = true;
            }
        }
        if (player != null && !level.isClientSide()) {
            if (GrillBlock.overFire(state) && (onTop || !sneaking || !this.stands(there))) { // (sneaking at its side it goes down beside it, if it can stand there)
                player.sendOverlayMessage(Component.translatable("message.nookcask.teapot.not_on_a_grill"));
            } else if (onTop && !sneaking && this.stands(there)) {
                player.sendOverlayMessage(Component.translatable("message.nookcask.teapot.set_down"));
            }
        }
        return sneaking ? this.place(there) : InteractionResult.PASS; // set down, keeping what is in it
    }

    /** Whether it can be set down there. */
    private boolean stands(BlockPlaceContext there) {
        return there.canPlace() && this.getPlacementState(there) != null;
    }

    private InteractionResult pour(ItemStack teapot, Level level, BlockPos pos, Vec3 aimed, @Nullable Player player) {
        FluidStack held = contents(teapot);
        if (held.getAmount() < CUP) {
            if (player != null && !level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nookcask.teapot.empty"));
            }
            return InteractionResult.CONSUME;
        }
        int place = nearestEmpty(level, pos, aimed);
        if (place < 0) {
            if (player != null && !level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nookcask.teapot.all_full"));
            }
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Fluid fluid = held.getFluid();
        if (!BottledDrinkItem.pourInto(level, pos, place, fluid)) {
            return InteractionResult.CONSUME;
        }
        held.shrink(CUP);
        setContents(teapot, held);
        level.playSound(null, pos, DrinkSounds.POUR.get(), SoundSource.PLAYERS, 0.6F, 1.05F + level.getRandom().nextFloat() * 0.1F);
        level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
        return InteractionResult.SUCCESS;
    }

    /**
     * The empty vessel at {@code pos} nearest {@code aimed}, among tableware alone or mixed with other small things, or -1 if every one there
     * holds something.
     */
    static int nearestEmpty(Level level, BlockPos pos, Vec3 aimed) {
        SmallThingsBlockEntity mixed = level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set ? set : null;
        double[][] spots = mixed != null ? mixed.spots() : TablewareBlock.spots(level.getBlockState(pos));
        double ax = (aimed.x - pos.getX()) * 16;
        double az = (aimed.z - pos.getZ()) * 16;
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int place = 0; place < spots.length; place++) {
            if (mixed != null && !SmallThings.VESSEL.is(mixed.thing(place)) || TablewareBlock.liquid(level, pos, place) != null) {
                continue;
            }
            double distance = (spots[place][0] - ax) * (spots[place][0] - ax) + (spots[place][1] - az) * (spots[place][1] - az);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = place;
            }
        }
        return best;
    }

    /**
     * In the inventory, right-clicked with a bottle or bucket of a drink on the cursor, the teapot takes it in and the empty
     * comes back to the cursor (one at a time from a stack of bottles, as a bottle is poured).
     */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player,
            SlotAccess carried) {
        if (action != ClickAction.SECONDARY || other.isEmpty() || !slot.allowModification(player)) {
            return false;
        }
        Pouring.Full full = Pouring.full(other);
        if (full == null) {
            return false;
        }
        if (!pourIn(self, full.fluid(), full.amount())) {
            return true; // a drink it will not take, or no room: nothing moves, nor are the two swapped
        }
        ItemStack empty = full.left(other);
        if (other.getCount() == 1) {
            carried.set(empty);
        } else {
            other.shrink(1);
            ShownSlotsBlockEntity.stow(player, empty);
        }
        player.playSound(full.sound(), 0.6F, 1.0F);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !contents(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * contents(stack).getAmount() / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        Fluid fluid = contents(stack).getFluid();
        return fluid == Fluids.WATER ? 0x3F76E4 : TablewareDrinks.color(fluid) & 0xFFFFFF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        builder.accept(reads(contents(stack)).copy().withStyle(ChatFormatting.GRAY));
    }
}
