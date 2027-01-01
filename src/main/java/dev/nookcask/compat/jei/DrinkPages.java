package dev.nookcask.compat.jei;

import java.util.ArrayList;
import java.util.stream.Stream;
import dev.nookcask.machine.Pouring;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bottling.Bottling;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Process;
import dev.nookcask.machine.ProcessMachineBlockEntity;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkTags;
import dev.nookworks.Decimals;
import dev.nookworks.compat.jei.CjkLines;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * What the JEI pages of the drink machines show, read from their tables - {@link DrinkRecipes}' data maps and the
 * bottling map ({@link Bottling}), synced to the client; the Samovar, Espresso Machine and Cocoa Pot, with one drink
 * each, from their own code - kept apart from JEI's own classes ({@link DrinkCategory},
 * {@link NookCaskJeiPlugin}), so the headless tests can check that every entry of every table has its page, and shows
 * what the machine does with it.
 */
public final class DrinkPages {
    /** {@code amount} mB of {@code fluid}, in its still form (what tanks hold). */
    public record Liquid(Fluid fluid, int amount) {}

    /** A slot: the items it turns through, or a liquid; {@code note} added to its tooltip (a chance, a rate), or null. */
    public record Slot(List<ItemStack> items, @Nullable Liquid liquid, @Nullable Component note) {
        static Slot of(List<ItemStack> items) {
            return new Slot(List.copyOf(items), null, null);
        }

        static Slot of(Holder<Item> item) {
            return of(List.of(new ItemStack(item)));
        }

        static Slot of(Fluid fluid, int amount) {
            return new Slot(List.of(), new Liquid(fluid, amount), null);
        }

        /** What holds the slot's liquid, as items: its bucket and its glass bottle; none for a slot of items. */
        public List<ItemStack> containers() {
            if (this.liquid == null) {
                return List.of();
            }
            return Stream.of(Pouring.filled(this.liquid.fluid(), true), Pouring.filled(this.liquid.fluid(), false))
                    .filter(held -> !held.isEmpty()).toList();
        }

        Slot noted(@Nullable Component note) {
            return new Slot(this.items, this.liquid, note);
        }
    }

    /** The flame under a page's arrow: none, heat the machine must stand over, fuel it burns itself, or either. */
    public enum Fire { NONE, UNDER, FUEL, EITHER }

    /**
     * One page: what goes in and what comes out; the ticks the work takes, or 0 for a machine worked by turns of its
     * handle; what heats it; the lines under it (how long, how many turns).
     */
    public record Page(List<Slot> inputs, List<Slot> outputs, int ticks, Fire fire, List<Component> lines) {
        Page(List<Slot> inputs, List<Slot> outputs, int ticks, boolean heat, List<Component> lines) {
            this(inputs, outputs, ticks, heat ? Fire.UNDER : Fire.NONE, lines);
        }

        /** Whether heat under it works it. */
        public boolean heat() {
            return this.fire == Fire.UNDER || this.fire == Fire.EITHER;
        }

        /** What its flame says of it first. */
        public Component wants() {
            return Component.translatable(this.fire == Fire.FUEL ? "nookcask.samovar.no_fuel" : this.fire == Fire.EITHER ? "nookcask.malt_kiln.no_heat" : "jei.nookcask.heat");
        }

        /**
         * Its lines as they are drawn {@code width} wide: one too long for that broken into two, as "Mashed, then boiled with the
         * hops" is in English - JEI cuts a line short at the page's edge.
         */
        public List<Component> rows(int width, ToIntFunction<String> measure) {
            return this.lines.stream().flatMap(line -> CjkLines.wrap(line.getString(), width, measure).lines()).<Component>map(Component::literal).toList();
        }
    }

    /** A machine's table: the id of its JEI page type, the machine, whether a Motor turns it, and its pages now. */
    public record Table(String id, Supplier<? extends ItemLike> machine, boolean cranked, Supplier<List<Page>> pages) {}

    private DrinkPages() {}

