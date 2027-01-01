package dev.nookcask.machine;

import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * A machine's slots as pipes and other mods see them, the same from every side and from none, as Nookworks' and Nook
 * Technology's machines have it (the user, 2026-11-12: a pipe's own setting decides, not the face it is on): in, an item goes
 * only to a slot some face takes it in by; out, only what some face lets out - what the machine has made, never the grapes or
 * the fuel in it. NeoForge's own wrapper lets anything out to one who asks from no side. A hopper does not come here: it reads
 * the faces off the machine.
 */
public final class MachineItems implements ResourceHandler<ItemResource> {
    private static final Direction[] FACES = Direction.values();
    private final WorldlyContainer container;
    private final WorldlyContainerWrapper all;
    private final @Nullable WorldlyContainerWrapper[] byFace = new WorldlyContainerWrapper[FACES.length];

    public MachineItems(WorldlyContainer container) {
        this.container = container;
        this.all = new WorldlyContainerWrapper(container, null);
    }

    @Override
    public int size() {
        return this.all.size();
    }

    @Override
    public ItemResource getResource(int index) {
        return this.all.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return this.all.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return this.all.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return this.all.isValid(index, resource) && this.in(index, resource.toStack()) != null;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        Direction face = this.in(index, resource.toStack());
        return face == null ? 0 : this.at(face).insert(this.place(face, index), resource, amount, transaction);
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        ItemStack stack = resource.toStack();
        for (Direction face : FACES) {
            if (this.place(face, index) >= 0 && this.container.canTakeItemThroughFace(index, stack, face)) {
                return this.at(face).extract(this.place(face, index), resource, amount, transaction);
            }
        }
        return 0;
    }

    /** A face that takes {@code stack} into {@code slot}, or null. */
    private @Nullable Direction in(int slot, ItemStack stack) {
        for (Direction face : FACES) {
            if (this.place(face, slot) >= 0 && this.container.canPlaceItemThroughFace(slot, stack, face)) {
                return face;
            }
        }
        return null;
    }

    private WorldlyContainerWrapper at(Direction face) {
        WorldlyContainerWrapper known = this.byFace[face.ordinal()];
        if (known == null) {
            this.byFace[face.ordinal()] = known = new WorldlyContainerWrapper(this.container, face);
        }
        return known;
    }

    /** Where {@code slot} is among the slots {@code face} shows, or -1. */
    private int place(Direction face, int slot) {
        int[] slots = this.container.getSlotsForFace(face);
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) {
                return i;
            }
        }
        return -1;
    }
}
