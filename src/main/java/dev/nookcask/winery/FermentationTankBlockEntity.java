package dev.nookcask.winery;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.ProcessMachineBlockEntity;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/**
 * The Fermentation Tank: a tall steel tank on legs, an airlock bubbling on its crown while it works. Must, juice or wort
 * poured in ferments into wine, beer or wash ({@code nookcask:fermenting}), no heat and no power - only time. It works
 * its whole charge at once, as a real fermenter does: a quarter bucket in a recipe's time, a full tank in four times
 * that, so a full tank makes the most in a day (the Tec session's review, 2026-12-08: one batch at a time made the tank's
 * size buy nothing). Red must leaves its skins behind as pomace, which settle in the tank and are taken out at its foot
 * (below, or by hand) to be pressed for the last of their wine. Liquids come in at the top or sides, and the finished
 * drink is let out into a pipe, a tank, a barrel or a bucket - never back up a line that feeds it, so never at the upper
 * half, where the feed comes in. A glass set under the tap in its front is poured of the drink as soon as there is one
 * ({@link CupStand}; the user, 2026-12-21: 「蛇口の下にグラスを置いたら直接ワインを注げる」), and its sight glass and dial
 * show how much it holds, of what colour (client/MachineClient).
 */
public class FermentationTankBlockEntity extends ProcessMachineBlockEntity {
    public static final int CAPACITY = 4_000;
    public static final int POMACE = 0;
    public static final int CUP = 1;

    private final CupStand cup;

    public FermentationTankBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkMachines.FERMENTATION_TANK_ENTITY.get(), pos, state, 2, DrinkRecipes.FERMENTING, CAPACITY, CAPACITY);
        this.cup = this.cupStand(CUP);
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.cup.pourFrom(level, pos, this.out);
        super.work(level, pos, state);
    }

    @Override
    protected boolean wholeCharge() {
        return true;
    }

    @Override
    protected int byproductSlot() {
        return POMACE;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.FERMENTATION_TANK;
    }

    @Override
    public Component status() {
        Component cup = this.cup.isEmpty() ? null : this.cup.waits() && this.undrinkable() != null ? this.undrinkable() : this.cup.said();
        return cup != null ? cup : this.statusFor("fermentation_tank", false, Component.empty());
    }

    /** Wash is for the still. */
    @Override
    public @Nullable Component undrinkable() {
        Fluid made = this.out.fluid();
        return !TablewareDrinks.servable(made) && DrinkRecipes.of(DrinkRecipes.DISTILLING, made) != null
                ? Component.translatable("nookcask.fermentation_tank.distil", Tanks.held(this.out.handler()).getHoverName()) : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return this.takesCup(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {POMACE, CUP};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == POMACE || this.cupDone(slot);
    }

    @Override
    public int[] takeOrder() {
        return new int[] {CUP, POMACE};
    }
}
