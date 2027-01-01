package dev.nookcask.winery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Pressing;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkSounds;
import dev.nookcask.registry.DrinkTags;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Basket Press: a slatted oak basket on a tray, a screw down through its middle with a bar across the top. Turned,
 * it presses what is in the basket ({@code nookcask:pressing}): white grapes whole into grape juice, as a white wine is
 * made, and the skins of a fermented red into the last of its wine. The pressed cake left behind (pomace) is taken out
 * below or by hand; the juice and wine run out of the tray's lip into a pipe, a tank or a bucket.
 */
public class BasketPressBlockEntity extends CrankedMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int LEFTOVER = 1;
    public static final int CAPACITY = 4_000;

    private final Tank juice;
    private int turns;

    public BasketPressBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.BASKET_PRESS_ENTITY.get(), pos, state, 2);
        this.juice = this.tank("juice", CAPACITY, fluid -> true, false);
    }

    private @Nullable Pressing recipe() {
        return DrinkRecipes.of(DrinkRecipes.PRESSING, this.items.get(INPUT));
    }

    @Override
    protected boolean ready() {
        Pressing recipe = this.recipe();
        return recipe != null && this.juice.room(recipe.fluid()) >= recipe.amount()
                && recipe.leftover().map(left -> this.fits(LEFTOVER, new ItemStack(left))).orElse(true);
    }

    @Override
    protected @Nullable MachineStatus stalled() {
        Pressing recipe = this.recipe();
        if (recipe == null) {
            return null;
        }
        return this.juice.room(recipe.fluid()) < recipe.amount() ? MachineStatus.TANK_FULL : this.ready() ? null : MachineStatus.OUTPUT_BLOCKED;
    }

    @Override
    protected void turned(ServerLevel level) {
        Pressing recipe = this.recipe();
        ItemStack pressed = this.items.get(INPUT);
        if (!this.sameAsBefore(pressed)) {
            this.turns = 0;
        }
        BlockPos pos = this.worldPosition;
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, pressed.getItem()), pos.getX() + 0.5, pos.getY() + 0.35,
                pos.getZ() + 0.5, 2, 0.25, 0.02, 0.25, 0.02);
        if (recipe.amount() > 0) {
            DrinkParticles.drip(level, pos, recipe.fluid(), 3, 6.6, 5, 4.5); // down the basket's four sides, into the tray
        }
        if (++this.turns >= recipe.turns()) {
            this.turns = 0;
            pressed.shrink(1);
            if (recipe.amount() > 0) {
                Tanks.set(this.juice.handler(), recipe.fluid(), this.juice.amount() + recipe.amount());
            }
            if (recipe.leftover().isPresent() && level.getRandom().nextFloat() < recipe.chance()) {
                this.insert(LEFTOVER, new ItemStack(recipe.leftover().get()));
            }
        }
    }

    @Override
    protected SoundEvent turnSound() {
        return DrinkSounds.BASKET_PRESS_TURN.get();
    }

    @Override
    protected int[] shownSlots() {
        return new int[] {INPUT};
    }

    /** How far down its plate is on the fruit in it, in sixteenths of the turns that press one out. */
    @Override
    protected int look() {
        int all = this.all();
        return all == 0 ? 0 : this.turns * 16 / all;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.BASKET_PRESS;
    }

    @Override
    public int done() {
        return this.turns;
    }

    @Override
    public int all() {
        Pressing recipe = this.recipe();
        return recipe == null ? 0 : recipe.turns();
    }

    @Override
    protected String handle() {
        return "nookcask.machine.turn_top";
    }

    @Override
    public Component status() {
        Pressing recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyIn(this.juice) != null ? this.readyIn(this.juice) : this.readyAt(LEFTOVER);
            return ready != null ? ready : Component.translatable("nookcask.basket_press.idle");
        }
        if (this.juice.room(recipe.fluid()) < recipe.amount()) {
            return noRoom(this.juice, recipe.fluid());
        }
        if (!this.ready()) {
            return Component.translatable("nookcask.machine.output_full");
        }
        ItemStack in = this.items.get(INPUT);
        return this.turns(in.getHoverName(), in.getCount(), this.turns, recipe.turns());
    }

    /** Red grapes are pressed as the marc of a wine made of them, not whole. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkTags.RED_GRAPES) && DrinkRecipes.of(DrinkRecipes.PRESSING, stack) == null
                ? Component.translatable("nookcask.basket_press.crush_first") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && DrinkRecipes.of(DrinkRecipes.PRESSING, stack) != null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[] {LEFTOVER} : new int[] {INPUT, LEFTOVER};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == LEFTOVER;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {LEFTOVER, INPUT};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("turns", this.turns);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.turns = input.getIntOr("turns", 0);
    }
}
