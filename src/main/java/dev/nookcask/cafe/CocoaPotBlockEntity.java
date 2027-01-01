package dev.nookcask.cafe;

import org.jspecify.annotations.Nullable;

import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.Tags;

/**
 * The Cocoa Pot: a copper chocolate pot over heat, its wooden whisk's handle out through the lid. Milk poured in (a milk
 * bucket, a pipe - any mod's milk in {@code #c:milk}), Cocoa Powder and sugar: the whisk works one of each into
 * {@link CupStand#CUP} mB of the milk, frothing it into as much hot cocoa, while there is heat under the pot (as under
 * Nookworks' Iron Pot). A cup set under its tap ({@link CupStand}) is poured full as soon as there is cocoa for it;
 * pipes, bottles and a teapot draw it too.
 */
public class CocoaPotBlockEntity extends DrinkMachineBlockEntity implements HeatUser {
    public static final int COCOA = 0;
    public static final int SUGAR = 1;
    public static final int CUP = 2;
    public static final int MILK = 1_000;
    public static final int TANK = 1_000;
    /** Ticks a cup takes to whisk on the heat. */
    public static final int WHISK = 100;

    private final Tank milk;
    private final Tank cocoa;
    private final CupStand cup;
    private int progress;
    private boolean ran;

    public CocoaPotBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkCafe.COCOA_POT_ENTITY.get(), pos, state, 3, 0, 0);
        this.milk = this.tank("milk", MILK, CocoaPotBlockEntity::milk, true);
        this.cocoa = this.tank("cocoa", TANK, fluid -> fluid == cocoaFluid(), false);
        this.cup = this.cupStand(CUP);
    }

    /** Whether {@code fluid} is milk: NeoForge's (the milk bucket's), or any mod's in {@code #c:milk}. */
    public static boolean milk(Fluid fluid) {
        return fluid.defaultFluidState().is(Tags.Fluids.MILK);
    }

    private static Fluid cocoaFluid() {
        return DrinkLiquids.fluid(Liquid.HOT_COCOA);
    }

    /** Ticks a cup is whisked, by Nookworks' work time setting as every machine's. */
    private static int whiskTicks() {
        return MachineTuning.time(WHISK);
    }

    private boolean ready() {
        return !this.items.get(COCOA).isEmpty() && !this.items.get(SUGAR).isEmpty() && this.milk.amount() >= CupStand.CUP
                && this.cocoa.room(cocoaFluid()) >= CupStand.CUP;
    }

    @Override
    public boolean wantsHeat() {
        return this.ready() && this.redstoneAllows();
    }

    private boolean heated() {
        return this.level != null && Heat.under(this.level, this.worldPosition);
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        this.ran = false;
        this.cup.pourFrom(level, pos, this.cocoa);
        if (!this.wantsHeat() || !Heat.under(level, pos)) {
            return;
        }
        this.ran = true;
        if (++this.progress < whiskTicks()) {
            if (this.progress % 20 == 0) {
                this.setChanged();
            }
            return;
        }
        this.progress = 0;
        this.items.get(COCOA).shrink(1);
        this.items.get(SUGAR).shrink(1);
        Tanks.set(this.milk.handler(), this.milk.fluid(), this.milk.amount() - CupStand.CUP);
        Tanks.set(this.cocoa.handler(), cocoaFluid(), this.cocoa.amount() + CupStand.CUP);
        this.setChanged();
    }

    @Override
    protected boolean working() {
        return this.ran;
    }

    @Override
    protected boolean stopsOnRedstone() {
        return true;
    }

    /** It serves by its tap: pipes draw its cocoa, it pushes none out. */
    @Override
    protected boolean pushesOut(Direction side) {
        return false;
    }

    @Override
    protected MachineStatus statusKind() {
        if (this.milk.amount() < CupStand.CUP || this.items.get(COCOA).isEmpty() || this.items.get(SUGAR).isEmpty()) {
            return MachineStatus.IDLE;
        }
        if (this.heldByRedstone()) {
            return MachineStatus.REDSTONE;
        }
        if (this.cocoa.room(cocoaFluid()) < CupStand.CUP) {
            return MachineStatus.FULL;
        }
        return this.ran ? MachineStatus.RUNNING : MachineStatus.NO_FUEL;
    }

    /** On the client: how far the whisk has been twirled, and when it was last drawn (not saved). */
    private float whiskPhase;
    private double whiskDrawn = -1;

    /**
     * On the client, each frame: the whisk's turn in degrees at {@code now} (game ticks), twirled to and fro - as a
     * chocolate mill's handle is rubbed between the palms - while it works, and left where it was when it stops.
     */
    public float whisk(double now, boolean running) {
        float dt = this.whiskDrawn < 0 ? 0 : (float) Math.clamp(now - this.whiskDrawn, 0, 5);
        this.whiskDrawn = now;
        if (running) {
            this.whiskPhase += dt * 0.55F;
        }
        return (float) Math.sin(this.whiskPhase) * 120.0F;
    }

    @Override
    public DrinkLayout layout() {
        return DrinkLayout.COCOA_POT;
    }

    @Override
    public int done() {
        return this.progress;
    }

    @Override
    public int all() {
        return whiskTicks();
    }

    @Override
    public boolean fire() {
        return this.heated();
    }

    @Override
    public Component status() {
        // as every machine that pours: the cup in it, then what it has to serve, then its work, then what it wants
        Component cup = this.cup.said();
        if (cup != null) {
            return cup;
        }
        if (this.cocoa.amount() >= CupStand.CUP) {
            return Component.translatable("nookcask.cocoa_pot.has_cocoa", Decimals.grouped(this.cocoa.amount()));
        }
        if (this.milk.amount() < CupStand.CUP) {
            return Component.translatable("nookcask.cocoa_pot.no_milk");
        }
        if (this.items.get(COCOA).isEmpty()) {
            return Component.translatable("nookcask.cocoa_pot.no_cocoa");
        }
        if (this.items.get(SUGAR).isEmpty()) {
            return Component.translatable("nookcask.cocoa_pot.no_sugar");
        }
        if (this.cocoa.room(cocoaFluid()) < CupStand.CUP) {
            return Component.translatable("nookcask.machine.tank_full");
        }
        if (!this.heated()) {
            return Component.translatable("nookcask.machine.no_heat");
        }
        return Component.translatable("nookcask.cocoa_pot.working", Math.min(99, MachineTuning.percent(this.progress, whiskTicks())));
    }

    /** Beans, roasted or not, go to the Coffee Roaster and the Hand Quern first: a player might well try them here. */
    @Override
    public @Nullable Component refuses(ItemStack stack) {
        return stack.is(Items.COCOA_BEANS) || stack.is(DrinkCafe.ROASTED_COCOA_BEANS.get())
                ? Component.translatable("nookcask.cocoa_pot.beans") : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == CUP ? this.takesCup(slot, stack) : slot == COCOA ? stack.is(DrinkCafe.COCOA_POWDER.get()) : slot == SUGAR && stack.is(Items.SUGAR);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {COCOA, SUGAR, CUP};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return this.cupDone(slot);
    }

    @Override
    public int[] takeOrder() {
        return new int[] {CUP, SUGAR, COCOA};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
    }
}
