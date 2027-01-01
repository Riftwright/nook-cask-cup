package dev.nookcask.winery;

import java.util.Map;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Process;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.OneTank;
import dev.nookworks.fluid.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The Oak Cask: a barrel of oak staves lying on its cradle, a bung on top and a tap at its head. New make put in it
 * matures as a whole ({@code nookcask:aging}): after its time in the wood - three days of the world for a cask of new make -
 * it is whisky, coloured and softened by the oak. Spirit added to a cask already maturing is blended in: the cask's age
 * goes back by as much as the new spirit is of the whole. Pipes draw only what has matured; a bucket or a glass bottle
 * draws what is in, matured or not. It holds four buckets, all matured together (a real cask holds far more than a
 * bucket, and a bucket a day made whisky a worse deal than vodka: the Tec session's review, 2026-12-08). Broken, it keeps
 * what it holds and how long it has matured in its item; a comparator reads how far it has gone, 15 once it is done.
 */
public class OakCaskBlockEntity extends DrinkMachineBlockEntity {
    public static final int CAPACITY = 4_000;

    private final Tank spirit;
    /** Ticks the spirit in it has matured; the amount it held when last looked at. */
    private int age;
    private int last;

    public OakCaskBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.OAK_CASK_ENTITY.get(), pos, state, 0, 0, 0);
        OneTank handler = new OneTank(CAPACITY) {
            @Override
            public boolean isValid(int index, FluidResource resource) {
                Fluid held = OakCaskBlockEntity.this.held();
                return held == null ? DrinkRecipes.of(DrinkRecipes.AGING, resource.getFluid()) != null : resource.getFluid() == held;
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return OakCaskBlockEntity.this.maturing() ? 0 : super.extract(index, resource, amount, transaction);
            }

            @Override
            protected void onContentsChanged(int index, FluidStack previous) {
                OakCaskBlockEntity.this.tankChanged();
            }
        };
        this.spirit = this.tank("spirit", handler, true);
    }

    private @Nullable Fluid held() {
        return this.spirit == null || this.spirit.amount() == 0 ? null : this.spirit.fluid();
    }

    @Override
    public boolean takesWhenEmpty(Fluid fluid) {
        return DrinkRecipes.of(DrinkRecipes.AGING, fluid) != null;
    }

    private @Nullable Process recipe() {
        return DrinkRecipes.of(DrinkRecipes.AGING, this.held());
    }

    /** Whether what it holds is still maturing (it has an aging of its own). */
    public boolean maturing() {
        return this.recipe() != null;
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        int amount = this.spirit.amount();
        if (amount == 0) {
            this.age = 0;
        } else if (amount > this.last && this.last > 0) {
            this.age = (int) ((long) this.age * this.last / amount); // blended: the new spirit's share has not aged
        }
        this.last = amount;
        Process recipe = this.recipe();
        if (recipe == null) {
            return;
        }
        if (++this.age >= recipe.ticks()) {
            this.age = 0;
            int made = inCups(Math.min(CAPACITY, amount + amount / recipe.in() * (recipe.out() - recipe.in())), amount);
            Tanks.set(this.spirit.handler(), recipe.fluid(), made);
            this.last = made;
            this.setChanged();
        } else if (this.age % 100 == 0) {
            this.setChanged();
        }
    }

    /**
     * What has matured, in whole cups: what is short of one goes to the angels too, so that no scum of whisky no bottle can
     * draw is left to keep new make out - but a cask that had a cup in it gives one. Their share proper, a cup of every two
     * buckets, they have of whole ones alone: reckoned of any amount and then in cups, it was half of two cups (a review,
     * 2026-12-26).
     */
    private static int inCups(int made, int from) {
        return from < Bottles.AMOUNT ? made : Math.max(Bottles.AMOUNT, made / Bottles.AMOUNT * Bottles.AMOUNT);
    }

    @Override
    protected boolean working() {
        return false; // no lamp: a cask sits still
    }

    /** What its item kept goes back in whatever it is - new make, or whisky, which no aging takes in. */
    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (this.spirit.amount() == 0 && !fluid.isEmpty()) {
            Tanks.set(this.spirit.handler(), fluid.getFluid(), Math.min(CAPACITY, fluid.getAmount()));
            this.last = this.spirit.amount();
        }
    }

    @Override
    protected void keep(BiConsumer<String, Integer> kept) {
        kept.accept("age", this.age);
    }

    @Override
    protected void restoreKept(Map<String, Integer> kept) {
        this.age = kept.getOrDefault("age", 0);
        this.last = this.spirit.amount();
    }

    /** Nothing in: 0; maturing: 1 to 14 as it goes; matured: 15. */
    @Override
    public int signal() {
        if (this.spirit.amount() == 0) {
            return 0;
        }
        Process recipe = this.recipe();
        return recipe == null ? 15 : 1 + (int) Math.min(13, (long) this.age * 14 / recipe.ticks());
    }

    /** Pipes take what has matured from its sides and below; nothing is pushed out of a cask. */
    @Override
    protected boolean pushesOut(Direction side) {
        return false;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.OAK_CASK;
    }

    @Override
    public int done() {
        return this.recipe() == null ? 0 : this.age;
    }

    @Override
    public int all() {
        Process recipe = this.recipe();
        return recipe == null ? 0 : recipe.ticks();
    }

    /** Nothing stops a cask. */
    @Override
    public boolean hasRedstoneMode() {
        return false;
    }

    @Override
    public Component status() {
        Process recipe = this.recipe();
        if (this.spirit.amount() == 0) {
            return Component.translatable("nookcask.oak_cask.idle");
        }
        FluidStack held = Tanks.held(this.spirit.handler());
        if (recipe == null) {
            Component ready = this.readyIn(this.spirit);
            return ready != null ? ready : Component.translatable("nookcask.oak_cask.ready", held.getHoverName(), Decimals.grouped(held.getAmount()));
        }
        int left = Math.max(1, (recipe.ticks() - this.age + 1_199) / 1_200);
        return Component.translatable("nookcask.oak_cask.maturing", held.getHoverName(), Math.min(99, this.age * 100 / recipe.ticks()), left);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[0];
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int[] takeOrder() {
        return new int[0];
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("age", this.age);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.age = input.getIntOr("age", 0);
        this.last = this.spirit.amount();
    }
}
