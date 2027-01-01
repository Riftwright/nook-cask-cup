package dev.nookcask.registry;

import java.util.function.Supplier;

import dev.nooktech.registry.TecTabs;
import dev.nookworks.registry.ModCreativeTabs;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

/**
 * The add-on's creative tab: the vessels, the drinks' bottles and buckets, then what is made on the way. It stands after Nookworks'
 * four and Nook Technology's: tabs that name no place stand in the order of their paths, and ours came between Nookworks' building
 * and kitchen (the user, 2026-12-29). Nook Endear's names ours as before its own: to name that one here would make a ring.
 */
public final class DrinkTabs {
    public static final Supplier<CreativeModeTab> DRINKS = DrinkRegistries.TABS.register("drinks", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.nookcask"))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS, ModCreativeTabs.POSTERS.key(), TecTabs.MAIN.key())
            .icon(() -> new ItemStack(DrinkLiquids.of(dev.nookcask.liquid.Liquid.RED_WINE).bottle().get()))
            .displayItems((parameters, output) -> {
                DrinkVessels.all().forEach(vessel -> output.accept(vessel.get()));
                output.accept(DrinkVessels.SAUCER.get());
                DrinkBar.tabItems().forEach(output::accept);
                for (DrinkLiquids.Set set : DrinkLiquids.all()) {
                    if (set.bottle() != null) {
                        output.accept(set.bottle().get());
                    }
                }
                output.accept(DrinkMilk.BOTTLE.get());
                for (DrinkLiquids.Set set : DrinkLiquids.all()) {
                    output.accept(set.bucket().get());
                }
                DrinkMachines.tab(output);
                DrinkBottling.tab(output);
                DrinkCrops.fillTab(output);
                DrinkCafe.tab(output);
                DrinkKitchen.tab(output);
            })
            .build());

    private DrinkTabs() {}

    static void init() {}

}
