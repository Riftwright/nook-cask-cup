package dev.nookcask.client;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.mojang.math.Axis;

import dev.nookcask.NookCask;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.registry.DrinkCafe;
import dev.nookworks.client.render.CrankRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The café machines' renderers (tools/models/gen_cafe.py makes their models), each with the cup under its spout
 * ({@link CupView}): the Coffee Roaster's crank on its east side and its drum going round with it, about the drum's axle
 * 8 px up (a Motor's shaft meets it there), the green beans in its hopper and the roasted ones in its tray; the Espresso
 * Machine's needle and lamp, and its lever, pulled as a cup is begun and rising as it is drawn; the Cocoa Pot's whisk twirled
 * to and fro in its lid while it works; the key of the Samovar's and the Cocoa Pot's tap, turned while a cup is poured.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class CafeClient {
    static final CrankRenderer.Parts ROASTER = new CrankRenderer.Parts("coffee_roaster", new Vec3(0, 8, 8), false,
            MachineRenderer.key("coffee_roaster_crank"), MachineRenderer.key("coffee_roaster_axle"), null, null, null);
    private static final StandaloneModelKey<BlockStateModelPart> DRUM = MachineRenderer.key("coffee_roaster_drum");
    private static final StandaloneModelKey<BlockStateModelPart> GREEN = MachineRenderer.key("coffee_roaster_green");
    private static final StandaloneModelKey<BlockStateModelPart> ROASTED = MachineRenderer.key("coffee_roaster_roasted");
    private static final StandaloneModelKey<BlockStateModelPart> WHISK = MachineRenderer.key("cocoa_pot_whisk");
    private static final StandaloneModelKey<BlockStateModelPart> NEEDLE = MachineRenderer.key("coffee_machine_needle");
    private static final StandaloneModelKey<BlockStateModelPart> LAMP = MachineRenderer.key("coffee_machine_lamp");
    private static final StandaloneModelKey<BlockStateModelPart> LEVER = MachineRenderer.key("coffee_machine_lever");
    private static final StandaloneModelKey<BlockStateModelPart> TAP_KEY = MachineRenderer.key("tap_key");
    /** How far the Espresso Machine's lever is pulled forward, in degrees. */
    private static final float PULLED = 62;

    static final CrankRenderer.Parts ROLLER = new CrankRenderer.Parts("tea_roller", new Vec3(0, 8, 8), false,
            MachineRenderer.key("tea_roller_crank"), MachineRenderer.key("tea_roller_axle"), null, null, null);
    private static final StandaloneModelKey<BlockStateModelPart> ROLLER_DRUM = MachineRenderer.key("tea_roller_drum");
    private static final StandaloneModelKey<BlockStateModelPart> ROLLER_WITHERED = MachineRenderer.key("tea_roller_withered");
    private static final StandaloneModelKey<BlockStateModelPart> ROLLER_ROLLED = MachineRenderer.key("tea_roller_rolled");
    /** The leaves on a Tea Tray, from green to done. */
    private static final List<StandaloneModelKey<BlockStateModelPart>> TRAY = IntStream.rangeClosed(1, TeaTrayBlockEntity.SHADES + 1)
            .mapToObj(shade -> MachineRenderer.key("tea_tray_leaves_" + shade)).toList();
    /** How far from its middle the Tea Roller's drum is carried round, in pixels. */
    private static final float ORBIT = 1.5F;

    private CafeClient() {}

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        BlockRenderers.register(event, renderers -> {
            renderers.add(DrinkCafe.COFFEE_ROASTER_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<CoffeeRoasterBlockEntity>().crank(ROASTER)
                            .part(roaster -> DRUM, (roaster, pt, at) -> at.turn(Axis.XP, 8, 8, 8, -MachineRenderer.turned(roaster, roaster.getLevel(), pt)))
                            .part(roaster -> roaster.shownItem(CoffeeRoasterBlockEntity.INPUT).isEmpty() ? null : GREEN, null)
                            .part(roaster -> roaster.shownItem(CoffeeRoasterBlockEntity.OUTPUT).isEmpty() ? null : ROASTED, null).heated()));
            // the drum carried round over the leaves as the handle turns, not turning itself
            renderers.add(DrinkCafe.TEA_ROLLER_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<TeaRollerBlockEntity>().crank(ROLLER)
                            .part(roller -> ROLLER_DRUM, (roller, pt, at) -> {
                                double round = Math.toRadians(MachineRenderer.turned(roller, roller.getLevel(), pt));
                                at.dx = ORBIT * (float) Math.cos(round);
                                at.dz = ORBIT * (float) Math.sin(round);
                            })
                            .part(roller -> !roller.shownItem(TeaRollerBlockEntity.INPUT).isEmpty() ? ROLLER_WITHERED
                                    : !roller.shownItem(TeaRollerBlockEntity.OUTPUT).isEmpty() ? ROLLER_ROLLED : null, null)));
            renderers.add(DrinkCafe.TEA_TRAY_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<TeaTrayBlockEntity>().part(tray -> tray.seenLook() == 0 ? null : TRAY.get(tray.seenLook() - 1), null)));
            renderers.add(DrinkCafe.COCOA_POT_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<CocoaPotBlockEntity>().part(pot -> WHISK, (pot, pt, at) -> at.turn(Axis.YP, 8, 0, 11, whisk(pot, pt)))
                            .part(pot -> TAP_KEY, CafeClient::key).heated()));
            // the needle swings from the lower left round to the red mark, the lamp lit while a cup can be served
            renderers.add(DrinkCafe.COFFEE_MACHINE_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<CoffeeMachineBlockEntity>().twin()
                            .part(machine -> NEEDLE, (machine, pt, at) -> at.turn(Axis.ZP, 12.5, 10.5, 6, 130 - 190 * machine.needle(now(machine, pt))))
                            .part(machine -> LEVER, (machine, pt, at) -> at.turn(Axis.XP, 8, 12, 3.5, -PULLED * machine.lever(now(machine, pt))))
                            .part(machine -> lamp(machine) ? LAMP : null, null)));
            renderers.add(DrinkCafe.SAMOVAR_ENTITY.get(), c -> new MachineRenderer<>(c,
                    new MachineRenderer.Look<SamovarBlockEntity>().part(samovar -> TAP_KEY, CafeClient::key)));
        });
    }

    /** The key of the tap, over the cup's place: a quarter round while it runs. */
    private static void key(DrinkMachineBlockEntity machine, float partialTicks, MachineRenderer.Placed at) {
        at.turn(Axis.YP, CupStand.X, 12, CupStand.Z, 90 * machine.cups().open(now(machine, partialTicks)));
    }

    private static double now(DrinkMachineBlockEntity machine, float partialTicks) {
        return machine.getLevel().getGameTime() + (double) partialTicks;
    }

    /** Lit when ready, blinking slowly while it brews. */
    private static boolean lamp(CoffeeMachineBlockEntity machine) {
        return switch (machine.seenLook()) {
            case 1 -> true;
            case 2 -> machine.getLevel() != null && machine.getLevel().getGameTime() % 10 < 5;
            default -> false;
        };
    }

    private static float whisk(CocoaPotBlockEntity pot, float partialTicks) {
        boolean running = pot.getBlockState().getOptionalValue(DrinkMachineBlock.RUNNING).orElse(false);
        return pot.whisk(now(pot, partialTicks), running);
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        MachineRenderer.register(event, Stream.of(MachineRenderer.models(ROASTER), MachineRenderer.models(ROLLER), TRAY.stream(),
                Stream.of(DRUM, GREEN, ROASTED, WHISK, NEEDLE, LAMP, LEVER, TAP_KEY, ROLLER_DRUM, ROLLER_WITHERED, ROLLER_ROLLED)).flatMap(keys -> keys));
    }
}
