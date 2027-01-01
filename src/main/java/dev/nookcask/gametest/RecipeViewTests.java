package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.bottling.Bottling;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.compat.jei.DrinkPages;
import dev.nookcask.compat.jei.DrinkPages.Page;
import dev.nookcask.compat.jei.DrinkPages.Slot;
import dev.nookcask.compat.jei.DrinkPages.Table;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkTags;
import dev.nookworks.Decimals;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * What a recipe viewer is shown of the drink machines (review r1, finding 15: none of their tables could be looked up).
 * JEI itself is not in the headless run, so these test what its pages are made from ({@link DrinkPages}) and what lets
 * them be made on a client: every table is synced, every entry of every table has its page, and a page shows what the
 * machine does - amounts, byproducts and their rate, the time or turns, heat, hops and charcoal. And the bottling map's
 * amount follows the bottled drink's servings, so a datapack cannot put the two out of step (finding 20).
 */
final class RecipeViewTests {
    private RecipeViewTests() {}

    static void register() {
        test("recipe_view_every_table_is_synced", RecipeViewTests::synced);
        test("recipe_view_every_entry_has_its_page", RecipeViewTests::everyEntry);
        test("recipe_view_pages_show_what_the_machines_do", RecipeViewTests::whatTheyShow);
        test("bottling_amount_follows_the_servings", RecipeViewTests::amountFollowsServings);
        test("recipe_view_the_recipe_book_learns_every_recipe", RecipeViewTests::unlocks);
        test("recipe_view_nothing_of_ours_is_a_dead_end", RecipeViewTests::noDeadEnds);
        test("recipe_view_japanese_and_chinese_pages_come_in_lines", RecipeViewTests::infoLines);
        test("recipe_view_a_line_too_long_takes_two", RecipeViewTests::rows);
    }

