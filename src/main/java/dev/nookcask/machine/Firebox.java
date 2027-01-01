package dev.nookcask.machine;

import java.util.Optional;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams;

/**
 * A machine's own fire - the Samovar's, the Malt Kiln's - fed from one of its slots: any of a furnace's fuels, by hand, a hopper or a
 * pipe. It burns a piece through as a furnace does, and lights the next only while the machine wants it.
 */
public final class Firebox {
    private final DrinkMachineBlockEntity machine;
    private final int slot;
    /** Ticks of fire left in the piece burning. */
    private int burn;

    public Firebox(DrinkMachineBlockEntity machine, int slot) {
        this.machine = machine;
        this.slot = slot;
    }

    public boolean burns() {
        return this.burn > 0;
    }

    /** Whether there is a piece to light. */
    public boolean laid() {
        return fuel(this.machine.getItem(this.slot));
    }

    /** A tick of it; once it is out, the next piece is lit if a fire is {@code wanted}. */
    public void tick(ServerLevel level, boolean wanted) {
        if (this.burn > 0 && --this.burn % 20 == 0) {
            this.machine.setChanged();
        }
        if (this.burn <= 0 && wanted) {
            this.light(level);
        }
    }

    private void light(ServerLevel level) {
        ItemStack fuel = this.machine.getItem(this.slot);
        int time = this.burnTime(level, fuel);
        if (time <= 0) {
            return;
        }
        ItemStackTemplate remainder = fuel.getCraftingRemainder();
        fuel.shrink(1);
        if (fuel.isEmpty()) {
            this.machine.setItem(this.slot, remainder != null ? remainder.create() : ItemStack.EMPTY);
        } else if (remainder != null) {
            Vec3 at = Vec3.atCenterOf(this.machine.getBlockPos());
            Containers.dropItemStack(level, at.x, at.y + 0.5, at.z, remainder.create());
        }
        this.burn = time;
        this.machine.setChanged();
    }

    /** Ticks {@code stack} burns for, as in a furnace (its cooking_fuel, reckoned as a furnace reckons it). */
    private int burnTime(ServerLevel level, ItemStack stack) {
        if (!fuel(stack)) {
            return 0;
        }
        LootContext context = new LootContext.Builder(new LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, this.machine.getBlockState())
                .withParameter(LootContextParams.BLOCK_ENTITY, this.machine)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(this.machine.getBlockPos()))
                .withParameter(LootContextParams.CONTAINER, this.machine)
                .withParameter(NeoForgeLootContextParams.QUERIED_STACK, stack)
                .create(LootContextParamSets.CONTAINER_PROCESS)).create(Optional.empty());
        return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
    }

    /** Whether {@code stack} burns in a furnace. */
    public static boolean fuel(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.COOKING_FUEL);
    }

    /** Whether {@code stack} in {@code slot} is only what a piece of fuel left (a lava bucket's bucket): that is let out. */
    public boolean leaves(int slot, ItemStack stack) {
        return slot == this.slot && !fuel(stack);
    }

    public void save(ValueOutput output) {
        output.putInt("burn", this.burn);
    }

    public void load(ValueInput input) {
        this.burn = input.getIntOr("burn", 0);
    }
}
