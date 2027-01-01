package dev.nookcask.bar.client;

import java.util.stream.Stream;

import dev.nookcask.NookCask;
import dev.nookcask.client.BlockRenderers;
import dev.nookcask.client.MachineRenderer;
import dev.nookcask.registry.DrinkBar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** The bar's pieces drawn: what hangs in the racks, stands on the shelves and is set under the tap. */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class BarClient {
    private BarClient() {}

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        BlockRenderers.register(event, renderers -> {
            renderers.add(DrinkBar.STEMWARE_RACK_ENTITY.get(), StemwareRackRenderer::new);
            renderers.add(DrinkBar.BACK_BAR_SHELF_ENTITY.get(), BottleSlotsRenderer::standing);
            renderers.add(DrinkBar.WINE_RACK_ENTITY.get(), BottleSlotsRenderer::lying);
            renderers.add(DrinkBar.BEER_TAP_ENTITY.get(), BeerTapRenderer::new);
            renderers.add(DrinkBar.TEAPOT_ENTITY.get(), c -> new TeapotRenderer());
        });
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        BarBottles.registerModels(event);
        MachineRenderer.register(event, Stream.of(BeerTapRenderer.HANDLE));
    }
}
