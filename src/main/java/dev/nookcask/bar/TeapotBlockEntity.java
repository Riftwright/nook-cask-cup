package dev.nookcask.bar;

import java.util.function.Consumer;

import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.machine.Shapes;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkParticles;
import dev.nookworks.machine.Readout;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * What a {@link TeapotBlock} set down holds, kept for its item when it is taken back. The client is told of it, so that a click
 * there is answered the same on both sides and tea in it steams ({@code Steaming}). Set over
 * heat with water and black tea leaves in it, it steeps them into tea ({@link #STEEP} ticks): the way to a first cup by
 * hand, before there is a Samovar. What it says of itself Jade shows, as it does a machine's.
 */
public class TeapotBlockEntity extends BlockEntity implements Readout, HeatUser {
    /** Ticks on the heat a pot takes to steep. */
    public static final int STEEP = 200;

    private FluidStack contents = FluidStack.EMPTY;
    /** The leaves in it, steeping, and how long they have. */
    private int leaves;
    private int steeped;

    public TeapotBlockEntity(BlockPos pos, BlockState state) {
        super(DrinkBar.TEAPOT_ENTITY.get(), pos, state);
    }

    public FluidStack contents() {
        return this.contents.copy();
    }

    public void setContents(FluidStack stack) {
        this.contents = stack;
        this.updated();
    }

    /** The leaves what is in it takes: a spoonful for as much as the Samovar's. */
    public int wants() {
        return Math.ceilDiv(this.contents.getAmount(), SamovarBlockEntity.PER_LEAVES);
    }

    public int leaves() {
        return this.leaves;
    }

    /** Leaves put in the water in it. */
    public void steep(int count) {
        this.leaves = count;
        this.steeped = 0;
        this.updated();
    }

    private void updated() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The end of its spout, in the world: where its steam comes out. */
    public Vec3 spout() {
        double[] spout = Shapes.point(this.getBlockState().getValue(TeapotBlock.FACING), 8 / 16.0, 1.6 / 16);
        return new Vec3(this.worldPosition.getX() + spout[0], this.worldPosition.getY() + 6 / 16.0, this.worldPosition.getZ() + spout[1]);
    }

    @Override
    public boolean wantsHeat() {
        return this.leaves > 0;
    }

    /** How far its tea is, in percent. */
    public int steeped() {
        return this.steeped * 100 / STEEP;
    }

    /** What it holds, or - with leaves in it - how far the tea is and what that waits for. */
    public Component said() {
        return this.leaves <= 0 ? TeapotItem.reads(this.contents)
                : this.level != null && Heat.under(this.level, this.worldPosition) ? Component.translatable("nookcask.teapot.steeping", this.steeped())
                : Component.translatable("nookcask.machine.no_heat");
    }

    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(this.said());
    }

    public static void serverTick(ServerLevel level, BlockPos pos, TeapotBlockEntity pot) {
        if (!pot.wantsHeat() || !Heat.under(level, pos)) {
            return;
        }
        if (level.getGameTime() % 9 == 0) {
            Vec3 spout = pot.spout();
            level.sendParticles(DrinkParticles.STEAM.get(), spout.x, spout.y, spout.z, 0, 0, 0.014, 0, 1);
        }
        if (++pot.steeped >= STEEP) {
            pot.leaves = 0;
            pot.steeped = 0;
            pot.contents = new FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), pot.contents.getAmount());
            pot.updated();
        } else if (pot.steeped % 20 == 0) {
            pot.setChanged();
        }
    }

    /** Taken up before its time, the leaves drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && this.leaves > 0) {
            Block.popResource(this.level, pos, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), this.leaves));
            this.leaves = 0;
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        this.contents = TeapotItem.bounded(components.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!this.contents.isEmpty()) {
            components.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(this.contents));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("contents");
        output.discard("leaves");
        output.discard("steeped");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.contents.isEmpty()) {
            output.store("contents", FluidStack.CODEC, this.contents);
        }
        if (this.leaves > 0) {
            output.putInt("leaves", this.leaves);
            output.putInt("steeped", this.steeped);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.contents = input.read("contents", FluidStack.CODEC).orElse(FluidStack.EMPTY);
        this.leaves = input.getIntOr("leaves", 0);
        this.steeped = input.getIntOr("steeped", 0);
    }
}
