package dev.nookcask.registry;

import java.util.function.Supplier;

import dev.nookcask.NookCask;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the add-on is heard by, each under a subtitle of its own: the sounds the user picked by ear (2026-12-26), put in by
 * tools/sounds/picked.py; and three that are Nookworks' files (tools/gen_cafe_data.py) - the Beer Tap's lever, which the
 * user kept, and the two clinks.
 */
public final class DrinkSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NookCask.MODID);
    /** A cup poured by a machine, and out of a teapot; beer drawn at the Beer Tap; a glass out of a bottle. */
    public static final Supplier<SoundEvent> POUR = sound("block.cafe.pour");
    public static final Supplier<SoundEvent> BEER_POUR = sound("block.beer_tap.pour");
    public static final Supplier<SoundEvent> BOTTLE_POUR = sound("item.bottle.pour");
    /** A turn of a handle: beans tumbling in a drum, leaves under a roller, grapes between rollers, a screw let down, a filler. */
    public static final Supplier<SoundEvent> ROASTER_TURN = sound("block.coffee_roaster.turn");
    public static final Supplier<SoundEvent> TEA_ROLLER_TURN = sound("block.tea_roller.turn");
    public static final Supplier<SoundEvent> CRUSHER_TURN = sound("block.crusher_destemmer.turn");
    public static final Supplier<SoundEvent> BASKET_PRESS_TURN = sound("block.basket_press.turn");
    public static final Supplier<SoundEvent> BOTTLER_TURN = sound("block.bottler.turn");
    /** The Espresso Machine's button, and its pump pushing water through the coffee: a second and a half, one piece of a brew. */
    public static final Supplier<SoundEvent> COFFEE_MACHINE_BUTTON = sound("block.coffee_machine.button");
    public static final Supplier<SoundEvent> COFFEE_MACHINE_BREW = sound("block.coffee_machine.brew");
    /** Machines at their work, heard now and then ({@link dev.nookcask.machine.DrinkMachineBlock#workSound}). */
    public static final Supplier<SoundEvent> SAMOVAR_BOIL = sound("block.samovar.boil");
    public static final Supplier<SoundEvent> COCOA_POT_BUBBLE = sound("block.cocoa_pot.bubble");
    public static final Supplier<SoundEvent> MALT_KILN_BURN = sound("block.malt_kiln.burn");
    public static final Supplier<SoundEvent> POT_STILL_RUN = sound("block.pot_still.run");
    public static final Supplier<SoundEvent> CHARCOAL_FILTER_DRIP = sound("block.charcoal_filter.drip");
    /** A bubble let by the Fermentation Tank's airlock. */
    public static final Supplier<SoundEvent> FERMENTATION_TANK_BUBBLE = sound("block.fermentation_tank.bubble");
    /** The Bottler driving a cork into a bottle, and pressing a crown cap onto one. */
    public static final Supplier<SoundEvent> BOTTLER_CORK = sound("block.bottler.cork");
    public static final Supplier<SoundEvent> BOTTLER_CAP = sound("block.bottler.cap");
    /** A bottle slid into a Wine Rack, or drawn out of it. */
    public static final Supplier<SoundEvent> WINE_RACK_SLIDE = sound("block.wine_rack.slide");
    /** Grapes, hops, cherries and tea picked off the plant; a wire strung for them; a piece cut out of a cheese. */
    public static final Supplier<SoundEvent> CROP_PICK = sound("block.crop.pick");
    public static final Supplier<SoundEvent> TRELLIS_WIRE_TIE = sound("block.trellis_wire.tie");
    public static final Supplier<SoundEvent> CHEESE_CUT = sound("block.cheese_wheel.cut");
    /** The Beer Tap's lever. */
    public static final Supplier<SoundEvent> BEER_TAP_PULL = sound("block.beer_tap.pull");
    /** Glasses clinked, and cups ({@link dev.nookcask.drink.Cheers}), each vessel at its own pitch. */
    public static final Supplier<SoundEvent> GLASS_CLINK = sound("item.glass.clink");
    public static final Supplier<SoundEvent> CUP_CLINK = sound("item.cup.clink");

    private DrinkSounds() {}

    static void init(IEventBus bus) {
        SOUNDS.register(bus);
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NookCask.id(name)));
    }
}
