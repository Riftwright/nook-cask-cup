package dev.nookcask.client;

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlerBlock;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.registry.DrinkBottling;
import dev.nookworks.client.render.CrankRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Bottler's renderer - the drink in its sight glass, its handle, the bottle under its filler - and the bottles set
 * down on tables (tools/models/gen_bottles.py makes the models).
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class BottlingClient {
    /** The Bottler's handle, on its gearbox on the east side, goes round on the block's middle line, where a drive meets it. */
    static final CrankRenderer.Parts BOTTLER = new CrankRenderer.Parts("bottler", new Vec3(0, 8, 8), false,
            MachineRenderer.key("bottler_crank"), MachineRenderer.key("bottler_axle"), null, null, null);

    private static final StandaloneModelKey<BlockStateModelPart> CORKS = MachineRenderer.key("bottler_cork");
    private static final StandaloneModelKey<BlockStateModelPart> CAPS = MachineRenderer.key("bottler_crown_cap");
    private static final StandaloneModelKey<BlockStateModelPart> FILLER = MachineRenderer.key("bottler_filler");
    /** Where the filler's mouth is while it is up, in pixels: at the valve, or at the end of the tube down to a belt. */
    private static final double UP = 10;
    private static final double UP_ON_BELT = 5;

    private BottlingClient() {}

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        BlockRenderers.register(event, renderers -> {
            // the drink in the reservoir's sight glass, the closures in the magazine, and the bottle under the valve - on its
            // rest between the posts, or on the belt under it -, the filler down on its mouth while it is filled
            renderers.add(DrinkBottling.BOTTLER_ENTITY.get(), c -> new MachineRenderer<>(c, new MachineRenderer.Look<BottlerBlockEntity>()
                    .liquid(MachineClient.glass(0, 5, 12, 11, 15, 1)).crank(BOTTLER)
                    .part(BottlingClient::closures, null)
                    .part(bottler -> FILLER, BottlingClient::filler)
                    .item(new MachineRenderer.ShownItem<BottlerBlockEntity>(BottlerBlockEntity::shownBottle, (float) BottlerBlock.BOTTLE_X,
                            bottler -> bottler.onBelt() ? BottlerBlock.BELT_TOP : BottlerBlock.FLOOR, (float) BottlerBlock.BOTTLE_Z))));
            renderers.add(DrinkBottling.STANDING_BOTTLES_ENTITY.get(), StandingBottlesRenderer::new);
        });
    }

    private static void filler(BottlerBlockEntity bottler, float partialTicks, MachineRenderer.Placed at) {
        double up = bottler.onBelt() ? UP_ON_BELT : UP;
        ItemStack bottle = bottler.shownBottle();
        double goal = up;
        if (bottler.fillerDown() && !bottle.isEmpty()) {
            goal = Math.min(up, (bottler.onBelt() ? BottlerBlock.BELT_TOP : BottlerBlock.FLOOR) + mouth(bottle) - 0.25);
        }
        at.dy = bottler.eased("filler", goal, 0.4, bottler.getLevel().getGameTime() + (double) partialTicks) - (float) UP;
    }

    /** How high the mouth of an empty bottle stands, in pixels (tools/models/gen_bottles.py). */
    private static double mouth(ItemStack bottle) {
        return bottle.is(DrinkBottling.EMPTY_WINE_BOTTLE.get()) ? 10.25 : 8.5;
    }

    /** What is in the magazine: caps, else corks. */
    private static @Nullable StandaloneModelKey<BlockStateModelPart> closures(BottlerBlockEntity bottler) {
        ItemStack held = bottler.shownItem(BottlerBlockEntity.CLOSURES);
        return held.isEmpty() ? null : held.is(DrinkBottling.CROWN_CAP.get()) ? CAPS : CORKS;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        MachineRenderer.register(event, Stream.concat(MachineRenderer.models(BOTTLER), Stream.of(CORKS, CAPS, FILLER)));
    }
}
