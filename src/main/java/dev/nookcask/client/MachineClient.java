package dev.nookcask.client;

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.mojang.math.Axis;

import dev.nookcask.NookCask;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkTags;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookcask.winery.FermentationTankBlock;
import dev.nookcask.winery.FermentationTankBlockEntity;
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
 * The machines' renderers: the handles they turn, the parts that move with the work, and what is in them, shown only while
 * it is there (tools/models/gen_machines.py makes the models).
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class MachineClient {
    /** The Crusher-Destemmer's handle, on its east side, goes round its rollers' shaft on the block's middle line. */
    static final CrankRenderer.Parts CRUSHER = sideways("crusher_destemmer", new Vec3(0, 8, 8), false);
    /**
     * The Basket Press's bar goes round the screw; a drive meets it from above, as Nookworks' Hand Quern's (its upright
     * parts: the bar off and the ratchet's head turned by the drive's shaft coming down onto it).
     */
    static final CrankRenderer.Parts PRESS = new CrankRenderer.Parts("basket_press", new Vec3(8, 0, 8), true, key("basket_press_crank"),
            null, key("basket_press_crank_driven"), key("basket_press_axle_up"), null);

    private MachineClient() {}

    private static final StandaloneModelKey<BlockStateModelPart> ROLLER = key("crusher_destemmer_roller");
    private static final StandaloneModelKey<BlockStateModelPart> CRUSHER_RED = key("crusher_destemmer_red");
    private static final StandaloneModelKey<BlockStateModelPart> CRUSHER_WHITE = key("crusher_destemmer_white");
    private static final StandaloneModelKey<BlockStateModelPart> PLATE = key("basket_press_plate");
    private static final StandaloneModelKey<BlockStateModelPart> PRESS_RED = key("basket_press_red");
    private static final StandaloneModelKey<BlockStateModelPart> PRESS_WHITE = key("basket_press_white");
    private static final StandaloneModelKey<BlockStateModelPart> PRESS_POMACE = key("basket_press_pomace");
    private static final StandaloneModelKey<BlockStateModelPart> PRESS_CURD = key("basket_press_curd");
    private static final StandaloneModelKey<BlockStateModelPart> BARLEY = key("malt_kiln_barley");
    private static final StandaloneModelKey<BlockStateModelPart> MALT = key("malt_kiln_malt");
    private static final StandaloneModelKey<BlockStateModelPart> CHARCOAL = key("charcoal_filter_bed");
    private static final StandaloneModelKey<BlockStateModelPart> TANK_NEEDLE = key("fermentation_tank_needle");
    private static final StandaloneModelKey<BlockStateModelPart> TANK_CAP = key("fermentation_tank_cap");
    private static final StandaloneModelKey<BlockStateModelPart> TANK_LEVER = key("fermentation_tank_lever");
    /** A sight glass's liquid stands between its back and its pane, this far in front of the body (gen_machines' window). */
    private static final float GLASS_FRONT = 0.65F;
    private static final float GLASS_BACK = 0.15F;

    private static CrankRenderer.Parts sideways(String machine, Vec3 pivot, boolean vertical) {
        return new CrankRenderer.Parts(machine, pivot, vertical, key(machine + "_crank"), key(machine + "_axle"), null, null, null);
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return MachineRenderer.key(name);
    }

    /** The liquid in a sight glass: the pane's own corners, on a body whose front is at {@code z}. */
    static LiquidViews.View glass(int tank, float x0, float y0, float x1, float y1, float z) {
        return new LiquidViews.View(tank, x0, y0, z - GLASS_FRONT, x1, y1, z - GLASS_BACK, true);
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        BlockRenderers.register(event, renderers -> {
            // the rollers turned against each other by the handle, drawing the grapes over them down between them
            renderers.add(DrinkMachines.CRUSHER_DESTEMMER_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<CrusherDestemmerBlockEntity>().crank(CRUSHER)
                            .part(machine -> ROLLER, (machine, pt, at) -> roller(machine, pt, at, -2.5F, -1))
                            .part(machine -> ROLLER, (machine, pt, at) -> roller(machine, pt, at, 2.5F, 1))
                            .part(machine -> grapes(machine.shownItem(CrusherDestemmerBlockEntity.INPUT), CRUSHER_RED, CRUSHER_WHITE, null),
                                    (machine, pt, at) -> at.dy = -2.2F * (1 - machine.eased("heap", heaped(machine.shownItem(CrusherDestemmerBlockEntity.INPUT)),
                                            0.25, now(machine, pt))))));
            // what is in the basket, the plate down on it, and the juice pooling in the tray as it is pressed
            renderers.add(DrinkMachines.BASKET_PRESS_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<BasketPressBlockEntity>().crank(PRESS)
                            .liquid(new LiquidViews.View(0, 1, 2, 1, 15, 2.75F, 15, false))
                            .part(machine -> grapes(machine.shownItem(BasketPressBlockEntity.INPUT), PRESS_RED, PRESS_WHITE, PRESS_POMACE),
                                    (machine, pt, at) -> at.squeeze(3, machine.eased("fruit", fruit(machine, 0), 0.25, now(machine, pt)) / 8))
                            .part(machine -> PLATE, (machine, pt, at) -> at.dy = machine.eased("plate", fruit(machine, 8), 0.25, now(machine, pt)) - 8)));
            // the sight glass up the front of the tank: all it holds, in the colour of what most of it is, bubbling while it
            // ferments; the dial's needle goes round with it, from its lower left to its lower right; the airlock's cap hops,
            // and the tap's lever is pressed down while a glass is poured
            renderers.add(DrinkMachines.FERMENTATION_TANK_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<FermentationTankBlockEntity>().liquid(glass(-1, 10, 12, 12, 23, 1))
                            .bubbles(machine -> running(machine) ? 7 : 0)
                            .part(machine -> TANK_NEEDLE, (machine, pt, at) -> at.turn(Axis.ZP, 5.5, 19.5, 0,
                                    120 - 240 * machine.eased("needle", held(machine), 0.2, now(machine, pt))))
                            .part(machine -> TANK_CAP, (machine, pt, at) -> at.dy = running(machine)
                                    ? 0.7F * FermentationTankBlock.hop(machine.getBlockPos(), now(machine, pt)) : 0)
                            .part(machine -> TANK_LEVER, (machine, pt, at) -> at.turn(Axis.XP, 8, 9.5, 2, -24 * machine.cups().open(now(machine, pt)))).tall()));
            renderers.add(DrinkMachines.MALT_KILN_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<MaltKilnBlockEntity>().part(machine -> machine.shownItem(MaltKilnBlockEntity.INPUT).isEmpty()
                            ? machine.shownItem(MaltKilnBlockEntity.OUTPUT).isEmpty() ? null : MALT : BARLEY, null).heated()));
            renderers.add(DrinkMachines.BREW_KETTLE_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<BrewKettleBlockEntity>().liquid(glass(-1, 5, 4, 11, 9, 1)).bubbles(machine -> running(machine) ? 12 : 0).heated()));
            renderers.add(DrinkMachines.POT_STILL_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<PotStillBlockEntity>().liquid(glass(-1, 5, 4, 11, 9, 1)).bubbles(machine -> running(machine) ? 9 : 0).tall().heated()));
            renderers.add(DrinkMachines.CHARCOAL_FILTER_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<CharcoalFilterBlockEntity>().part(machine -> machine.high() > 0 ? CHARCOAL : null,
                            (machine, pt, at) -> at.squeeze(4.25F, machine.eased("bed", machine.high(), 0.15, now(machine, pt))))
                            .drips(new LiquidViews.View(1, 5.5F, 4.25F, 2.85F, 10.5F, 10.75F, 2.85F, true), machine -> machine.filters() ? 5 : 0)));
        });
    }

    private static double now(DrinkMachineBlockEntity machine, float partialTicks) {
        return machine.getLevel().getGameTime() + (double) partialTicks;
    }

    private static boolean running(DrinkMachineBlockEntity machine) {
        return machine.getBlockState().getOptionalValue(DrinkMachineBlock.RUNNING).orElse(false);
    }

    /** How much of a tankful the tank holds, what it works on and what it has made together, 0 .. 1. */
    private static float held(FermentationTankBlockEntity tank) {
        int all = tank.shown(0).getAmount() + tank.shown(1).getAmount();
        return Math.min(1.0F, all / (float) FermentationTankBlockEntity.CAPACITY);
    }

    private static void roller(CrusherDestemmerBlockEntity machine, float partialTicks, MachineRenderer.Placed at, float dz, int way) {
        at.dz = dz;
        at.turn(Axis.XP, 8, 12, 8, way * MachineRenderer.turned(machine, machine.getLevel(), partialTicks));
    }

    /** How full of {@code stack} a hopper looks, 0.2 .. 1: a few already show. */
    private static float heaped(ItemStack stack) {
        return stack.isEmpty() ? 0 : 0.2F + 0.8F * (float) Math.sqrt(stack.getCount() / (float) stack.getMaxStackSize());
    }

    /** How high the fruit stands in the press's basket, in pixels, pressed down as its turns go; {@code none} with none in it: the heap grows from the floor, the plate comes down on it from the top. */
    private static float fruit(BasketPressBlockEntity press, float none) {
        ItemStack in = press.shownItem(BasketPressBlockEntity.INPUT);
        return in.isEmpty() ? none : 1.5F + 6.5F * heaped(in) * (1 - 0.35F * press.seenLook() / 16);
    }

    /** Which heap {@code stack} is drawn as: white grapes, skins already fermented, else red. */
    private static @Nullable StandaloneModelKey<BlockStateModelPart> grapes(ItemStack stack, StandaloneModelKey<BlockStateModelPart> red,
            StandaloneModelKey<BlockStateModelPart> white, @Nullable StandaloneModelKey<BlockStateModelPart> pomace) {
        if (stack.isEmpty()) {
            return null;
        }
        if (pomace != null && stack.is(DrinkKitchen.CURD.get())) {
            return PRESS_CURD;
        }
        if (pomace != null && stack.is(DrinkMachines.FERMENTED_POMACE.get())) {
            return pomace;
        }
        return stack.is(DrinkTags.WHITE_GRAPES) ? white : red;
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        MachineRenderer.register(event, Stream.concat(Stream.of(CRUSHER, PRESS).flatMap(MachineRenderer::models),
                Stream.of(ROLLER, CRUSHER_RED, CRUSHER_WHITE, PLATE, PRESS_RED, PRESS_WHITE, PRESS_POMACE, PRESS_CURD, BARLEY, MALT, CHARCOAL, TANK_NEEDLE,
                        TANK_CAP, TANK_LEVER, MachineRenderer.NO_CRANK, FireStand.MODEL)));
    }
}
