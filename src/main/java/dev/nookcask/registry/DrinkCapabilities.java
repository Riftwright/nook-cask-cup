package dev.nookcask.registry;

import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.machine.MachineItems;
import dev.nookcask.machine.TallMachineBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * The machines to pipes, hoppers, belts and other mods: their tanks through NeoForge's fluid capability (each tank by its
 * own rule: what a machine is given goes in, what it makes comes out), their slots through the item capability by their
 * faces (what it works in at the top and sides, what it made out below). A tall machine answers at its upper half too;
 * liquid fed in there marks no side as fed, as nothing is pushed out of the upper half. One that works over heat says when it
 * has work for it.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class DrinkCapabilities {
    private DrinkCapabilities() {}

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        for (Supplier<? extends BlockEntityType<? extends DrinkMachineBlockEntity>> type : DrinkMachines.entities()) {
            machine(event, type.get());
        }
        DrinkCafe.entities().forEach(type -> machine(event, type.get()));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, DrinkCafe.COFFEE_MACHINE_ENTITY.get(), (machine, side) -> machine.energy());
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> {
            if (!TallMachineBlock.upper(state) || !(state.getBlock() instanceof TallMachineBlock tall)) {
                return null;
            }
            DrinkMachineBlockEntity machine = tall.machine(level, pos, state);
            return machine == null ? null : machine.fluidsAbove(side);
        }, DrinkMachines.FERMENTATION_TANK.get(), DrinkMachines.POT_STILL.get());
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, entity, side) -> {
            if (!TallMachineBlock.upper(state) || !(state.getBlock() instanceof TallMachineBlock tall)) {
                return null;
            }
            DrinkMachineBlockEntity machine = tall.machine(level, pos, state);
            return machine == null ? null : new MachineItems(machine);
        }, DrinkMachines.FERMENTATION_TANK.get(), DrinkMachines.POT_STILL.get());
    }

    private static <T extends DrinkMachineBlockEntity> void machine(RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, type, (machine, side) -> machine.fluids(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, type, (machine, side) -> new MachineItems(machine));
        event.registerBlockEntity(HeatUser.WANTS_HEAT, type, (machine, none) -> machine instanceof HeatUser user ? user::wantsHeat : null);
    }
}