    /**
     * Every item of ours looked up in a recipe viewer leads somewhere: it is crafted, comes out of a machine (a liquid's
     * bucket and bottle by the liquid's page), out of the Hand Quern or off a drying line, out of the Sifter, or has a page
     * that says how it is had. (2026-12-14: buckets and bottles, every crop and every seedling showed nothing at all.)
     */
    private static void noDeadEnds(GameTestHelper helper) {
        java.util.Set<Item> led = new java.util.HashSet<>();
        var shown = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(helper.getLevel());
        helper.getLevel().getServer().getRecipeManager().getRecipes().forEach(recipe -> recipe.value().display().forEach(display ->
                display.result().resolveForStacks(shown).forEach(stack -> led.add(stack.getItem()))));
        DrinkPages.tables().forEach(table -> table.pages().get().forEach(page -> page.outputs().forEach(slot -> {
            slot.items().forEach(stack -> led.add(stack.getItem()));
            slot.containers().forEach(stack -> led.add(stack.getItem()));
        })));
        dev.nookcask.compat.jei.InfoPages.each((item, text) -> led.add(item.asItem()));
        dev.nookworks.machine.LootSummaries.collect(helper.getLevel().getServer()).values()
                .forEach(drops -> drops.forEach(drop -> led.add(drop.stack().getItem())));
        for (String map : List.of("drying", "milling")) {
            try (var in = RecipeViewTests.class.getResourceAsStream("/data/nookworks/data_maps/item/" + map + ".json")) {
                JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject()
                        .getAsJsonObject("values").entrySet().forEach(entry -> led.add(BuiltInRegistries.ITEM.getValue(
                                net.minecraft.resources.Identifier.parse(entry.getValue().getAsJsonObject().get("result").getAsString()))));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        // what is cooked in Nookworks' Iron Pot has its page there
        helper.getLevel().getServer().getRecipeManager().getRecipes().stream().map(recipe -> recipe.value())
                .filter(dev.nookworks.cooking.PotRecipe.class::isInstance).map(dev.nookworks.cooking.PotRecipe.class::cast)
                .forEach(pot -> led.add(pot.result().item().value()));
        led.add(DrinkCrops.CORK_OAK_LEAVES.asItem()); // cut with shears off the tree, as any leaves: vanilla's show nothing either
        List<String> dead = BuiltInRegistries.ITEM.entrySet().stream()
                .filter(entry -> entry.getKey().identifier().getNamespace().equals(dev.nookcask.NookCask.MODID) && !led.contains(entry.getValue()))
                .map(entry -> entry.getKey().identifier().getPath()).sorted().toList();
        check(helper, dead.isEmpty(), "looked up, these show nothing: " + dead);
        helper.succeed();
    }

    /**
     * The recipe book shows a recipe once an advancement has unlocked it: every crafting recipe of ours has one
     * (tools/gen_recipe_unlocks.py). Until 2026-12-14 none had, and a player without JEI never saw a machine's recipe.
     */
    private static void unlocks(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        java.util.Set<net.minecraft.resources.Identifier> unlocked = new java.util.HashSet<>();
        server.getAdvancements().getAllAdvancements().forEach(a -> a.value().rewards().recipes().forEach(key -> unlocked.add(key.identifier())));
        List<String> missing = server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> !(recipe.value() instanceof dev.nookworks.cooking.PotRecipe)) // cooked in a pot, which has no recipe book
                .map(recipe -> recipe.id().identifier())
                .filter(id -> id.getNamespace().equals(dev.nookcask.NookCask.MODID)).filter(id -> !unlocked.contains(id)).map(Object::toString).toList();
        long ours = server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.id().identifier().getNamespace().equals(dev.nookcask.NookCask.MODID)).count();
        check(helper, ours > 50 && missing.isEmpty(), ours + " recipes; never unlocked in the recipe book: " + missing);
        // the info pages' texts are there
        com.google.gson.JsonObject english;
        try (var in = RecipeViewTests.class.getResourceAsStream("/assets/nookcask/lang/en_us.json")) {
            english = JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        dev.nookcask.compat.jei.InfoPages.each((item, text) -> {
            String key = ((net.minecraft.network.chat.contents.TranslatableContents) text.getContents()).getKey();
            check(helper, english.has(key), item.asItem() + ": no text " + key);
        });
        helper.succeed();
    }

    /** A page's line too long for it is drawn in two, whole: JEI cuts what runs over (the kettle's, in English; 2026-12-22). */
    private static void rows(GameTestHelper helper) {
        java.util.function.ToIntFunction<String> measure = line -> 6 * line.length();
        int broken = 0;
        for (Table table : DrinkPages.tables()) {
            for (Page page : table.pages().get()) {
                List<String> rows = page.rows(148, measure).stream().map(net.minecraft.network.chat.Component::getString).toList();
                List<String> lines = page.lines().stream().map(net.minecraft.network.chat.Component::getString).toList();
                check(helper, rows.stream().allMatch(row -> measure.applyAsInt(row) <= 148) && String.join(" ", rows).equals(String.join(" ", lines)),
                        table.id() + ": " + lines + " drawn as " + rows);
                broken += rows.size() - lines.size();
            }
        }
        check(helper, broken > 0, "a line of the kettle's runs over");
        helper.succeed();
    }

    /**
     * The information pages in Japanese and Chinese, which have no spaces to break at, reach JEI in lines that fit its page:
     * JEI ended every line of theirs in a "-" (seen in the game, 2026-12-22). The others reach it as they are.
     */
    private static void infoLines(GameTestHelper helper) {
        java.util.function.ToIntFunction<String> measure = line -> line.codePoints().map(c -> c < 0x2000 ? 6 : 9).sum();
        for (String language : new String[] {"ja_jp", "zh_cn", "zh_tw", "en_us", "ko_kr"}) {
            com.google.gson.JsonObject texts;
            try (var in = RecipeViewTests.class.getResourceAsStream("/assets/nookcask/lang/" + language + ".json")) {
                texts = JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            boolean spaced = language.equals("en_us") || language.equals("ko_kr");
            for (String key : texts.keySet()) {
                if (!key.startsWith("jei.nookcask.info.")) {
                    continue;
                }
                String text = texts.get(key).getAsString();
                String shown = dev.nookcask.compat.jei.InfoPages.fitted(net.minecraft.network.chat.Component.literal(text), 152, measure).getString();
                check(helper, shown.replace("\n", "").replace(" ", "").equals(text.replace(" ", "")), language + " " + key + ": nothing added or lost: " + shown);
                check(helper, spaced ? shown.equals(text) : shown.lines().allMatch(line -> measure.applyAsInt(line) <= 152),
                        language + " " + key + ": " + shown);
            }
        }
        helper.succeed();
    }

    /** The pages of the machines that serve one drink of their own, from no table. */
    private static final java.util.Set<String> SERVED = java.util.Set.of("tea", "coffee", "cocoa");

    /** Every table of ours, by its page's id. */
    private static Map<String, DataMapType<?, ?>> maps() {
        return Map.ofEntries(Map.entry("crushing", DrinkRecipes.CRUSHING),
                Map.entry("pressing", DrinkRecipes.PRESSING),
                Map.entry("malting", DrinkRecipes.MALTING),
                Map.entry("rolling", DrinkRecipes.ROLLING),
                Map.entry("oxidizing", DrinkRecipes.OXIDIZING),
                Map.entry("roasting", DrinkRecipes.ROASTING),
                Map.entry("mashing", DrinkRecipes.MASHING),
                Map.entry("fermenting", DrinkRecipes.FERMENTING),
                Map.entry("aging", DrinkRecipes.AGING),
                Map.entry("distilling", DrinkRecipes.DISTILLING),
                Map.entry("filtering", DrinkRecipes.FILTERING),
                Map.entry("bottling", Bottling.MAP));
    }

    /**
     * Synced to the client (not required of it: a client without the add-on is no matter), and each entry the server has
     * goes there and back through the sync's codec as it was: else a client's Bottler knows nothing (no arm swing) and a
     * recipe viewer on a server is empty.
     */
    private static void synced(GameTestHelper helper) {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        check(helper, maps().keySet().stream().allMatch(id -> DrinkPages.tables().stream().anyMatch(table -> table.id().equals(id))),
                "a page for every table");
        maps().forEach((id, map) -> {
            check(helper, map.networkCodec() != null && !map.mandatorySync(), id + " is synced, and not required of a client");
            roundTrip(helper, ops, id, map);
        });
        helper.succeed();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void roundTrip(GameTestHelper helper, RegistryOps<Tag> ops, String id, DataMapType map) {
        Registry registry = onItems(map) ? BuiltInRegistries.ITEM : BuiltInRegistries.FLUID;
        Map<?, ?> entries = registry.getDataMap(map);
        check(helper, !entries.isEmpty(), id + " has entries");
        entries.forEach((key, value) -> {
            Object back = map.networkCodec().encodeStart(ops, value).flatMap(tag -> map.networkCodec().parse(ops, tag)).getOrThrow();
            check(helper, same(value, back), id + ": " + key + " comes back as it went: " + back);
        });
    }

    /** Equal, or for a bottling (whose closure, an Ingredient, is not compared by value) equal part by part. */
    private static boolean same(Object a, Object b) {
        if (a instanceof Bottling x && b instanceof Bottling y) {
            return x.bottle().equals(y.bottle()) && x.result().equals(y.result()) && x.amount() == y.amount()
                    && x.closure().items().toList().equals(y.closure().items().toList());
        }
        return a.equals(b);
    }

    private static boolean onItems(DataMapType<?, ?> map) {
        return map.registryKey().equals(Registries.ITEM);
    }

    @SuppressWarnings("unchecked")
    private static void everyEntry(GameTestHelper helper) {
        for (Table table : DrinkPages.tables()) {
            List<Page> pages = table.pages().get();
            check(helper, !pages.isEmpty(), table.id() + " has pages");
            DataMapType<?, ?> map = maps().get(table.id());
            check(helper, map != null || SERVED.contains(table.id()), table.id() + " reads one of our tables");
            if (map == null) {
                check(helper, pages.size() == 1, table.id() + ": the one drink it makes");
            } else if (onItems(map)) {
                DataMapType<Item, ?> items = (DataMapType<Item, ?>) map;
                BuiltInRegistries.ITEM.listElements().filter(h -> h.getData(items) != null).forEach(h -> check(helper,
                        pages.stream().anyMatch(page -> holds(page.inputs().get(0), s -> s.is(h.value()))),
                        table.id() + ": " + h.getRegisteredName() + " has a page"));
            } else {
                DataMapType<Fluid, ?> liquids = (DataMapType<Fluid, ?>) map;
                BuiltInRegistries.FLUID.listElements().filter(h -> h.value() != Fluids.EMPTY && h.getData(liquids) != null)
                        .forEach(h -> check(helper, pages.stream().filter(page -> liquid(page.inputs().get(0)) == h.value()).count() == 1,
                                table.id() + ": " + h.getRegisteredName() + " has one page"));
            }
            for (Page page : pages) {
                check(helper, !page.inputs().isEmpty() && !page.outputs().isEmpty() && !page.lines().isEmpty(),
                        table.id() + ": every page has what goes in, what comes out and how long: " + page);
                check(helper, (page.ticks() == 0) == table.cranked(), table.id() + ": turned by a handle, or timed, as its machine is");
            }
        }
        // a grain of the mashing table has its plain page and its hopped page
        long grist = DrinkPages.mashing().stream().filter(page -> holds(page.inputs().get(0), s -> s.is(DrinkMachines.MALT_GRIST.get()))).count();
        check(helper, grist == 2, "malt grist has a page with hops and one without: " + grist);
        helper.succeed();
    }

    private static void whatTheyShow(GameTestHelper helper) {
        // the Pot Still, run twice: wash to low wines, low wines to new make, over heat
        Page still = only(helper, DrinkPages.distilling(), Liquid.WASH);
        check(helper, amount(still.inputs().get(0)) == 750 && liquid(still.outputs().get(0)) == fluid(Liquid.LOW_WINES)
                && amount(still.outputs().get(0)) == 375 && still.heat() && still.ticks() == 300 && says(still, "jei.nookcask.seconds", 15),
                "the still's first run: 750 mB wash to 375 mB low wines in 15 s over heat");
        Page second = only(helper, DrinkPages.distilling(), Liquid.LOW_WINES);
        check(helper, amount(second.inputs().get(0)) == 375 && liquid(second.outputs().get(0)) == fluid(Liquid.NEW_MAKE)
                && amount(second.outputs().get(0)) == 250 && second.heat(), "its second: 375 mB low wines to 250 mB new make");
        // the Oak Cask: three days in the wood is an hour, the whole cask at once
        Page cask = only(helper, DrinkPages.aging(), Liquid.NEW_MAKE);
        check(helper, liquid(cask.outputs().get(0)) == fluid(Liquid.WHISKY) && !cask.heat() && says(cask, "jei.nookcask.minutes", 60)
                && says(cask, "jei.nookcask.aging.whole"), "the cask: new make to whisky in an hour, however much");
        // the Fermentation Tank: red must leaves its skins, one for every bucket; juice leaves nothing
        Page red = only(helper, DrinkPages.fermenting(), Liquid.RED_MUST);
        check(helper, red.outputs().size() == 2 && liquid(red.outputs().get(0)) == fluid(Liquid.RED_WINE)
                && red.outputs().get(1).items().getFirst().is(DrinkMachines.FERMENTED_POMACE.get())
                && noted(red.outputs().get(1), "jei.nookcask.per", Decimals.grouped(1_000)), "red must: wine, and a skin for every 1000 mB");
        check(helper, only(helper, DrinkPages.fermenting(), Liquid.GRAPE_JUICE).outputs().size() == 1, "grape juice leaves nothing");
        // the Charcoal Filter: a piece of charcoal for every bucket, no heat
        Page filter = only(helper, DrinkPages.filtering(), Liquid.NEW_MAKE);
        check(helper, filter.inputs().size() == 2 && holds(filter.inputs().get(1), s -> s.is(DrinkTags.FILTER_CHARCOAL))
                && noted(filter.inputs().get(1), "jei.nookcask.per", Decimals.grouped(CharcoalFilterBlockEntity.PER_CHARCOAL)) && !filter.heat()
                && liquid(filter.outputs().get(0)) == fluid(Liquid.VODKA), "the filter: new make and charcoal to vodka");
        // the Brew Kettle: malt and water over heat; hops, a handful for every bucket, make it hopped
        List<Page> kettle = DrinkPages.mashing();
        Page plain = kettle.stream().filter(page -> liquid(page.outputs().get(0)) == fluid(Liquid.WORT)).findFirst().orElseThrow();
        Page hopped = kettle.stream().filter(page -> liquid(page.outputs().get(0)) == fluid(Liquid.HOPPED_WORT)).findFirst().orElseThrow();
        check(helper, plain.heat() && plain.inputs().size() == 2 && liquid(plain.inputs().get(1)) == Fluids.WATER
                && amount(plain.inputs().get(1)) == 250 && amount(plain.outputs().get(0)) == 250 && says(plain, "jei.nookcask.mashing.no_hops"),
                "plain wort: malt and 250 mB water to 250 mB wort, with no hops in it");
        check(helper, hopped.inputs().size() == 3 && holds(hopped.inputs().get(2), s -> s.is(DrinkCrops.HOPS.get()))
                && noted(hopped.inputs().get(2), "jei.nookcask.per", Decimals.grouped(BrewKettleBlockEntity.PER_HOPS))
                && !says(hopped, "jei.nookcask.mashing.no_hops") && says(hopped, "jei.nookcask.mashing.boiled")
                && hopped.ticks() == plain.ticks() + 80, "hopped wort: with hops, one for every 1000 mB, mashed then boiled");
        // the Malt Kiln: barley and water over its own fire or heat under it, in its time
        Page kiln = DrinkPages.malting().getFirst();
        check(helper, kiln.heat() && kiln.fire() == DrinkPages.Fire.EITHER && kiln.ticks() == 100 && liquid(kiln.inputs().get(1)) == Fluids.WATER && amount(kiln.inputs().get(1)) == 100
                && kiln.outputs().get(0).items().getFirst().is(DrinkMachines.MALT.get()), "the kiln: barley and 100 mB water to malt");
        // the Basket Press: white grapes give juice, and pomace half the time; fermented skins always
        Page white = DrinkPages.pressing().stream().filter(page -> holds(page.inputs().get(0), s -> s.is(DrinkTags.WHITE_GRAPES)))
                .findFirst().orElseThrow();
        check(helper, liquid(white.outputs().get(0)) == fluid(Liquid.GRAPE_JUICE) && amount(white.outputs().get(0)) == 250
                && noted(white.outputs().get(1), "jei.nookcask.chance", "50%") && says(white, "jei.nookcask.turns", 6),
                "white grapes: 250 mB juice and a 50% chance of pomace, 6 turns");
        Page skins = DrinkPages.pressing().stream().filter(page -> holds(page.inputs().get(0), s -> s.is(DrinkMachines.FERMENTED_POMACE.get())))
                .findFirst().orElseThrow();
        check(helper, skins.outputs().get(1).note() == null, "fermented skins always leave pomace: no chance to say");
        // the Coffee Roaster: turns of its crank, over heat
        Page roast = DrinkPages.roasting().stream().filter(page -> holds(page.inputs().get(0), s -> s.is(DrinkCafe.GREEN_COFFEE_BEANS.get())))
                .findFirst().orElseThrow();
        check(helper, roast.heat() && roast.ticks() == 0 && says(roast, "jei.nookcask.turns", 6)
                && roast.outputs().get(0).items().getFirst().is(DrinkCafe.ROASTED_COFFEE_BEANS.get()), "the roaster: 6 turns over heat");
        // the three that serve (until 2026-12-14 nothing told how tea, coffee and cocoa are made): what one brew takes
        Page tea = DrinkPages.tea().getFirst();
        check(helper, holds(tea.inputs().get(0), s -> s.is(DrinkCafe.BLACK_TEA_LEAVES.get())) && liquid(tea.inputs().get(1)) == Fluids.WATER
                && amount(tea.inputs().get(1)) == 500 && liquid(tea.outputs().get(0)) == fluid(Liquid.BLACK_TEA)
                && amount(tea.outputs().get(0)) == 500 && tea.fire() == DrinkPages.Fire.FUEL && !tea.heat(),
                "the Samovar: leaves and 500 mB water to 500 mB tea, over its own fuel");
        Page coffee = DrinkPages.coffee().getFirst();
        check(helper, holds(coffee.inputs().get(0), s -> s.is(DrinkCafe.GROUND_COFFEE.get())) && amount(coffee.inputs().get(1)) == 250
                && liquid(coffee.outputs().get(0)) == fluid(Liquid.COFFEE) && says(coffee, "jei.nookcask.power", Decimals.grouped(1_800)),
                "the Espresso Machine: ground coffee and a cup of water to a cup of coffee, 1800 FE");
        Page cocoa = DrinkPages.cocoa().getFirst();
        check(helper, cocoa.inputs().size() == 3 && dev.nookcask.cafe.CocoaPotBlockEntity.milk(liquid(cocoa.inputs().get(2)))
                && liquid(cocoa.outputs().get(0)) == fluid(Liquid.HOT_COCOA) && cocoa.heat(),
                "the Cocoa Pot: cocoa powder, sugar and milk to hot cocoa, over heat");
        // the Bottler: a bottle's worth, the bottle and its cork, by its handle's turns
        Page wine = only(helper, DrinkPages.bottling(), Liquid.RED_WINE);
        check(helper, amount(wine.inputs().get(0)) == 750 && holds(wine.inputs().get(1), s -> s.is(DrinkBottling.EMPTY_WINE_BOTTLE.get()))
                && holds(wine.inputs().get(2), s -> s.is(DrinkBottling.CORK.get()))
                && wine.outputs().get(0).items().getFirst().is(DrinkBottling.BOTTLED_RED_WINE.get())
                && says(wine, "jei.nookcask.turns", BottlerBlockEntity.TURNS), "the bottler: 750 mB of red wine, a wine bottle and a cork");
        helper.succeed();
    }

    /**
     * A bottled drink of ours holds its glasses: an entry for it may leave the amount out (it is filled in), and one that
     * names another is refused; anything else needs an amount of its own.
     */
    private static void amountFollowsServings(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        DataResult<Bottling> left = parse(ops, "nookcask:bottled_red_wine", null);
        check(helper, left.isSuccess() && left.getOrThrow().amount() == 3 * BottledDrinkItem.GLASS, "left out, a wine bottle's amount is its three glasses");
        check(helper, parse(ops, "nookcask:bottled_red_wine", 750).isSuccess(), "the amount it holds is taken");
        check(helper, parse(ops, "nookcask:bottled_red_wine", 1_000).isError(), "a litre into a bottle of three glasses is refused");
        check(helper, parse(ops, "nookcask:bottled_beer", 750).isError(), "nor three glasses into a bottle of one");
        check(helper, parse(ops, "minecraft:honey_bottle", null).isError(), "another mod's result needs its amount");
        check(helper, parse(ops, "minecraft:honey_bottle", 333).getOrThrow().amount() == 333, "and has the amount it is given");
        for (var item : DrinkBottling.bottled()) {
            Bottling bottling = Bottling.of(DrinkLiquids.fluid(item.get().liquid()));
            check(helper, bottling != null && bottling.amount() == Bottling.holds(bottling.result()),
                    item.getId() + ": the loaded map's amount is what the bottle holds");
        }
        helper.succeed();
    }

    private static DataResult<Bottling> parse(RegistryOps<JsonElement> ops, String result, @Nullable Integer amount) {
        String json = "{\"bottle\": \"nookcask:empty_wine_bottle\", \"closure\": \"nookcask:cork\", \"result\": \"" + result + "\""
                + (amount == null ? "" : ", \"amount\": " + amount) + "}";
        return Bottling.CODEC.parse(ops, JsonParser.parseString(json));
    }

    // ---- reading pages ----

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    /** The one page whose first input is {@code liquid}. */
    private static Page only(GameTestHelper helper, List<Page> pages, Liquid liquid) {
        List<Page> found = pages.stream().filter(page -> liquid(page.inputs().get(0)) == fluid(liquid)).toList();
        check(helper, found.size() == 1, liquid + " has one page: " + found.size());
        return found.getFirst();
    }

    private static @Nullable Fluid liquid(Slot slot) {
        return slot.liquid() == null ? null : slot.liquid().fluid();
    }

    private static int amount(Slot slot) {
        return slot.liquid() == null ? -1 : slot.liquid().amount();
    }

    private static boolean holds(Slot slot, Predicate<ItemStack> test) {
        return slot.items().stream().anyMatch(test);
    }

    /** Whether {@code text} is the line {@code key}, with {@code args} if any are given. */
    private static boolean is(@Nullable Component text, String key, Object... args) {
        if (text == null || !(text.getContents() instanceof TranslatableContents contents) || !contents.getKey().equals(key)) {
            return false;
        }
        return args.length == 0 || List.of(args).equals(List.of(contents.getArgs()));
    }

    private static boolean says(Page page, String key, Object... args) {
        return page.lines().stream().anyMatch(line -> is(line, key, args));
    }

    private static boolean noted(Slot slot, String key, Object... args) {
        return is(slot.note(), key, args);
    }
}
