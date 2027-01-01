package dev.nookcask.winery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Pressing;
import dev.nookcask.registry.DrinkMachines;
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
 * The Crusher-Destemmer: bunches of red grapes tipped into its hopper are stripped off their stems and split by its
 * rollers as its handle goes round, and run down into its trough as must - juice, skins and seeds together, which is what
 * red wine is fermented from ({@code nookcask:crushing}). White grapes are not crushed: they go whole into the Basket
 * Press, as a winery presses them before they can take colour from their skins. The must runs out of the trough into a
 * pipe, a tank, or a bucket.
 */
public class CrusherDestemmerBlockEntity extends CrankedMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int CAPACITY = 4_000;

    private final Tank must;
    private int turns;

    public CrusherDestemmerBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.CRUSHER_DESTEMMER_ENTITY.get(), pos, state, 1);
        this.must = this.tank("must", CAPACITY, fluid -> true, false);
    }

    private @Nullable Pressing recipe() {
        return DrinkRecipes.of(DrinkRecipes.CRUSHING, this.items.get(INPUT));
    }

    @Override
    protected boolean ready() {
        Pressing recipe = this.recipe();
        return recipe != null && this.must.room(recipe.fluid()) >= recipe.amount();
    }

    @Override
    protected @Nullable MachineStatus stalled() {
        Pressing recipe = this.recipe();
        return recipe != null && this.must.room(recipe.fluid()) < recipe.amount() ? MachineStatus.TANK_FULL : null;
    }

    @Override
    protected void turned(ServerLevel level) {
        Pressing recipe = this.recipe();
        ItemStack grapes = this.items.get(INPUT);
        if (!this.sameAsBefore(grapes)) {
            this.turns = 0;
        }
        BlockPos pos = this.worldPosition;
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, grapes.getItem()), pos.getX() + 0.5, pos.getY() + 0.9,
                pos.getZ() + 0.5, 3, 0.15, 0.02, 0.15, 0.04);
        if (++this.turns >= recipe.turns()) {
            this.turns = 0;
            grapes.shrink(1);
            Tanks.set(this.must.handler(), recipe.fluid(), this.must.amount() + recipe.amount());
        }
    }

    @Override
    protected SoundEvent turnSound() {
        return DrinkSounds.CRUSHER_TURN.get();
    }

    @Override
    protected int[] shownSlots() {
        return new int[] {INPUT};
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.CRUSHER_DESTEMMER;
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
    public Component status() {
        ItemStack grapes = this.items.get(INPUT);
        Pressing recipe = this.recipe();
        if (recipe == null) {
            Component ready = this.readyIn(this.must);
            return ready != null ? ready : Component.translatable("nookcask.crusher_destemmer.idle");
        }
        if (this.must.room(recipe.fluid()) < recipe.amount()) {
            return noRoom(this.must, recipe.fluid());
        }
        return this.turns(grapes.getHoverName(), grapes.getCount(), this.turns, recipe.turns());
    }

    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(DrinkTags.WHITE_GRAPES) && DrinkRecipes.of(DrinkRecipes.CRUSHING, stack) == null
                ? Component.translatable("nookcask.crusher_destemmer.white") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && DrinkRecipes.of(DrinkRecipes.CRUSHING, stack) != null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {INPUT};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int[] takeOrder() {
        return new int[] {INPUT};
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
