package dev.nookcask.cafe;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Turning;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Coffee Roaster: a hand-cranked drum roaster, as a coffee house roasted its own before roasting became a works'
 * job. Green coffee beans (or cocoa beans) tipped into its hopper tumble in the iron drum over the heat under it as
 * the crank goes round, and come out roasted ({@code nookcask:roasting}; there an entry's {@code ticks} are the turns
 * of the crank one bean takes). Heat under it as under Nookworks' Iron Pot (a furnace, a stove, a campfire...); a
 * Nookworks Motor or Drive Wheel beside it turns it too. The roasted beans go to Nookworks' Hand Quern to be ground.
 */
public class CoffeeRoasterBlockEntity extends CrankedMachineBlockEntity implements HeatUser {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;

    /** Turns of the crank the bean in the drum has had. */
    private int turns;

    public CoffeeRoasterBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.COFFEE_ROASTER_ENTITY.get(), pos, state, 2);
    }

    private @Nullable Turning recipe() {
        return DrinkRecipes.of(DrinkRecipes.ROASTING, this.items.get(INPUT));
    }

    private boolean heated() {
        return this.level != null && Heat.under(this.level, this.worldPosition);
    }

    /** Beans to roast and room for them, whether or not anyone turns it yet: the drum is hot when the crank is taken. */
    @Override
    public boolean wantsHeat() {
        Turning recipe = this.recipe();
        return recipe != null && this.fits(OUTPUT, recipe.output());
    }

    @Override
    protected boolean ready() {
        return this.wantsHeat() && this.heated();
    }

    @Override
    protected @Nullable MachineStatus stalled() {
        Turning recipe = this.recipe();
        if (recipe == null) {
            return null;
        }
        return !this.fits(OUTPUT, recipe.output()) ? MachineStatus.OUTPUT_BLOCKED : this.heated() ? null : MachineStatus.NO_FUEL;
    }

    @Override
    protected void turned(ServerLevel level) {
        Turning recipe = this.recipe();
        if (!this.sameAsBefore(this.items.get(INPUT))) {
            this.turns = 0;
        }
        BlockPos pos = this.worldPosition;
        // a whiff of the roast from under the hood
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5, 1, 0.25, 0.05, 0.25, 0.005);
        if (++this.turns >= recipe.turns()) {
            this.turns = 0;
            this.items.get(INPUT).shrink(1);
            this.insert(OUTPUT, recipe.output());
        }
    }

    @Override
    protected SoundEvent turnSound() {
        return DrinkSounds.ROASTER_TURN.get();
    }

    /** The drum's own sound, heard by the user at the call's full volume with the table's 0.2 (2026-12-08). */
    @Override
    protected float turnVolume() {
        return 1.0F;
    }

    @Override
    protected int[] shownSlots() {
        return new int[] {INPUT, OUTPUT};
    }

    /** A signal stops no hand or Motor, and it lets nothing out by itself that one could hold. */
    @Override
    public boolean hasRedstoneMode() {
        return false;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.COFFEE_ROASTER;
    }

    @Override
    public int done() {
        return this.turns;
    }

    @Override
    public int all() {
        Turning recipe = this.recipe();
        return recipe == null ? 0 : recipe.turns();
    }

    @Override
    public boolean fire() {
        return this.heated();
    }

    @Override
    public Component status() {
        Turning recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyAt(OUTPUT);
            return ready != null ? ready : Component.translatable("nookcask.coffee_roaster.idle");
        }
        if (!this.fits(OUTPUT, recipe.output())) {
            return Component.translatable("nookcask.machine.output_full");
        }
        if (!this.heated()) {
            return Component.translatable("nookcask.machine.no_heat");
        }
        ItemStack in = this.items.get(INPUT);
        return this.turns(in.getHoverName(), in.getCount(), this.turns, recipe.turns());
    }

    /** Fresh cherries and beans already roasted are not for the drum: a player might well try them. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        if (stack.is(DrinkCafe.COFFEE_CHERRIES)) {
            return Component.translatable("nookcask.coffee_roaster.cherries");
        }
        if (stack.is(DrinkCafe.ROASTED_COFFEE_BEANS.get()) || stack.is(DrinkCafe.ROASTED_COCOA_BEANS.get())) {
            return Component.translatable("nookcask.coffee_roaster.roasted");
        }
        return null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && DrinkRecipes.of(DrinkRecipes.ROASTING, stack) != null;
    }

    /** Beans go in at the top and sides; the roasted ones are drawn from any side but the top (it stands on its heat). */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.UP ? new int[] {INPUT} : new int[] {INPUT, OUTPUT};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {OUTPUT, INPUT};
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
