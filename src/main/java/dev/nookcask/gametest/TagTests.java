package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.NookCask;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCrops;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The tags as groups to sort by, the same as other mods' (the user, 2026-12-25, of the whole series: 「一貫性と整合性が保たれて、他mod
 * とも互換性があり、仕分け時にちゃんと使いやすいタグ付けになってるか」): a common tag that holds a thing of ours has a name, for Nookworks'
 * Precision Sorter and the recipe viewers show it by that; what is in a kind's tag is in the whole's; and ours are where other
 * mods look for them. nook_pack's tools/series_tags.py holds all the series' files to one sheet; this holds ours in the game,
 * beside whatever Nookworks it runs with.
 */
final class TagTests {
    private TagTests() {}

    static void register() {
        test("tags_with_ours_in_them_have_a_name", TagTests::named);
        test("tags_of_a_kind_are_in_their_whole", TagTests::kindsInWholes);
        test("tags_hold_what_is_grown_drunk_and_eaten", TagTests::besideTheirKin);
        test("tags_hold_the_bar_in_every_wood", TagTests::everyWood);
    }

    /** The common tags whose things are each of some kind: nothing of ours lies in one of these alone. */
    private static final List<String> OF_KINDS = List.of("buckets", "crops", "drinks", "seeds");

    private static <T> List<T> ours(Registry<T> registry) {
        return registry.stream().filter(thing -> registry.getKey(thing).getNamespace().equals(NookCask.MODID)).toList();
    }

    private static <T> Set<T> members(Registry<T> registry, String id) {
        Set<T> out = new HashSet<>();
        registry.getTagOrEmpty(TagKey.create(registry.key(), Identifier.parse(id))).forEach(holder -> out.add(holder.value()));
        return out;
    }

    /** The common tags, by path, that hold {@code item}. */
    private static Set<String> common(Item item) {
        return BuiltInRegistries.ITEM.getTags().filter(tag -> tag.key().location().getNamespace().equals("c") && tag.stream().anyMatch(h -> h.value() == item))
                .map(tag -> tag.key().location().getPath()).collect(Collectors.toSet());
    }

    /**
     * Every common tag that holds ours has a name: one of our own in all eight languages, or NeoForge's or Nookworks'. No name of ours
     * is of a tag that holds nothing, and two item tags are called alike only if they hold the same: a thing's list would say one line twice.
     */
    private static void named(GameTestHelper helper) {
        Map<String, JsonObject> languages = new LinkedHashMap<>();
        AssetTests.LANGS.forEach(lang -> languages.put(lang, JsonParser.parseString(AssetTests.read("/assets/nookcask/lang/" + lang + ".json")).getAsJsonObject()));
        List<String> problems = new ArrayList<>();
        Map<String, Set<?>> there = new HashMap<>();
        Stream.of(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK, BuiltInRegistries.FLUID).forEach(registry -> named(registry, there, languages, problems));
        languages.forEach((lang, texts) -> {
            Map<String, String> said = new HashMap<>();
            texts.keySet().stream().filter(key -> key.startsWith("tag.")).forEach(key -> {
                if (!there.containsKey(key)) {
                    problems.add(lang + " names " + key + ", which holds nothing");
                    return;
                }
                String before = key.startsWith("tag.item.") ? said.putIfAbsent(texts.get(key).getAsString(), key) : null;
                if (before != null && !there.get(before).equals(there.get(key))) {
                    problems.add(lang + " calls " + before + " and " + key + " alike");
                }
            });
        });
        check(helper, there.size() > 100, "found only " + there.size() + " tags");
        check(helper, problems.isEmpty(), String.join(" | ", problems));
        helper.succeed();
    }

    private static <T> void named(Registry<T> registry, Map<String, Set<?>> there, Map<String, JsonObject> languages, List<String> problems) {
        Set<T> ours = new HashSet<>(ours(registry));
        registry.getTags().filter(tag -> tag.size() > 0).forEach(tag -> {
            String key = Tags.getTagTranslationKey(tag.key());
            Set<T> members = tag.stream().map(holder -> holder.value()).collect(Collectors.toSet());
            there.put(key, members);
            if (!tag.key().location().getNamespace().equals("c") || members.stream().noneMatch(ours::contains)) {
                return;
            }
            List<String> without = languages.entrySet().stream().filter(texts -> !texts.getValue().has(key)).map(Map.Entry::getKey).toList();
            if (without.size() == languages.size() ? !Language.getInstance().has(key) : !without.isEmpty()) {
                problems.add(key + " has no name in " + without);
            }
        });
    }

