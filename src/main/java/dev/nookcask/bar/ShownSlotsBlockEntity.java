package dev.nookcask.bar;

import com.mojang.logging.LogUtils;

import dev.nookcask.bottling.StandingBottleItem;
import dev.nookcask.drink.HandDrinks;
import dev.nookworks.cooking.TrayBlock;
import dev.nookworks.decor.TablewareBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A block that shows what is put in it, one thing to a place (glasses on a rack, bottles on a shelf or in a wine rack):
 * kept, saved, told to the client for drawing, and dropped when the block goes. Each place has a spot, in pixels in the
 * block, that a click is matched to ({@link #at}).
 */
public abstract class ShownSlotsBlockEntity extends BlockEntity {
    protected final NonNullList<ItemStack> items;

    protected ShownSlotsBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size) {
        super(type, pos, state);
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public int size() {
        return this.items.size();
    }

    public ItemStack item(int place) {
        return place >= 0 && place < this.items.size() ? this.items.get(place) : ItemStack.EMPTY;
    }

    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    /** How many places are taken. */
    public int count() {
        return (int) this.items.stream().filter(stack -> !stack.isEmpty()).count();
    }

    /** One of {@code stack} put in the empty place {@code place}; false when it is taken. */
    public boolean put(int place, ItemStack stack) {
        if (place < 0 || place >= this.items.size() || !this.items.get(place).isEmpty() || stack.isEmpty()) {
            return false;
        }
        this.items.set(place, stack.copyWithCount(1));
        this.updated();
        return true;
    }

    /** What was at {@code place}, taken out; empty when nothing was. */
    public ItemStack take(int place) {
        if (place < 0 || place >= this.items.size() || this.items.get(place).isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = this.items.get(place);
        this.items.set(place, ItemStack.EMPTY);
        this.updated();
        return taken;
    }

    /** Where place {@code place} is, in pixels in the block: x, y, z. */
    public abstract double[] spot(int place);

    /** The room place {@code place} takes up, in pixels in the block: what is outlined while it is aimed at. */
    public abstract AABB room(int place);

    /** Whether {@code stack} is a thing a place here takes. */
    public abstract boolean holds(ItemStack stack);

    /**
     * To an empty glass or cup, or an empty bottle, that has no place here: what has ({@code words}). Full ones are drunk at a click, and
     * anything else in hand is used as on any block. (Shelf and racks had turned them away in silence: a newcomer's play, 2026-12-25.)
     */
    public static void notHere(Player player, ItemStack stack, String words) {
        boolean vessel = stack.getItem() instanceof BlockItem item && item.getBlock() instanceof TablewareBlock && HandDrinks.in(stack) == null;
        if (player instanceof ServerPlayer && player.mayBuild() && (vessel || StandingBottleItem.shelved(stack) && !stack.has(DataComponents.CONSUMABLE))) {
            player.sendOverlayMessage(Component.translatable(words));
        }
    }

    /** Whether a click's height tells places apart (a shelf's tiers); not for glasses hung in one layer. */
    protected boolean tiered() {
        return true;
    }

    /**
     * The place a click at {@code hit} (a point in the world) is on: the one whose spot is nearest, taken or not - a click
     * works the place it is on and no other, however far the next free or full one is (the user's pointer, 2026-12-20:
     * a bottle used on a taken place had gone into another).
     */
    public int at(Vec3 hit) {
        BlockPos pos = this.getBlockPos();
        double hx = (hit.x - pos.getX()) * 16;
        double hy = (hit.y - pos.getY()) * 16;
        double hz = (hit.z - pos.getZ()) * 16;
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int place = 0; place < this.items.size(); place++) {
            double[] at = this.spot(place);
            double dx = at[0] - hx;
            double dy = this.tiered() ? (at[1] + this.middle() - hy) * 2 : 0; // a tier above or below is further than a bottle beside
            double dz = at[2] - hz;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = place;
            }
        }
        return best;
    }

    /** How far over its spot the middle of a place is, in pixels: half a tier for bottles standing on one. */
    protected double middle() {
        return 0;
    }

    /** The place at {@code hit} when it is taken ({@code full}) or free, else -1. */
    public int at(Vec3 hit, boolean full) {
        int place = this.at(hit);
        return this.item(place).isEmpty() == full ? -1 : place;
    }

    /**
     * {@code stack} into {@code player}'s inventory, or dropped at their feet when it is full; not into the empty hand while
     * there is another slot, or the button held on would put it straight back.
     */
    public static void give(Player player, ItemStack stack) {
        boolean free = player.getMainHandItem().isEmpty();
        stow(player, stack);
        if (free) {
            TrayBlock.keepHandEmpty(player.getInventory());
        }
    }

    /** {@code stack} into {@code player}'s inventory, or dropped at their feet when it is full (from its screen: the hand is as it was). */
    public static void stow(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.PREDICTED);
        }
    }

    protected void updated() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && this.level.restoringBlockSnapshots) {
            return; // its setting down refused by a protection: what is in it is still in its item
        }
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            for (ItemStack stack : this.items) {
                Containers.dropItemStack(this.level, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, stack.copy());
            }
            this.items.clear(); // dropped, so gone from here
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The client is told what is in each place, for drawing it. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(), LogUtils.getLogger())) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            ContainerHelper.saveAllItems(output, this.items, true);
            return output.buildResult();
        }
    }
}
