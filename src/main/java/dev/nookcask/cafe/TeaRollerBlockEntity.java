package dev.nookcask.cafe;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Turning;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkSounds;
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
 * The Tea Roller: a tea maker's rolling table, its handle carrying a weighted drum round and round over the withered leaves
 * on a ribbed brass plate, bruising and twisting them so their juice comes out and the air can turn it
 * ({@code nookcask:rolling}; an entry's {@code ticks} are the turns one leaf takes). The step that makes tea tea (the user,
 * 2026-12-20: 「その飲み物をその飲み物たらしめている工程は省略してほしくない」): withered on a Thin Rope, rolled here,
 * oxidized on a {@link TeaTrayBlock}, and fired in a furnace. A Nookworks Motor or Drive Wheel beside it turns it too.
 */
public class TeaRollerBlockEntity extends CrankedMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;

    /** Turns the leaf under the drum has had. */
    private int turns;

    public TeaRollerBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.TEA_ROLLER_ENTITY.get(), pos, state, 2);
    }

    private @Nullable Turning recipe() {
        return DrinkRecipes.of(DrinkRecipes.ROLLING, this.items.get(INPUT));
    }

    @Override
    protected boolean ready() {
        Turning recipe = this.recipe();
        return recipe != null && this.fits(OUTPUT, recipe.output());
    }

    @Override
    protected @Nullable MachineStatus stalled() {
        Turning recipe = this.recipe();
        if (recipe == null) {
            return null;
        }
        return this.fits(OUTPUT, recipe.output()) ? null : MachineStatus.OUTPUT_BLOCKED;
    }

    @Override
    protected void turned(ServerLevel level) {
        Turning recipe = this.recipe();
        if (!this.sameAsBefore(this.items.get(INPUT))) {
            this.turns = 0;
        }
        BlockPos pos = this.worldPosition;
        // a bruised scrap of leaf from under the drum
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.items.get(INPUT).getItem()), pos.getX() + 0.5, pos.getY() + 0.65,
                pos.getZ() + 0.5, 1, 0.2, 0.02, 0.2, 0.01);
        if (++this.turns >= recipe.turns()) {
            this.turns = 0;
            this.items.get(INPUT).shrink(1);
            this.insert(OUTPUT, recipe.output());
        }
    }

    @Override
    protected SoundEvent turnSound() {
        return DrinkSounds.TEA_ROLLER_TURN.get();
    }

    @Override
    protected float turnVolume() {
        return 1.0F; // set soft in the table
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
        return DrinkLayout.TEA_ROLLER;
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
    public Component status() {
        Turning recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyAt(OUTPUT);
            return ready != null ? ready : Component.translatable("nookcask.tea_roller.idle");
        }
        if (!this.fits(OUTPUT, recipe.output())) {
            return Component.translatable("nookcask.machine.output_full");
        }
        ItemStack in = this.items.get(INPUT);
        return this.turns(in.getHoverName(), in.getCount(), this.turns, recipe.turns());
    }

    /** Fresh leaves are too stiff to roll: they are withered first. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkCafe.TEA_LEAVES) ? Component.translatable("nookcask.tea.wither_first")
                : stack.is(DrinkCafe.ROLLED_TEA_LEAVES.get()) ? Component.translatable("nookcask.tea.oxidize_next") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && DrinkRecipes.of(DrinkRecipes.ROLLING, stack) != null;
    }

    /** Leaves go in at the top and sides; the rolled ones are drawn from any side but the top. */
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