    /** Every machine's table, in the order of their lines: the winery, the brewery and distillery, the café, bottling. */
    public static List<Table> tables() {
        return List.of(
                new Table("crushing", DrinkMachines.CRUSHER_DESTEMMER_ITEM, true, DrinkPages::crushing),
                new Table("pressing", DrinkMachines.BASKET_PRESS_ITEM, true, DrinkPages::pressing),
                new Table("fermenting", DrinkMachines.FERMENTATION_TANK_ITEM, false, DrinkPages::fermenting),
                new Table("aging", DrinkMachines.OAK_CASK_ITEM, false, DrinkPages::aging),
                new Table("malting", DrinkMachines.MALT_KILN_ITEM, false, DrinkPages::malting),
                new Table("mashing", DrinkMachines.BREW_KETTLE_ITEM, false, DrinkPages::mashing),
                new Table("distilling", DrinkMachines.POT_STILL_ITEM, false, DrinkPages::distilling),
                new Table("filtering", DrinkMachines.CHARCOAL_FILTER_ITEM, false, DrinkPages::filtering),
                new Table("rolling", DrinkCafe.TEA_ROLLER_ITEM, true, DrinkPages::rolling),
                new Table("oxidizing", DrinkCafe.TEA_TRAY_ITEM, false, DrinkPages::oxidizing),
                new Table("roasting", DrinkCafe.COFFEE_ROASTER_ITEM, true, DrinkPages::roasting),
                new Table("tea", DrinkCafe.SAMOVAR_ITEM, false, DrinkPages::tea),
                new Table("coffee", DrinkCafe.COFFEE_MACHINE_ITEM, false, DrinkPages::coffee),
                new Table("cocoa", DrinkCafe.COCOA_POT_ITEM, false, DrinkPages::cocoa),
                new Table("bottling", DrinkBottling.BOTTLER_ITEM, true, DrinkPages::bottling));
    }

    /** The id of the table the machine with the screen {@code layout} works by: what a click on its arrow opens. */
    public static String table(DrinkLayout layout) {
        return switch (layout) {
            case CRUSHER_DESTEMMER -> "crushing";
            case BASKET_PRESS -> "pressing";
            case FERMENTATION_TANK -> "fermenting";
            case OAK_CASK -> "aging";
            case MALT_KILN -> "malting";
            case BREW_KETTLE -> "mashing";
            case POT_STILL -> "distilling";
            case CHARCOAL_FILTER -> "filtering";
            case TEA_ROLLER -> "rolling";
            case TEA_TRAY -> "oxidizing";
            case COFFEE_ROASTER -> "roasting";
            case SAMOVAR -> "tea";
            case COFFEE_MACHINE -> "coffee";
            case COCOA_POT -> "cocoa";
            case BOTTLER -> "bottling";
        };
    }

    // ---- the lines ----

    /** "12 s", "20 min": how long the work takes, from ticks (rounded, never 0). */
    static Component duration(int ticks) {
        int seconds = Math.max(1, (ticks + 10) / 20);
        return seconds >= 120 ? Component.translatable("jei.nookcask.minutes", seconds / 60)
                : Component.translatable("jei.nookcask.seconds", seconds);
    }

    /** How long a machine's work takes, by Nookworks' work time setting as it works here; leaves and casks take their own time. */
    static Component work(int ticks) {
        return duration(MachineTuning.time(ticks));
    }

    static Component turns(int turns) {
        return Component.translatable("jei.nookcask.turns", turns);
    }

    /** One of a thing for every {@code mb} mB: a byproduct made, hops or charcoal used up. */
    static Component per(int mb) {
        return Component.translatable("jei.nookcask.per", Decimals.grouped(mb));
    }

    static @Nullable Component chance(float chance) {
        return chance >= 1.0F ? null : Component.translatable("jei.nookcask.chance", String.format(Locale.ROOT, "%.0f%%", chance * 100));
    }

    // ---- the tables ----

