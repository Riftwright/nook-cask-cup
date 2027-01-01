package dev.nookcask.bar;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.CupStand;
import dev.nookcask.registry.DrinkBar;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * A {@link BeerTapBlock}'s memory: what is on tap (the liquid in what it draws from, looked at now and then, for the
 * colour of its clip), told to the client, and the glass set under its spout ({@link CupStand}). Whoever set it down owns it,
 * and it draws only from what they could break ({@link DrawRights}), as Nookworks' Kitchen Tap: a claim may have a floor, and
 * another's tank under it.
 */
public class BeerTapBlockEntity extends BlockEntity implements DrawRights.Owned {
    /** How far down from the tap it looks for what to draw from: the counter it stands on, then two blocks under that. */
    public static final int REACH = 3;
    /** Ticks between looks at what is on tap. */
    private static final int LOOK_EVERY = 40;

    private Fluid onTap = Fluids.EMPTY;
    private ItemStack held = ItemStack.EMPTY;
    private final CupStand glass = new CupStand(() -> this.held, this::setGlass);
    /** Pulled while the glass was still sliding in: it pours as soon as that stands there. */
    private boolean pulled;
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public BeerTapBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.BEER_TAP_ENTITY.get(), pos, state);
    }

    public Fluid onTap() {
        return this.onTap;
    }

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public DrawRights drawRights() {
        return this.drawRights;
    }

    /** The glass under its spout. */
    public CupStand glass() {
        return this.glass;
    }

    void setGlass(ItemStack stack) {
        this.held = stack;
        this.setChanged();
    }

    void pullWhenThere() {
        this.pulled = true;
    }

    /**
     * What the tap at {@code pos} draws from: the first thing under it, up to {@link #REACH} blocks down, that gives a glass
     * of a liquid from its top (a Keg, a Copper Tank, another mod's tank) and that its owner may draw from. With none, the
     * first that could hold one, for what is said of it - an empty Keg, or the pipe that fills one, hid a full Keg under it -
     * or null.
     */
    public static @Nullable ResourceHandler<FluidResource> source(Level level, BlockPos pos) {
        ResourceHandler<FluidResource> dry = null;
        for (int down = 1; down <= REACH; down++) {
            BlockPos from = pos.below(down);
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, from, Direction.UP);
            if (handler == null || level instanceof ServerLevel server
                    && !DrawRights.mayMove(server, from, server.getBlockEntity(from), pos, server.getBlockEntity(pos))) {
                continue;
            }
            if (!firstIn(handler, CupStand.CUP).isEmpty()) {
                return handler;
            }
            dry = dry == null ? handler : dry;
        }
        return dry;
    }

    /**
     * The first liquid in {@code handler} that it gives when asked, or empty: a tank's that lets it out, not a machine's
     * input it only takes in (a Fermentation Tank's wort beside its beer: the Tec session's review, 2026-12-08). Asked
     * in a transaction left uncommitted, so nothing is taken.
     */
    public static FluidResource firstIn(@Nullable ResourceHandler<FluidResource> handler) {
        return firstIn(handler, 1);
    }

    /**
     * The first liquid in {@code handler} that it gives {@code amount} of when asked, or empty: a glass's worth for a
     * pour, so a last drop of one drink before a full tank of another does not leave the tap dry.
     */
    public static FluidResource firstIn(@Nullable ResourceHandler<FluidResource> handler, int amount) {
        if (handler != null) {
            for (int i = 0; i < handler.size(); i++) {
                FluidResource held = handler.getResource(i);
                if (held.isEmpty() || handler.getAmountAsLong(i) <= 0) {
                    continue;
                }
                try (Transaction asking = Transaction.openRoot()) {
                    if (handler.extract(held, amount, asking) >= amount) {
                        return held;
                    }
                }
            }
        }
        return FluidResource.EMPTY;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BeerTapBlockEntity tap) {
        tap.glass.tick((ServerLevel) level, pos);
        if (tap.pulled && (tap.glass.waits() || tap.glass.isEmpty())) {
            tap.pulled = false;
            BeerTapBlock.pour(level, pos, state);
        }
        if (tap.glass.takeChanged()) {
            tap.updated();
        }
        if ((level.getGameTime() + pos.asLong()) % LOOK_EVERY == 0) {
            tap.lookAtSource();
        }
    }

    /** What a tap over {@code source} shows: what its next glass is poured of; with too little of anything for one, what little there is. */
    public static FluidResource shown(@Nullable ResourceHandler<FluidResource> source) {
        FluidResource glass = firstIn(source, CupStand.CUP);
        return glass.isEmpty() ? firstIn(source) : glass;
    }

    /** What is on tap now, told to the client if it changed. */
    void lookAtSource() {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        Fluid now = shown(source(this.level, this.worldPosition)).getFluid();
        if (now != this.onTap) {
            this.onTap = now;
            this.updated();
        }
    }

    private void updated() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
        output.store("on_tap", BuiltInRegistries.FLUID.byNameCodec(), this.onTap);
        if (!this.held.isEmpty()) {
            output.store("glass", ItemStack.CODEC, this.held);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.onTap = input.read("on_tap", BuiltInRegistries.FLUID.byNameCodec()).orElse(Fluids.EMPTY);
        if (this.level != null && this.level.isClientSide()) {
            this.glass.told(input, this.level.getGameTime());
        } else {
            this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
            this.held = input.read("glass", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            this.glass.loaded();
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("on_tap", BuiltInRegistries.FLUID.getKey(this.onTap).toString());
        this.glass.tell(tag);
        return tag;
    }

    /** Broken, the glass under its spout drops as it is: full from the moment it was poured. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.held.isEmpty()) {
            Block.popResource(this.level, pos, this.held);
            this.held = ItemStack.EMPTY;
        }
    }
}
