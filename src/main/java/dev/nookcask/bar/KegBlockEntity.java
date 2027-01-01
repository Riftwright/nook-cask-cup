package dev.nookcask.bar;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkBar;
import dev.nookworks.Decimals;
import dev.nookworks.carry.CarryAware;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * What a {@link KegBlock} holds: one drink (or water), up to {@link #CAPACITY}, reached by pipes, buckets and bottles
 * from any side and drawn by a Beer Tap above. Taken away, it keeps what is in it in its item (Nookworks' fluid
 * contents), one to a stack while it does, as Nookworks' Copper Tank does. Only the server knows what is in it.
 */
public class KegBlockEntity extends BlockEntity implements CarryAware {
    /** Eight buckets. */
    public static final int CAPACITY = 8_000;

    private final FluidStacksResourceHandler tank = Tanks.tank(CAPACITY, KegBlockEntity::holds, true, true, this::setChanged);

    public KegBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.KEG_ENTITY.get(), pos, state);
    }

    /** Loaded, it shows the ports of the pipes joined to it (Nookworks' PipePorts). */
    @Override
    public void onLoad() {
        super.onLoad();
        dev.nookworks.fluid.PipePorts.showOnLoad(this);
    }

    /** What a keg holds: a drink that may be poured into a glass, or water. */
    public static boolean holds(Fluid fluid) {
        return TablewareDrinks.servable(fluid);
    }

    public FluidStacksResourceHandler tank() {
        return this.tank;
    }

    /** What a carried one says of itself, shown as an item: what is in it, as a click on it reads. */
    @Override
    public void summary(Consumer<Component> lines) {
        if (this.amount() > 0) {
            lines.accept(this.reads());
        }
    }

    /** What is in it, in Nookworks' own words for a tank, as its Copper Tank reads. */
    Component reads() {
        return this.amount() > 0 ? Component.translatable("nookworks.copper_tank.holds", this.liquid().getDescription(), Decimals.grouped(this.amount()),
                Decimals.grouped(CAPACITY))
                : Component.translatable("nookworks.copper_tank.empty", Decimals.grouped(CAPACITY));
    }

    /** The liquid in it, or empty. */
    public Fluid liquid() {
        return this.tank.getAmountAsInt(0) > 0 ? this.tank.getResource(0).getFluid() : Fluids.EMPTY;
    }

    public int amount() {
        return this.tank.getAmountAsInt(0);
    }

    /** As a comparator reads it: 0 empty, 1 to 15 by how full. */
    public int signal() {
        int amount = this.amount();
        return amount <= 0 ? 0 : 1 + (int) ((long) amount * 14 / CAPACITY);
    }

    /** Taken away full, it is set down full again (r27's rule for the Kitchen Tap, Nookworks). */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Tanks.forgetStackLimit(components);
        FluidStack kept = components.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY).copy();
        if (!kept.isEmpty()) {
            Tanks.restore(this.tank, kept);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.amount() > 0) {
            components.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(Tanks.held(this.tank)));
            Tanks.oneToAStack(components);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("tank");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("tank"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        Tanks.set(this.tank, Fluids.EMPTY, 0); // (saved without one, or the tank taken out by a command)
        input.child("tank").ifPresent(this.tank::deserialize);
    }

    /** The liquid a keg's item holds, or null. */
    public static @Nullable FluidStack held(net.minecraft.world.item.ItemStack stack) {
        SimpleFluidContent kept = stack.get(ModDataComponents.FLUID_CONTENTS.get());
        return kept == null || kept.isEmpty() ? null : kept.copy();
    }
}
