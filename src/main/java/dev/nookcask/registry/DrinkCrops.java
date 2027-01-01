package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;
import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.crops.BarleyBlock;
import dev.nookcask.crops.CoffeeShrubBlock;
import dev.nookcask.crops.CorkOakLeavesBlock;
import dev.nookcask.crops.CorkOakLogBlock;
import dev.nookcask.crops.GrapevineBlock;
import dev.nookcask.crops.HopBineBlock;
import dev.nookcask.crops.HopPoleBlock;
import dev.nookcask.crops.HopRhizomeItem;
import dev.nookcask.crops.StrippedCorkOakLogBlock;
import dev.nookcask.crops.TallPerennialBlock.Growth;
import dev.nookcask.crops.TeaBushBlock;
import dev.nookcask.crops.TrellisPostBlock;
import dev.nookcask.crops.TrellisWireItem;
import dev.nookcask.crops.TrellisWiresBlock;
import dev.nookcask.crops.VineCuttingItem;
import dev.nookcask.crops.WoodBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Everything the drinks are grown from, and the raw harvest (the user, 2026-12-08: 「植物は種や苗木がふるい機から出るよう
 * にする」 - seeds and saplings come from Nookworks' Sifter, never from the world). Barley in farmland as wheat; hops on
 * their poles; three grapevines, and the trellis they are planted on; tea bushes kept as a hedge; coffee shrubs; a cork oak whose bark is
 * stripped and grows back; and peat, cut from sifted mud. The machines find the harvest by item tags
 * (tools/gen_crop_data.py: {@code c:crops/barley}, {@code c:crops/hops}, {@code nookcask:red_grapes}, ...).
 * <p>
 * Shapes and textures are tools/models/gen_crop_models.py's and tools/textures/gen_crop_textures.py's; the loot, tags,
 * sifting finds, tree and trades tools/gen_crop_data.py's.
 */
public final class DrinkCrops {
    // ---- the soils each plant takes (block tags, so a pack may widen them) ----
    public static final TagKey<Block> SUPPORTS_HOPS = blockTag("supports_hops");
    public static final TagKey<Block> SUPPORTS_GRAPEVINES = blockTag("supports_grapevines");
    public static final TagKey<Block> SUPPORTS_TEA = blockTag("supports_tea");
    public static final TagKey<Block> SUPPORTS_COFFEE = blockTag("supports_coffee");

    /** Grown in a vineyard's rows, a hop yard, a tea garden: a stage comes one random tick in so many, in good light. */
    public static final Growth HOP_GROWTH = new Growth(0, 3, 3, 6, SUPPORTS_HOPS);
    public static final Growth VINE_GROWTH = new Growth(0, 3, 3, 7, SUPPORTS_GRAPEVINES);
    public static final Growth COFFEE_GROWTH = new Growth(2, 2, 2, 7, SUPPORTS_COFFEE);
    public static final int TEA_CHANCE = 5;

    // ---- barley ----
    public static final DeferredBlock<BarleyBlock> BARLEY = BLOCKS.registerBlock("barley", p -> new BarleyBlock(p, () -> DrinkCrops.BARLEY_SEEDS.get()),
            p -> p.mapColor(state -> state.getValue(BarleyBlock.AGE) >= 6 ? MapColor.COLOR_YELLOW : MapColor.PLANT).noCollision().randomTicks()
                    .instabreak().sound(BlockSoundSets.CROP).pushReaction(PushReaction.POPPED));
    public static final DeferredItem<BlockItem> BARLEY_SEEDS = ITEMS.registerItem("barley_seeds", p -> new BlockItem(BARLEY.get(), p),
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    public static final DeferredItem<Item> BARLEY_GRAIN = ITEMS.registerSimpleItem("barley", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));

    // ---- hops ----
    public static final DeferredBlock<HopBineBlock> HOP_BINE = BLOCKS.registerBlock("hop_bine",
            p -> new HopBineBlock(p, HOP_GROWTH, () -> DrinkCrops.HOP_RHIZOME.get(), harvest("hop_bine")), DrinkCrops::staked);
    public static final DeferredItem<HopRhizomeItem> HOP_RHIZOME = ITEMS.registerItem("hop_rhizome",
            p -> new HopRhizomeItem(HOP_BINE.get(), p), p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    /** Set up by hand in farmland before a rhizome is planted at its foot (the user, 2026-12-21). */
    public static final DeferredBlock<HopPoleBlock> HOP_POLE = BLOCKS.registerBlock("hop_pole", HopPoleBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.0F).sound(BlockSoundSets.WOOD).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.POPPED));
    public static final DeferredItem<DoubleHighBlockItem> HOP_POLE_ITEM = ITEMS.registerItem("hop_pole",
            p -> new DoubleHighBlockItem(HOP_POLE.get(), p), p -> p.useBlockDescriptionPrefix().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<Item> HOPS = ITEMS.registerSimpleItem("hops", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW_MEDIUM));

    // ---- the trellis: posts and wire, put up by hand before vines are planted (the user, 2026-12-20) ----
    public static final DeferredBlock<TrellisPostBlock> TRELLIS_POST = BLOCKS.registerBlock("trellis_post", TrellisPostBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5F).sound(BlockSoundSets.WOOD).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<TrellisWiresBlock> TRELLIS_WIRES = BLOCKS.registerBlock("trellis_wires",
            p -> new TrellisWiresBlock(p, () -> DrinkCrops.TRELLIS_WIRE.get()),
            p -> p.overrideDescription("item.nookcask.trellis_wire").mapColor(MapColor.NONE).strength(0.2F).sound(BlockSoundSets.CHAIN).noCollision().noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredItem<DoubleHighBlockItem> TRELLIS_POST_ITEM = ITEMS.registerItem("trellis_post",
            p -> new DoubleHighBlockItem(TRELLIS_POST.get(), p), p -> p.useBlockDescriptionPrefix().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<TrellisWireItem> TRELLIS_WIRE = ITEMS.registerItem("trellis_wire", TrellisWireItem::new);

    // ---- grapes: two reds and a white ----
    public static final Variety CABERNET_SAUVIGNON = variety("cabernet_sauvignon");
    public static final Variety MERLOT = variety("merlot");
    public static final Variety CHARDONNAY = variety("chardonnay");

    // ---- tea ----
    public static final DeferredBlock<TeaBushBlock> TEA_BUSH = BLOCKS.registerBlock("tea_bush",
            p -> new TeaBushBlock(p, TEA_CHANCE, SUPPORTS_TEA, () -> DrinkCrops.TEA_SEEDS.get(), harvest("tea_bush")),
            p -> p.mapColor(MapColor.PLANT).randomTicks().strength(0.3F).sound(BlockSoundSets.SWEET_BERRY_BUSH).noOcclusion()
                    .isSuffocating((s, l, pos) -> false).isViewBlocking((s, l, pos, near) -> false).pushReaction(PushReaction.POPPED));
    public static final DeferredItem<BlockItem> TEA_SEEDS = ITEMS.registerItem("tea_seeds", p -> new BlockItem(TEA_BUSH.get(), p),
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    public static final DeferredItem<Item> TEA_LEAVES = ITEMS.registerSimpleItem("tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));

    // ---- coffee ----
    public static final DeferredBlock<CoffeeShrubBlock> COFFEE_SHRUB = BLOCKS.registerBlock("coffee_shrub",
            p -> new CoffeeShrubBlock(p, COFFEE_GROWTH, () -> DrinkCrops.COFFEE_SEEDLING.get(), harvest("coffee_shrub")),
            p -> p.mapColor(MapColor.PLANT).noCollision().randomTicks().strength(0.3F).sound(BlockSoundSets.SWEET_BERRY_BUSH)
                    .pushReaction(PushReaction.POPPED));
    public static final DeferredItem<BlockItem> COFFEE_SEEDLING = ITEMS.registerItem("coffee_seedling", p -> new BlockItem(COFFEE_SHRUB.get(), p),
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    public static final DeferredItem<Item> COFFEE_CHERRIES = ITEMS.registerSimpleItem("coffee_cherries",
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));

    // ---- the cork oak ----
    public static final ResourceKey<Feature> CORK_OAK_TREE = ResourceKey.create(Registries.FEATURE, NookCask.id("cork_oak"));
    public static final ResourceKey<Feature> CORK_OAK_TREE_SPREADING = ResourceKey.create(Registries.FEATURE, NookCask.id("cork_oak_spreading"));
    /** The sapling grows one of the two shapes; nothing else places them (no world generation, the user's rule). */
    public static final TreeGrower CORK_OAK_GROWER = new TreeGrower(
            WeightedList.of(new Weighted<>(CORK_OAK_TREE, 3), new Weighted<>(CORK_OAK_TREE_SPREADING, 2)), WeightedList.of(), WeightedList.of(),
            CORK_OAK_TREE);

    public static final DeferredBlock<CorkOakLogBlock> CORK_OAK_LOG = BLOCKS.registerBlock("cork_oak_log", CorkOakLogBlock::new,
            p -> log(p, MapColor.WOOD, MapColor.TERRACOTTA_WHITE));
    public static final DeferredBlock<WoodBlock> CORK_OAK_WOOD = BLOCKS.registerBlock("cork_oak_wood", WoodBlock::new,
            p -> log(p, MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_WHITE));
    public static final DeferredBlock<StrippedCorkOakLogBlock> STRIPPED_CORK_OAK_LOG = BLOCKS.registerBlock("stripped_cork_oak_log",
            p -> new StrippedCorkOakLogBlock(p, () -> DrinkCrops.CORK_OAK_LOG.get()), p -> log(p, MapColor.WOOD, MapColor.TERRACOTTA_RED).randomTicks());
    public static final DeferredBlock<WoodBlock> STRIPPED_CORK_OAK_WOOD = BLOCKS.registerBlock("stripped_cork_oak_wood", WoodBlock::new,
            p -> log(p, MapColor.TERRACOTTA_RED, MapColor.TERRACOTTA_RED));
    public static final DeferredBlock<CorkOakLeavesBlock> CORK_OAK_LEAVES = BLOCKS.registerBlock("cork_oak_leaves", CorkOakLeavesBlock::new,
            p -> p.mapColor(MapColor.PLANT).strength(0.2F).randomTicks().sound(BlockSoundSets.GRASS).noOcclusion()
                    .isValidSpawn((s, l, pos, type) -> false).isSuffocating((s, l, pos) -> false).isViewBlocking((s, l, pos, near) -> false)
                    .ignitedByLava().pushReaction(PushReaction.POPPED).isRedstoneConductor((s, l, pos) -> false));
    public static final DeferredBlock<SaplingBlock> CORK_OAK_SAPLING = BLOCKS.registerBlock("cork_oak_sapling",
            p -> new SaplingBlock(CORK_OAK_GROWER, p), p -> p.mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
                    .sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<FlowerPotBlock> POTTED_CORK_OAK_SAPLING = BLOCKS.registerBlock("potted_cork_oak_sapling",
            p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, CORK_OAK_SAPLING, p),
            p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED));

    public static final DeferredItem<BlockItem> CORK_OAK_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(CORK_OAK_SAPLING,
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW).cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
    public static final DeferredItem<BlockItem> CORK_OAK_LOG_ITEM = ITEMS.registerSimpleBlockItem(CORK_OAK_LOG,
            p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<BlockItem> CORK_OAK_WOOD_ITEM = ITEMS.registerSimpleBlockItem(CORK_OAK_WOOD,
            p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<BlockItem> STRIPPED_CORK_OAK_LOG_ITEM = ITEMS.registerSimpleBlockItem(STRIPPED_CORK_OAK_LOG,
            p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<BlockItem> STRIPPED_CORK_OAK_WOOD_ITEM = ITEMS.registerSimpleBlockItem(STRIPPED_CORK_OAK_WOOD,
            p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
    public static final DeferredItem<BlockItem> CORK_OAK_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(CORK_OAK_LEAVES,
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    public static final DeferredItem<Item> CORK_BARK = ITEMS.registerSimpleItem("cork_bark");

    // ---- peat ----
    /**
     * Cut peat burns a little shorter than coal: 1,200 ticks, six items, as long as vanilla's boats - by their very time, not one of our own: a
     * client knows vanilla's alone, and JEI had no use to show for peat (a newcomer never found out what it was for, 2026-12-25).
     */
    public static final DeferredItem<Item> PEAT = ITEMS.registerSimpleItem("peat", p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_BOATS));

    private DrinkCrops() {}

    static void init() {}

    /** A grape variety: its vine (block), the cutting it is planted from, and its bunches. */
    public record Variety(String id, DeferredBlock<GrapevineBlock> vine, DeferredItem<VineCuttingItem> cutting, DeferredItem<Item> grapes) {}

    private static Variety variety(String id) {
        @SuppressWarnings("unchecked")
        DeferredItem<VineCuttingItem>[] cutting = new DeferredItem[1];
        DeferredBlock<GrapevineBlock> vine = BLOCKS.registerBlock(id + "_vine",
                p -> new GrapevineBlock(p, VINE_GROWTH, () -> cutting[0].get(), harvest(id + "_vine")), DrinkCrops::staked);
        cutting[0] = ITEMS.registerItem(id + "_cutting", p -> new VineCuttingItem(vine.get(), p),
                p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
        DeferredItem<Item> grapes = ITEMS.registerSimpleItem(id + "_grapes", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW)
                .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2F).build()));
        return new Variety(id, vine, cutting[0], grapes);
    }

    public static List<Variety> varieties() {
        return List.of(CABERNET_SAUVIGNON, MERLOT, CHARDONNAY);
    }

    /** A plant on its pole or wires: soft to break, light gets past it. */
    private static BlockBehaviour.Properties staked(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.PLANT).randomTicks().strength(0.4F).sound(BlockSoundSets.SWEET_BERRY_BUSH).noOcclusion()
                .isSuffocating((s, l, pos) -> false).isViewBlocking((s, l, pos, near) -> false).pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties log(BlockBehaviour.Properties p, MapColor top, MapColor side) {
        return p.mapColor(state -> state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y ? top : side)
                .instrument(NoteBlockInstrument.BASS).strength(2.0F).sound(BlockSoundSets.WOOD).ignitedByLava();
    }

    private static ResourceKey<LootTable> harvest(String block) {
        return ResourceKey.create(Registries.LOOT_TABLE, NookCask.id("harvest/" + block));
    }

    private static TagKey<Block> blockTag(String name) {
        return TagKey.create(Registries.BLOCK, NookCask.id(name));
    }

    /** The planting items, the harvest, the wood and peat, in the creative tab's order. */
    public static List<Supplier<? extends ItemLike>> tabItems() {
        return List.of(BARLEY_SEEDS, BARLEY_GRAIN, HOP_POLE_ITEM, HOP_RHIZOME, HOPS,
                TRELLIS_POST_ITEM, TRELLIS_WIRE, CABERNET_SAUVIGNON.cutting(), CABERNET_SAUVIGNON.grapes(), MERLOT.cutting(), MERLOT.grapes(),
                CHARDONNAY.cutting(), CHARDONNAY.grapes(), TEA_SEEDS, TEA_LEAVES, COFFEE_SEEDLING, COFFEE_CHERRIES,
                CORK_OAK_SAPLING_ITEM, CORK_OAK_LOG_ITEM, CORK_OAK_WOOD_ITEM, STRIPPED_CORK_OAK_LOG_ITEM, STRIPPED_CORK_OAK_WOOD_ITEM,
                CORK_OAK_LEAVES_ITEM, CORK_BARK, PEAT);
    }

    /** Puts the plants into the add-on's tab (DrinkTabs). */
    public static void fillTab(CreativeModeTab.Output output) {
        tabItems().forEach(item -> output.accept(item.get()));
    }
}
