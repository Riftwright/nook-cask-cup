package dev.nookcask.bar;

import dev.nookcask.NookCask;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkBar;
import dev.nookworks.registry.ModDataComponents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

/**
 * What other blocks and mods reach in the bar's pieces: the Wine Rack's bottles, as a chest's items; a Keg's drink, as
 * a tank's; a Teapot's, as a bucket's, and whether its tea wants heat.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class BarCapabilities {
    private BarCapabilities() {}

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, DrinkBar.WINE_RACK_ENTITY.get(), (rack, side) -> VanillaContainerWrapper.of(rack));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, DrinkBar.KEG_ENTITY.get(), (keg, side) -> keg.tank());
        event.registerBlockEntity(HeatUser.WANTS_HEAT, DrinkBar.TEAPOT_ENTITY.get(), (pot, none) -> pot::wantsHeat);
        // a teapot, to any tank that fills and empties what holds liquid: a bucket of a drink, held in its item
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) -> new ItemAccessFluidHandler(access,
                ModDataComponents.FLUID_CONTENTS.get(), TeapotItem.CAPACITY) {
            @Override
            public boolean isValid(int index, FluidResource resource) {
                return super.isValid(index, resource) && TeapotItem.holds(resource.getFluid());
            }
        }, DrinkBar.TEAPOT_ITEM.get());
    }
}
