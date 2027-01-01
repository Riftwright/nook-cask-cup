package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;

import dev.nookcask.NookCask;
import dev.nookcask.drink.SaucerBlock;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareBlock.Vessel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The add-on's glasses, mugs and cups (the user, 2026-12-08: 「ジョッキやティーカップなども新たに用意する」, and they keep
 * what Nookworks' Wine Glass and Mug do - water, cut flowers, the drinks): Nookworks' own tableware block, one to four to
 * a block, each with how it stands ({@link Vessel}), added to Nookworks' tableware block entity so it holds flowers and
 * drinks and is drawn as theirs are. Shapes are tools/models/gen_vessels.py's; the spots here are the same numbers.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class DrinkVessels {
    /** A beer mug: a heavy glass mug with a handle, taller than Nookworks' china mug - spaced as it, for the handles. */
    public static final Vessel BEER_MUG_SHAPE = new Vessel(new double[][][] {{{8, 8}}, {{4.5, 7.5}, {11, 8.5}},
            {{4.5, 5.5}, {11, 6}, {7.5, 11}}, {{5, 5}, {11, 5}, {5, 11}, {11, 11}}}, 3.0, 7.0, 7.0);
    /** A tea cup on its saucer: wide and low, the saucers a pixel apart at four. */
    public static final Vessel TEA_CUP_SHAPE = new Vessel(new double[][][] {{{8, 8}}, {{4.5, 7.5}, {11.5, 8.5}},
            {{4.5, 4.5}, {11.5, 5}, {8, 11.5}}, {{4, 4}, {12, 4}, {4, 12}, {12, 12}}}, 3.0, 3.5, 3.5);
    /** A coffee cup on its saucer: taller than the tea cup, with the Mug's handle. */
    public static final Vessel COFFEE_CUP_SHAPE = new Vessel(new double[][][] {{{8, 8}}, {{4.5, 7.5}, {11.5, 8.5}},
            {{4.5, 4.5}, {11.5, 5}, {8, 11.5}}, {{4, 4}, {12, 4}, {4, 12}, {12, 12}}}, 3.0, 4.5, 4.5);
    /** The two without their saucers ({@link dev.nookcask.drink.Saucers}): standing where they do with them, as much lower as those are high. */
    public static final Vessel SAUCERLESS_TEA_CUP_SHAPE = new Vessel(TEA_CUP_SHAPE.spots(), 3.0, 3.0, 3.0);
    public static final Vessel SAUCERLESS_COFFEE_CUP_SHAPE = new Vessel(COFFEE_CUP_SHAPE.spots(), 3.0, 4.0, 4.0);
    /** A whisky glass: a tumbler, low and wide, with a heavy base. */
    public static final Vessel WHISKY_GLASS_SHAPE = new Vessel(new double[][][] {{{8, 8}}, {{5.5, 7.5}, {10.5, 8.5}},
            {{5.5, 6}, {10.5, 6.5}, {8, 10.5}}, {{5, 5}, {11, 5}, {5, 11}, {11, 11}}}, 2.25, 4.0, 4.0);
    /** A shot glass: small, narrow and straight-sided, taller than wide, thick-bottomed. */
    public static final Vessel SHOT_GLASS_SHAPE = new Vessel(new double[][][] {{{8, 8}}, {{6, 8}, {10, 8}},
            {{6, 6.5}, {10, 6.5}, {8, 10}}, {{6, 6}, {10, 6}, {6, 10}, {10, 10}}}, 1.5, 3.5, 3.5);

    public static final DeferredBlock<TablewareBlock> BEER_MUG = glass("beer_mug", BEER_MUG_SHAPE);
    public static final DeferredBlock<TablewareBlock> TEA_CUP = china("tea_cup", TEA_CUP_SHAPE);
    public static final DeferredBlock<TablewareBlock> COFFEE_CUP = china("coffee_cup", COFFEE_CUP_SHAPE);
    public static final DeferredBlock<TablewareBlock> WHISKY_GLASS = glass("whisky_glass", WHISKY_GLASS_SHAPE);
    public static final DeferredBlock<TablewareBlock> SHOT_GLASS = glass("shot_glass", SHOT_GLASS_SHAPE);
    public static final DeferredBlock<TablewareBlock> SAUCERLESS_TEA_CUP = china("saucerless_tea_cup", SAUCERLESS_TEA_CUP_SHAPE);
    public static final DeferredBlock<TablewareBlock> SAUCERLESS_COFFEE_CUP = china("saucerless_coffee_cup", SAUCERLESS_COFFEE_CUP_SHAPE);
    public static final DeferredBlock<SaucerBlock> SAUCER = BLOCKS.registerBlock("saucer", SaucerBlock::new, DrinkVessels::glazed);

    public static final DeferredItem<BlockItem> BEER_MUG_ITEM = ITEMS.registerSimpleBlockItem(BEER_MUG);
    public static final DeferredItem<BlockItem> TEA_CUP_ITEM = ITEMS.registerSimpleBlockItem(TEA_CUP);
    public static final DeferredItem<BlockItem> COFFEE_CUP_ITEM = ITEMS.registerSimpleBlockItem(COFFEE_CUP);
    public static final DeferredItem<BlockItem> WHISKY_GLASS_ITEM = ITEMS.registerSimpleBlockItem(WHISKY_GLASS);
    public static final DeferredItem<BlockItem> SHOT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(SHOT_GLASS);
    public static final DeferredItem<BlockItem> SAUCERLESS_TEA_CUP_ITEM = ITEMS.registerSimpleBlockItem(SAUCERLESS_TEA_CUP);
    public static final DeferredItem<BlockItem> SAUCERLESS_COFFEE_CUP_ITEM = ITEMS.registerSimpleBlockItem(SAUCERLESS_COFFEE_CUP);
    public static final DeferredItem<BlockItem> SAUCER_ITEM = ITEMS.registerSimpleBlockItem(SAUCER);

    private DrinkVessels() {}

    static void init() {}

    /** As Nookworks' Wine Glass: a tap breaks it, it rings as glass. */
    private static DeferredBlock<TablewareBlock> glass(String id, Vessel shape) {
        return BLOCKS.registerBlock(id, p -> new TablewareBlock(p, shape),
                p -> p.mapColor(MapColor.NONE).strength(0.1F).sound(BlockSoundSets.GLASS).noOcclusion().pushReaction(PushReaction.POPPED));
    }

    /** As Nookworks' Mug: glazed china. */
    private static DeferredBlock<TablewareBlock> china(String id, Vessel shape) {
        return BLOCKS.registerBlock(id, p -> new TablewareBlock(p, shape), DrinkVessels::glazed);
    }

    private static BlockBehaviour.Properties glazed(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.QUARTZ).strength(0.2F).sound(BlockSoundSets.DECORATED_POT).noOcclusion().pushReaction(PushReaction.POPPED);
    }

    /** What can be drunk from: all but the {@link #SAUCER}. */
    public static List<DeferredBlock<TablewareBlock>> all() {
        return List.of(BEER_MUG, TEA_CUP, COFFEE_CUP, WHISKY_GLASS, SHOT_GLASS, SAUCERLESS_TEA_CUP, SAUCERLESS_COFFEE_CUP);
    }

    /** They are Nookworks' tableware: its block entity keeps their flowers and drinks, its renderer draws the flowers. */
    @SubscribeEvent
    static void joinTableware(BlockEntityTypeAddBlocksEvent event) {
        event.modify(dev.nookworks.registry.ModBlockEntities.TABLEWARE.get(), all().stream().map(DeferredBlock::get).toArray(Block[]::new));
    }
}
