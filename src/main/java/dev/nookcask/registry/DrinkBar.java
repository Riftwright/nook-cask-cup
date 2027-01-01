package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.BLOCK_ENTITY_TYPES;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.bar.BackBarShelfBlock;
import dev.nookcask.bar.BackBarShelfBlockEntity;
import dev.nookcask.bar.BarCounterBlock;
import dev.nookcask.bar.BarStoolBlock;
import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bar.KegBlock;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.StemwareRackBlockEntity;
import dev.nookcask.bar.TeapotBlock;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.bar.TeapotItem;
import dev.nookcask.bar.WineRackBlock;
import dev.nookcask.bar.WineRackBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The bar and the café (the user, 2026-12-08: 「バー家具」「カフェとか」「オシャレなアイテムたくさん欲しい」, and the stemware rack
 * by name: 「ワイングラス逆さまにしてはめるレール」): the furniture the drinks are served at, in the woods a bar is fitted
 * out in. Models from tools/models/gen_bar.py, names from tools/lang_bar.py.
 */
public final class DrinkBar {
    /**
     * The woods each piece comes in: every one of vanilla's, in the order Nookworks lists them for its own furniture, and
     * Nookworks' Dawnwood (the user, 2026-12-14: 「全部の木にする」; it was five before). Models name the wood's planks and
     * stripped log; nothing is drawn per wood. A new wood of vanilla's fails {@code bar_comes_in_every_wood}.
     */
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
            "cherry", "pale_oak", "poplar", "crimson", "warped", "bamboo", "dawnwood");

    /** What slides into a Stemware Rack: a glass with a stem and a foot to hang it by (Nookworks' Wine Glass). */
    public static final TagKey<Item> STEMWARE = TagKey.create(Registries.ITEM, NookCask.id("stemware"));

    public static final Map<String, DeferredBlock<BarCounterBlock>> COUNTERS = byWood("bar_counter",
            p -> new BarCounterBlock(p), p -> p.strength(2.0F, 3.0F).noOcclusion());
    public static final Map<String, DeferredBlock<BarStoolBlock>> STOOLS = byWood("bar_stool",
            p -> new BarStoolBlock(p), p -> p.strength(1.5F).noOcclusion());
    public static final Map<String, DeferredBlock<StemwareRackBlock>> STEMWARE_RACKS = byWood("stemware_rack",
            p -> new StemwareRackBlock(p), p -> p.strength(1.0F).noOcclusion());
    public static final Map<String, DeferredBlock<BackBarShelfBlock>> BACK_BAR_SHELVES = byWood("back_bar_shelf",
            p -> new BackBarShelfBlock(p), p -> p.strength(1.5F).noOcclusion());
    public static final Map<String, DeferredBlock<WineRackBlock>> WINE_RACKS = byWood("wine_rack",
            p -> new WineRackBlock(p), p -> p.strength(1.5F).noOcclusion());

    /** A cask under the counter, and the beer engine on the counter that draws from it. */
    public static final DeferredBlock<KegBlock> KEG = BLOCKS.registerBlock("keg", KegBlock::new,
            p -> DrinkMachines.keeper(p, 2.0F).mapColor(MapColor.PODZOL).instrument(NoteBlockInstrument.BASS).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final DeferredBlock<BeerTapBlock> BEER_TAP = BLOCKS.registerBlock("beer_tap", BeerTapBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(1.0F).sound(BlockSoundSets.WOOD).noOcclusion().pushReaction(PushReaction.POPPED));

    /** A china teapot, gold-banded as the Tea Cups are: an item that pours, set down on a table when sneaking. */
    public static final DeferredBlock<TeapotBlock> TEAPOT = BLOCKS.registerBlock("teapot", TeapotBlock::new,
            p -> p.mapColor(MapColor.SNOW).strength(0.3F).sound(BlockSoundSets.DECORATED_POT).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredItem<TeapotItem> TEAPOT_ITEM = ITEMS.registerItem("teapot", p -> new TeapotItem(TEAPOT.get(), p),
            p -> p.stacksTo(1).useBlockDescriptionPrefix());

    public static final Supplier<BlockEntityType<StemwareRackBlockEntity>> STEMWARE_RACK_ENTITY = BLOCK_ENTITY_TYPES.register(
            "stemware_rack", () -> new BlockEntityType<>(StemwareRackBlockEntity::new, blocks(STEMWARE_RACKS)));
    public static final Supplier<BlockEntityType<BackBarShelfBlockEntity>> BACK_BAR_SHELF_ENTITY = BLOCK_ENTITY_TYPES.register(
            "back_bar_shelf", () -> new BlockEntityType<>(BackBarShelfBlockEntity::new, blocks(BACK_BAR_SHELVES)));
    public static final Supplier<BlockEntityType<WineRackBlockEntity>> WINE_RACK_ENTITY = BLOCK_ENTITY_TYPES.register(
            "wine_rack", () -> new BlockEntityType<>(WineRackBlockEntity::new, blocks(WINE_RACKS)));
    public static final Supplier<BlockEntityType<KegBlockEntity>> KEG_ENTITY = BLOCK_ENTITY_TYPES.register(
            "keg", () -> new BlockEntityType<>(KegBlockEntity::new, KEG.get()));
    public static final Supplier<BlockEntityType<BeerTapBlockEntity>> BEER_TAP_ENTITY = BLOCK_ENTITY_TYPES.register(
            "beer_tap", () -> new BlockEntityType<>(BeerTapBlockEntity::new, BEER_TAP.get()));
    public static final Supplier<BlockEntityType<TeapotBlockEntity>> TEAPOT_ENTITY = BLOCK_ENTITY_TYPES.register(
            "teapot", () -> new BlockEntityType<>(TeapotBlockEntity::new, TEAPOT.get()));

    private static final List<DeferredItem<? extends Item>> ITEMS_IN_TAB = new ArrayList<>();
    private static final List<DeferredBlock<?>> ALL_BLOCKS = new ArrayList<>();

    static {
        // the tab's order: a piece in every wood, then the next piece
        for (Map<String, ? extends DeferredBlock<?>> piece : List.of(COUNTERS, STOOLS, STEMWARE_RACKS, BACK_BAR_SHELVES, WINE_RACKS)) {
            piece.forEach((wood, block) -> {
                ITEMS_IN_TAB.add(ITEMS.registerSimpleBlockItem(block, p -> nether(wood) ? p : p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS)));
                ALL_BLOCKS.add(block);
            });
        }
        for (DeferredBlock<?> block : List.of(KEG, BEER_TAP)) {
            ITEMS_IN_TAB.add(ITEMS.registerSimpleBlockItem(block));
            ALL_BLOCKS.add(block);
        }
        ITEMS_IN_TAB.add(TEAPOT_ITEM);
        ALL_BLOCKS.add(TEAPOT);
    }

    private DrinkBar() {}

    static void init() {}

    /** Every item of the bar's, in the creative tab's order. */
    public static List<Item> tabItems() {
        return ITEMS_IN_TAB.stream().map(item -> (Item) item.get()).toList();
    }

    /** Every block of the bar's, for the tests. */
    public static List<Block> blocks() {
        return ALL_BLOCKS.stream().map(block -> (Block) block.get()).toList();
    }

    private static <B extends Block> Map<String, DeferredBlock<B>> byWood(String piece, Function<BlockBehaviour.Properties, B> make,
            Function<BlockBehaviour.Properties, BlockBehaviour.Properties> properties) {
        Map<String, DeferredBlock<B>> out = new LinkedHashMap<>();
        for (String wood : WOODS) {
            out.put(wood, BLOCKS.registerBlock(wood + "_" + piece, make,
                    p -> ofWood(properties.apply(p), wood)));
        }
        return out;
    }

    /** What its wood makes of a piece, as of Nookworks' furniture: its planks' colour on a map, its sound, and burning or not. */
    private static BlockBehaviour.Properties ofWood(BlockBehaviour.Properties p, String wood) {
        p.mapColor(mapColor(wood)).instrument(NoteBlockInstrument.BASS).sound(nether(wood) ? BlockSoundSets.NETHER_WOOD
                : wood.equals("bamboo") ? BlockSoundSets.BAMBOO_WOOD : wood.equals("cherry") ? BlockSoundSets.CHERRY_WOOD
                : BlockSoundSets.WOOD);
        return nether(wood) ? p : p.ignitedByLava();
    }

    /** A wood that no fire takes; what else burns beside a fire is {@code tools/gen_world_data.py}'s, as each wood's planks do. */
    private static boolean nether(String wood) {
        return wood.equals("crimson") || wood.equals("warped");
    }

    /** As the wood's planks show on a map. */
    private static MapColor mapColor(String wood) {
        if (wood.equals("dawnwood")) {
            return MapColor.TERRACOTTA_LIGHT_GREEN; // Nookworks' planks may not be there yet
        }
        Block planks = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(wood + "_planks"));
        if (planks == Blocks.AIR) {
            throw new IllegalStateException("no planks of " + wood);
        }
        return planks.defaultMapColor();
    }

    private static Set<Block> blocks(Map<String, ? extends DeferredBlock<?>> byWood) {
        return Set.copyOf(byWood.values().stream().map(block -> (Block) block.get()).toList());
    }
}