    /** The Crusher-Destemmer: grapes into must, by turns of its handle. */
    public static List<Page> crushing() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.CRUSHING).forEach((r, items) -> pages.add(new Page(List.of(Slot.of(items)),
                List.of(Slot.of(r.fluid(), r.amount())), 0, false, List.of(turns(r.turns())))));
        return pages;
    }

    /** The Basket Press: grapes or skins into juice or wine, and the pomace it leaves (maybe). */
    public static List<Page> pressing() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.PRESSING).forEach((r, items) -> {
            List<Slot> outputs = new ArrayList<>(r.amount() > 0 ? List.of(Slot.of(r.fluid(), r.amount())) : List.of());
            r.leftover().filter(left -> r.chance() > 0).ifPresent(left -> outputs.add(Slot.of(left).noted(chance(r.chance()))));
            pages.add(new Page(List.of(Slot.of(items)), outputs, 0, false, List.of(turns(r.turns()))));
        });
        return pages;
    }

    /**
     * The Fermentation Tank: a liquid into another, and the skins red must leaves behind; its whole charge at once, a
     * full tank in up to {@link ProcessMachineBlockEntity#FULL_CHARGE_TIMES} times one batch's time.
     */
    public static List<Page> fermenting() {
        List<Page> pages = new ArrayList<>();
        eachLiquid(DrinkRecipes.FERMENTING, (fluid, r) -> {
            List<Slot> outputs = new ArrayList<>(List.of(Slot.of(r.fluid(), r.out())));
            // only the tank has a slot for what settles: the other liquid machines leave nothing behind
            r.byproduct().ifPresent(byproduct -> outputs.add(Slot.of(byproduct).noted(per(r.every()))));
            pages.add(new Page(List.of(Slot.of(fluid, r.in())), outputs, r.ticks(), false, List.of(work(r.ticks()),
                    Component.translatable("jei.nookcask.fermenting.whole", ProcessMachineBlockEntity.FULL_CHARGE_TIMES))));
        });
        return pages;
    }

    /** The Oak Cask: what is in it matures as a whole, however much there is, and is whisky by the cup. */
    public static List<Page> aging() {
        return process(DrinkRecipes.AGING, false, List.of(Component.translatable("jei.nookcask.aging.whole"),
                Component.translatable("jei.nookcask.aging.cups", Bottles.AMOUNT)));
    }

    /** The Pot Still, over heat. */
    public static List<Page> distilling() {
        return process(DrinkRecipes.DISTILLING, true, List.of());
    }

    /** The Charcoal Filter: a piece of charcoal from its hopper for every so much spirit let through. */
    public static List<Page> filtering() {
        List<ItemStack> charcoal = tagged(DrinkTags.FILTER_CHARCOAL);
        List<Page> pages = new ArrayList<>();
        eachLiquid(DrinkRecipes.FILTERING, (fluid, r) -> {
            List<Slot> inputs = new ArrayList<>(List.of(Slot.of(fluid, r.in())));
            if (!charcoal.isEmpty()) {
                inputs.add(Slot.of(charcoal).noted(per(CharcoalFilterBlockEntity.PER_CHARCOAL)));
            }
            pages.add(new Page(inputs, List.of(Slot.of(r.fluid(), r.out())), r.ticks(), false, List.of(work(r.ticks()))));
        });
        return pages;
    }

    /** The Malt Kiln: barley and water, over a fire of its own or heat under it, into malt. */
    public static List<Page> malting() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.MALTING).forEach((r, items) -> {
            List<Slot> inputs = new ArrayList<>(List.of(Slot.of(items)));
            if (r.water() > 0) {
                inputs.add(Slot.of(Fluids.WATER, r.water()));
            }
            pages.add(new Page(inputs, List.of(Slot.of(List.of(r.output()))), r.ticks(), Fire.EITHER, List.of(work(r.ticks()))));
        });
        return pages;
    }

    /**
     * The Brew Kettle: grist and water mashed over heat into wort - or, with hops in its basket, mashed and boiled with them
     * into hopped wort, a handful of hops for every so much: a page each, the hopped one saying the boil comes after.
     */
    public static List<Page> mashing() {
        List<ItemStack> hops = tagged(DrinkTags.HOPS);
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.MASHING).forEach((r, items) -> {
            List<Slot> inputs = new ArrayList<>(List.of(Slot.of(items)));
            if (r.water() > 0) {
                inputs.add(Slot.of(Fluids.WATER, r.water()));
            }
            boolean hopped = r.hopped().isPresent() && !hops.isEmpty();
            List<Component> plain = hopped ? List.of(work(r.ticks()), Component.translatable("jei.nookcask.mashing.no_hops"))
                    : List.of(work(r.ticks()));
            pages.add(new Page(inputs, List.of(Slot.of(r.fluid(false), r.amount())), r.ticks(), true, plain));
            if (hopped) {
                List<Slot> withHops = new ArrayList<>(inputs);
                withHops.add(Slot.of(hops).noted(per(BrewKettleBlockEntity.PER_HOPS)));
                pages.add(new Page(withHops, List.of(Slot.of(r.fluid(true), r.amount())), r.ticks(true), true,
                        List.of(work(r.ticks(true)), Component.translatable("jei.nookcask.mashing.boiled"))));
            }
        });
        return pages;
    }

    /** The Coffee Roaster: beans over heat, by turns of its crank. */
    public static List<Page> roasting() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.ROASTING).forEach((r, items) -> pages.add(new Page(List.of(Slot.of(items)),
                List.of(Slot.of(List.of(r.output()))), 0, true, List.of(turns(r.turns())))));
        return pages;
    }

    /** The Tea Roller: withered leaves into rolled ones, by turns of its handle. */
    public static List<Page> rolling() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.ROLLING).forEach((r, items) -> pages.add(new Page(List.of(Slot.of(items)),
                List.of(Slot.of(List.of(r.output()))), 0, false, List.of(turns(r.turns())))));
        return pages;
    }

    /** The Tea Tray: all that lies on it turning together, in the air. */
    public static List<Page> oxidizing() {
        List<Page> pages = new ArrayList<>();
        byEntry(DrinkRecipes.OXIDIZING).forEach((r, items) -> pages.add(new Page(List.of(Slot.of(items)),
                List.of(Slot.of(List.of(r.output()))), r.ticks(), false, List.of(duration(r.ticks()),
                        Component.translatable("jei.nookcask.oxidizing.whole", TeaTrayBlockEntity.HOLDS)))));
        return pages;
    }

    // the three that serve have one drink each, made by their own code, not from a table

    /** The Samovar: a spoonful of leaves and the urn's water into tea, over a fire of its own. */
    public static List<Page> tea() {
        return List.of(new Page(List.of(Slot.of(DrinkCafe.BLACK_TEA_LEAVES), Slot.of(Fluids.WATER, SamovarBlockEntity.PER_LEAVES)),
                List.of(Slot.of(DrinkLiquids.fluid(dev.nookcask.liquid.Liquid.BLACK_TEA), SamovarBlockEntity.PER_LEAVES)), SamovarBlockEntity.BREW, Fire.FUEL,
                List.of(work(SamovarBlockEntity.BREW))));
    }

    /** The Espresso Machine: a spoonful of ground coffee and a cup of water into a cup of coffee, on power. */
    public static List<Page> coffee() {
        return List.of(new Page(List.of(Slot.of(DrinkCafe.GROUND_COFFEE), Slot.of(Fluids.WATER, CupStand.CUP)),
                List.of(Slot.of(DrinkLiquids.fluid(dev.nookcask.liquid.Liquid.COFFEE), CupStand.CUP)), CoffeeMachineBlockEntity.BREW_TICKS, Fire.NONE,
                List.of(work(CoffeeMachineBlockEntity.BREW_TICKS), Component.translatable("jei.nookcask.power",
                        Decimals.grouped(CoffeeMachineBlockEntity.FE_PER_TICK * CoffeeMachineBlockEntity.BREW_TICKS)))));
    }

    /** The Cocoa Pot: cocoa powder, sugar and a cup of milk into a cup of hot cocoa, over heat. */
    public static List<Page> cocoa() {
        return List.of(new Page(List.of(Slot.of(DrinkCafe.COCOA_POWDER), Slot.of(List.of(new ItemStack(Items.SUGAR))),
                Slot.of(NeoForgeMod.MILK.get(), CupStand.CUP)), List.of(Slot.of(DrinkLiquids.fluid(dev.nookcask.liquid.Liquid.HOT_COCOA), CupStand.CUP)),
                CocoaPotBlockEntity.WHISK, Fire.UNDER, List.of(work(CocoaPotBlockEntity.WHISK))));
    }

    /** The Bottler: a bottle's worth of the drink, the empty bottle and what shuts it, by turns of its handle. */
    public static List<Page> bottling() {
        List<Page> pages = new ArrayList<>();
        eachLiquid(Bottling.MAP, (fluid, b) -> pages.add(new Page(
                List.of(Slot.of(fluid, b.amount()), Slot.of(b.bottle()), Slot.of(b.closure().items().map(ItemStack::new).toList())),
                List.of(Slot.of(b.result())), 0, false, List.of(turns(BottlerBlockEntity.TURNS)))));
        return pages;
    }

    // ---- reading the maps ----

    private static List<Page> process(DataMapType<Fluid, Process> type, boolean heat, List<Component> more) {
        List<Page> pages = new ArrayList<>();
        eachLiquid(type, (fluid, r) -> {
            List<Component> lines = new ArrayList<>(List.of(heat ? work(r.ticks()) : duration(r.ticks()))); // (the still; or the cask)
            lines.addAll(more);
            pages.add(new Page(List.of(Slot.of(fluid, r.in())), List.of(Slot.of(r.fluid(), r.out())), r.ticks(), heat, lines));
        });
        return pages;
    }

    /** Every item {@code type} has an entry for, gathered by the entry: the grapes of a tag on one page, turning through. */
    private static <T> Map<T, List<ItemStack>> byEntry(DataMapType<Item, T> type) {
        Map<T, List<ItemStack>> byEntry = new LinkedHashMap<>();
        BuiltInRegistries.ITEM.listElements().forEach(holder -> {
            T entry = holder.getData(type);
            if (entry != null) {
                byEntry.computeIfAbsent(entry, e -> new ArrayList<>()).add(new ItemStack(holder));
            }
        });
        return byEntry;
    }

    /** Every still liquid {@code type} has an entry for (a tag naming the flowing forms too gives no second page). */
    private static <T> void eachLiquid(DataMapType<Fluid, T> type, BiConsumer<Fluid, T> action) {
        BuiltInRegistries.FLUID.listElements().forEach(holder -> {
            Fluid fluid = holder.value();
            if (fluid != Fluids.EMPTY) {
                T entry = holder.getData(type);
                if (entry != null) {
                    action.accept(fluid, entry);
                }
            }
        });
    }

    private static List<ItemStack> tagged(TagKey<Item> tag) {
        List<ItemStack> items = new ArrayList<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> items.add(new ItemStack(holder)));
        return items;
    }
}