    /** What is in {@code c:drinks/tea} is in {@code c:drinks}; and what is in {@code c:drinks} is in one of its kinds. */
    private static void kindsInWholes(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Set<String> wholes = BuiltInRegistries.ITEM.getTags().map(tag -> tag.key().location()).filter(id -> id.getNamespace().equals("c"))
                .map(Identifier::getPath).collect(Collectors.toSet());
        for (Item item : ours(BuiltInRegistries.ITEM)) {
            Set<String> tags = common(item);
            for (String tag : tags) {
                String whole = tag.contains("/") ? tag.substring(0, tag.lastIndexOf('/')) : tag;
                if (wholes.contains(whole) && !tags.contains(whole)) {
                    problems.add(item + " is in #c:" + tag + " and not in #c:" + whole);
                }
            }
            for (String whole : OF_KINDS) {
                if (tags.contains(whole) && tags.stream().noneMatch(tag -> tag.startsWith(whole + "/"))) {
                    problems.add(item + " is in #c:" + whole + " and in none of its kinds");
                }
            }
        }
        check(helper, problems.isEmpty(), String.join(" | ", problems));
        helper.succeed();
    }

    /**
     * What our plants yield and what is sown are among the crops and seeds, by the names other mods have for them (tea's are
     * Croptopia's); all that is drunk is among the drinks and all that is eaten among the foods, as NeoForge says what those are.
     */
    private static void besideTheirKin(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Map<ItemLike, String> grown = new LinkedHashMap<>();
        grown.put(DrinkCrops.BARLEY_GRAIN, "crops/barley");
        grown.put(DrinkCrops.HOPS, "crops/hops");
        DrinkCrops.varieties().forEach(variety -> grown.put(variety.grapes(), "crops/grape"));
        grown.put(DrinkCrops.TEA_LEAVES, "crops/tea_leaves");
        grown.put(DrinkCrops.COFFEE_CHERRIES, "crops/coffee_cherries");
        grown.put(DrinkCrops.BARLEY_SEEDS, "seeds/barley");
        grown.put(DrinkCrops.TEA_SEEDS, "seeds/tea_leaves");
        grown.forEach((thing, tag) -> {
            if (!common(thing.asItem()).contains(tag)) {
                problems.add(thing.asItem() + " is not in #c:" + tag);
            }
        });
        int consumed = 0;
        for (Item item : ours(BuiltInRegistries.ITEM)) {
            Consumable consumable = item.components().get(DataComponents.CONSUMABLE);
            if (consumable != null) {
                consumed++;
                List<String> wanted = consumable.animation() == ItemUseAnimation.DRINK ? List.of("drinks", "drink_containing/bottle") : List.of("foods");
                if (!common(item).containsAll(wanted)) {
                    problems.add(item + " is not in #c:" + String.join(" and #c:", wanted));
                }
            }
        }
        check(helper, consumed > 15, "found only " + consumed + " things to eat and drink");
        same(problems, "the bottled drinks", DrinkBottling.bottled(), "nookcask:bottled_drinks");
        same(problems, "the empty bottles", DrinkBottling.empties(), "nookcask:empty_bottles");
        same(problems, "the cuttings", DrinkCrops.varieties().stream().map(DrinkCrops.Variety::cutting).toList(), "nookcask:grape_cuttings");
        check(helper, problems.isEmpty(), String.join(" | ", problems));
        helper.succeed();
    }

    /** Each piece of the bar is one group, block and item, in all its woods; and all of it is among Nookworks' furniture. */
    private static void everyWood(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        Set<Item> furniture = members(BuiltInRegistries.ITEM, "nookworks:furniture");
        Map<String, Map<String, ? extends DeferredBlock<?>>> bar = Map.of("bar_counters", DrinkBar.COUNTERS, "bar_stools", DrinkBar.STOOLS,
                "stemware_racks", DrinkBar.STEMWARE_RACKS, "back_bar_shelves", DrinkBar.BACK_BAR_SHELVES, "wine_racks", DrinkBar.WINE_RACKS);
        bar.forEach((group, pieces) -> {
            check(helper, pieces.size() == DrinkBar.WOODS.size(), group + " in " + pieces.size() + " woods");
            same(problems, group, pieces.values(), "nookcask:" + group);
            Set<Block> blocks = pieces.values().stream().map(DeferredBlock::get).collect(Collectors.toSet());
            if (!members(BuiltInRegistries.BLOCK, "nookcask:" + group).equals(blocks)) {
                problems.add("the block tag " + group + " holds other than its item tag");
            }
            if (!furniture.containsAll(members(BuiltInRegistries.ITEM, "nookcask:" + group))) {
                problems.add(group + " are not all in #nookworks:furniture");
            }
        });
        check(helper, problems.isEmpty(), String.join(" | ", problems));
        helper.succeed();
    }

    private static void same(List<String> problems, String what, Iterable<? extends ItemLike> things, String tag) {
        Set<Item> wanted = new HashSet<>();
        things.forEach(thing -> wanted.add(thing.asItem()));
        Set<Item> held = members(BuiltInRegistries.ITEM, tag);
        if (!held.equals(wanted)) {
            problems.add(what + " are " + wanted + ", and #" + tag + " holds " + held);
        }
    }
}
