package dev.nookcask.compat;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.bar.BackBarShelfBlockEntity;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** What a block of ours holds, for a mod that tells of the block looked at (Jade): worked out here, where no such mod is needed. */
public final class Holdings {
    /** What holds less, a pipe under a tap or a cauldron, is with nothing in it no keg that is empty. */
    private static final int A_TANK = 2_000;

    /** So much of {@code fluid} in a tank for {@code capacity}; nothing, of {@link Fluids#EMPTY}, in an empty one. */
    public record Held(Fluid fluid, long amount, long capacity) {}

    private Holdings() {}

    /**
     * What is in a machine's tanks, and with nothing in any, what goes into the one it is fed at: added up, a Brew Kettle that takes
     * 2,000 mB of water was empty with 4,000. Of a Beer Tap, what is left in the keg it draws from, out of sight under it. (A
     * newcomer's play, 2026-12-25.)
     */
    public static List<Held> liquids(BlockEntity entity) {
        List<Held> held = new ArrayList<>();
        long room = 0;
        if (entity instanceof DrinkMachineBlockEntity machine) {
            for (DrinkMachineBlockEntity.Tank tank : machine.tanks()) {
                held.add(new Held(tank.fluid(), tank.amount(), tank.capacity()));
            }
            room = held.isEmpty() ? 0 : held.getFirst().capacity(); // (the first of them)
        } else if (entity instanceof BeerTapBlockEntity tap && tap.getLevel() != null) {
            ResourceHandler<FluidResource> keg = BeerTapBlockEntity.source(tap.getLevel(), tap.getBlockPos());
            for (int i = 0; keg != null && i < keg.size(); i++) {
                FluidResource drink = keg.getResource(i);
                held.add(new Held(drink.getFluid(), keg.getAmountAsLong(i), keg.getCapacityAsLong(i, drink)));
                room = Math.max(room, held.getLast().capacity());
            }
            room = room < A_TANK ? 0 : room;
        }
        held.removeIf(tank -> tank.amount() <= 0);
        if (held.isEmpty() && room > 0) {
            held.add(new Held(Fluids.EMPTY, 0, room));
        }
        return held;
    }

    /** The bottles on a Back Bar Shelf, those alike together. (A Wine Rack is listed as any store: a hopper draws from it.) */
    public static List<ItemStack> bottles(BackBarShelfBlockEntity shelf) {
        List<ItemStack> bottles = new ArrayList<>();
        for (int place = 0; place < shelf.size(); place++) {
            ItemStack bottle = shelf.item(place);
            ItemStack like = bottles.stream().filter(other -> ItemStack.isSameItemSameComponents(other, bottle)).findFirst().orElse(null);
            if (like != null) {
                like.grow(bottle.getCount());
            } else if (!bottle.isEmpty()) {
                bottles.add(bottle.copy());
            }
        }
        return bottles;
    }
}
