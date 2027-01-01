package dev.nookcask.compat.jade;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bar.BackBarShelfBlockEntity;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.compat.Holdings;
import dev.nookcask.kitchen.CheeseWheelBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

/**
 * Jade, when installed: bottles set down are called what the one looked at is - "Bottled Red Wine", a name given it at an
 * anvil - not "Bottles" (the user, 2026-12-20). What machines say of themselves goes through Nookworks' own plugin, which
 * reads every machine's readout, ours too; a machine two blocks tall reads the same at both. Its tanks, a Beer Tap's keg and a
 * shelf's bottles are told here ({@link Liquids}, {@link Shelved}), and how ripe a cheese is ({@link Ripening}). Loaded by Jade only.
 */
@WailaPlugin(NookCask.MODID)
public final class NookCaskJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.blockOperations().pick(DrinkBottling.STANDING_BOTTLES.unwrapKey().orElseThrow());
        registration.registerFluidStorage(Liquids.INSTANCE, DrinkMachineBlockEntity.class);
        registration.registerFluidStorage(Liquids.INSTANCE, BeerTapBlockEntity.class);
        registration.registerItemStorage(Shelved.INSTANCE, BackBarShelfBlockEntity.class);
    }

    /** An upper half is looked at as the lower one, where the machine is: it had shown the tanks, but not what they were at. */
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerFluidStorageClient(Liquids.INSTANCE);
        registration.registerItemStorageClient(Shelved.INSTANCE);
        registration.registerBlockComponent(Ripening.INSTANCE, CheeseWheelBlock.class);
        registration.addRayTraceCallback((hit, accessor, original) -> {
            if (accessor instanceof BlockAccessor block && block.getBlock() instanceof TallMachineBlock && TallMachineBlock.upper(block.getBlockState())) {
                BlockPos body = block.getPosition().below();
                BlockState machine = block.getLevel().getBlockState(body);
                if (machine.is(block.getBlock())) {
                    return registration.blockAccessor().from(block).blockState(machine).blockEntity(() -> block.getLevel().getBlockEntity(body))
                            .hit(block.getHitResult().withPosition(body)).build();
                }
            }
            return accessor;
        });
    }

    /** What {@link Holdings#liquids} finds, before Jade's own reading of any tank, which knows nothing of these. */
    private enum Liquids implements IServerExtensionProvider<FluidView.Data>, IClientExtensionProvider<FluidView.Data, FluidView> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return NookCask.id("liquids");
        }

        @Override
        public @Nullable List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
            List<FluidView.Data> held = accessor.getTarget() instanceof BlockEntity entity ? Holdings.liquids(entity).stream()
                    .map(tank -> new FluidView.Data(tank.amount() > 0 ? JadeFluidObject.of(tank.fluid(), tank.amount()) : JadeFluidObject.empty(), tank.capacity()))
                    .toList() : List.of();
            return held.isEmpty() ? null : List.of(new ViewGroup<>(held));
        }

        @Override
        public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<FluidView.Data>> groups) {
            return ClientViewGroup.map(groups, FluidView::readDefault, null);
        }
    }

    /** How far a wheel of cheese has ripened (a newcomer's play, 2026-12-25: a cask told of itself, the cheese did not). */
    private enum Ripening implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return NookCask.id("ripening");
        }

        @Override
        public boolean isRequired() {
            return true; // no switch of its own among Jade's
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            tooltip.add(CheeseWheelBlock.ripening(accessor.getBlockState()));
        }
    }

    /** The bottles on a Back Bar Shelf, which nothing but a hand reaches, so that Jade does not find them. */
    private enum Shelved implements IServerExtensionProvider<ItemStack>, IClientExtensionProvider<ItemStack, ItemView> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return NookCask.id("shelved");
        }

        @Override
        public @Nullable List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
            List<ItemStack> bottles = accessor.getTarget() instanceof BackBarShelfBlockEntity shelf ? Holdings.bottles(shelf) : List.of();
            return bottles.isEmpty() ? null : List.of(new ViewGroup<>(bottles));
        }

        @Override
        public List<ClientViewGroup<ItemView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups) {
            return ClientViewGroup.map(groups, ItemView::new, null);
        }
    }
}
