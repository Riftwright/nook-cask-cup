package dev.nookcask.machine;

import java.util.ArrayList;
import java.util.List;

import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineLayout.Flow;

/**
 * Where everything sits on a drink machine's screen, one entry a machine (the user, 2026-12-20: 「機械類は必要に応じてちゃんと
 * GUIを作って、何が起きてるかを視覚的に理解できるようにしたらいいいと思う。特に、材料＋液体を入れなきゃいけないやつ」): in the bay of
 * Nookworks' machine screens and by its sizes ({@link MachineLayout}), from what goes in on the left, through the arrow
 * that fills as the work goes - a fire under it for a machine that wants heat, beside the slot of its fuel if it burns any -, to what comes out on the right; and for a
 * machine that pours, its cup at the end, as it stands under the spout. The menu builds its slots from it and the screen
 * draws from it.
 */
public enum DrinkLayout {
    CRUSHER_DESTEMMER(new Bay().in(0, 46, 37).arrow(74, 38).tank(0, 110, Flow.OUT)),
    BASKET_PRESS(new Bay().in(0, 30, 37).arrow(56, 38).out(1, 90, 37).tank(0, 124, Flow.OUT)),
    TEA_ROLLER(new Bay().in(0, 46, 37).arrow(74, 38).out(1, 110, 37)),
    TEA_TRAY(new Bay().in(0, 46, 37).arrow(74, 38).out(1, 110, 37)),
    FERMENTATION_TANK(new Bay().tank(0, 24, Flow.IN).arrow(48, 38).tank(1, 82, Flow.OUT).pour(104, 26).cup(1, 136, 25).out(0, 136, 49)),
    OAK_CASK(new Bay().tank(0, 46, Flow.IN).arrow(72, 38).makes(108, 37)),
    MALT_KILN(new Bay().tank(0, 24, Flow.IN).in(0, 50, 25).fuel(2, 50, 49).arrow(76, 30).fire(80, 52).out(1, 110, 37)),
    BREW_KETTLE(new Bay().tank(0, 22, Flow.IN).in(0, 48, 25).in(1, 48, 49).arrow(76, 30).fire(80, 52).tank(1, 112, Flow.OUT)),
    POT_STILL(new Bay().tank(0, 34, Flow.IN).arrow(62, 30).fire(66, 52).tank(2, 100, Flow.OUT).tank(1, 126, Flow.OUT)),
    CHARCOAL_FILTER(new Bay().tank(0, 44, Flow.IN).in(0, 78, 24).arrow(74, 48).tank(1, 114, Flow.OUT)),
    COFFEE_ROASTER(new Bay().in(0, 46, 37).arrow(74, 30).fire(78, 52).out(1, 110, 37)),
    SAMOVAR(new Bay().tank(0, 12, Flow.IN).in(1, 36, 25).fuel(0, 36, 49).arrow(60, 25).fire(64, 49).tank(1, 92, Flow.OUT).pour(111, 38).cup(2, 142, 37)),
    COFFEE_MACHINE(new Bay().tank(0, 24, Flow.IN).in(0, 46, 37).arrow(69, 38).tank(1, 98, Flow.OUT).pour(116, 31).cup(1, 146, 30).button(129, 53)),
    COCOA_POT(new Bay().tank(0, 12, Flow.IN).in(0, 36, 25).in(1, 36, 49).arrow(60, 25).fire(64, 49).tank(1, 92, Flow.OUT).pour(111, 38).cup(2, 142, 37)),
    BOTTLER(new Bay().tank(0, 24, Flow.IN).in(0, 50, 25).in(1, 50, 49).arrow(78, 38).out(2, 112, 37));

    /** What a slot is: what the machine is given, what it has made, or the cup under its spout. */
    public enum Kind {
        IN, OUT, CUP
    }

    /** One slot: the machine's, and an item's corner on the screen. */
    public record Spot(int slot, int x, int y, Kind kind) {}

    /** One tank's gauge: the machine's tank, and its left edge. */
    public record Gauge(int tank, int x, Flow flow) {}

    /** A part's corner on the screen; x below 0 for a machine without it. */
    public record At(int x, int y) {
        static final At NONE = new At(-1, -1);

        public boolean there() {
            return this.x >= 0;
        }
    }

    private static final class Bay {
        final List<Spot> spots = new ArrayList<>();
        final List<Gauge> gauges = new ArrayList<>();
        At arrow = At.NONE, fire = At.NONE, pour = At.NONE, button = At.NONE, makes = At.NONE;
        int fuel = -1;

        Bay in(int slot, int x, int y) {
            this.spots.add(new Spot(slot, x, y, Kind.IN));
            return this;
        }

        Bay fuel(int slot, int x, int y) {
            this.fuel = slot;
            return this.in(slot, x, y);
        }

        Bay out(int slot, int x, int y) {
            this.spots.add(new Spot(slot, x, y, Kind.OUT));
            return this;
        }

        Bay cup(int slot, int x, int y) {
            this.spots.add(new Spot(slot, x, y, Kind.CUP));
            return this;
        }

        Bay tank(int tank, int x, Flow flow) {
            this.gauges.add(new Gauge(tank, x, flow));
            return this;
        }

        Bay arrow(int x, int y) {
            this.arrow = new At(x, y);
            return this;
        }

        Bay fire(int x, int y) {
            this.fire = new At(x, y);
            return this;
        }

        Bay pour(int x, int y) {
            this.pour = new At(x, y);
            return this;
        }

        Bay button(int x, int y) {
            this.button = new At(x, y);
            return this;
        }

        Bay makes(int x, int y) {
            this.makes = new At(x, y);
            return this;
        }
    }

    private final List<Spot> spots;
    private final List<Gauge> gauges;
    private final At arrow;
    private final At fire;
    private final At pour;
    private final At button;
    private final At makes;
    private final int fuel;

    DrinkLayout(Bay bay) {
        this.spots = List.copyOf(bay.spots);
        this.gauges = List.copyOf(bay.gauges);
        this.arrow = bay.arrow;
        this.fire = bay.fire;
        this.pour = bay.pour;
        this.button = bay.button;
        this.makes = bay.makes;
        this.fuel = bay.fuel;
    }

    public List<Spot> spots() {
        return this.spots;
    }

    public List<Gauge> gauges() {
        return this.gauges;
    }

    /** The arrow that fills as the work goes. */
    public At arrow() {
        return this.arrow;
    }

    /** The fire, lit while there is heat. */
    public At fire() {
        return this.fire;
    }

    /** The machine's slot of fuel for a fire of its own, or -1. */
    public int fuel() {
        return this.fuel;
    }

    /** The arrow from its tank to the cup, filling as the cup is poured. */
    public At pour() {
        return this.pour;
    }

    /** The button that pours or brews a cup. */
    public At button() {
        return this.button;
    }

    /** Where what a cask is becoming is shown, faded. */
    public At makes() {
        return this.makes;
    }

    /** How many slots the machine has, as far as its screen shows them. */
    public int slots() {
        return this.spots.stream().mapToInt(spot -> spot.slot() + 1).max().orElse(0);
    }

    public static DrinkLayout byId(int id) {
        return values()[Math.clamp(id, 0, values().length - 1)];
    }
}
