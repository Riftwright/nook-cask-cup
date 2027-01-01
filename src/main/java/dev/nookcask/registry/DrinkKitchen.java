package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;

import dev.nookcask.kitchen.CheeseItem;
import dev.nookcask.kitchen.CheeseWheelBlock;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * What a bar and a café serve beside the drinks (the user, 2026-12-22): cheese to go with the wine, curdled in Nookworks' Iron
 * Pot, pressed in the Basket Press and ripened as a wheel. Its recipes and tags are tools/gen_kitchen_data.py's, its pictures and
 * models tools/textures/gen_kitchen.py's.
 */
public final class DrinkKitchen {
    private static final int MINUTE = 60 * 20;

    public static final DeferredItem<Item> CURD = ITEMS.registerSimpleItem("curd");
    public static final DeferredBlock<CheeseWheelBlock> CHEESE_WHEEL = BLOCKS.registerBlock("cheese_wheel", CheeseWheelBlock::new,
            p -> p.mapColor(MapColor.SAND).strength(0.5F).sound(BlockSoundSets.CANDLE).randomTicks().noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredItem<BlockItem> CHEESE_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(CHEESE_WHEEL, p -> p.stacksTo(16));
    /** Eaten on a full stomach too: it is had for what it does to the drink after it (the user, 2026-12-24). */
    public static final DeferredItem<CheeseItem> CHEESE = ITEMS.registerItem("cheese", p -> new CheeseItem(MINUTE, p), p -> snack(p, 3, 0.6F));
    public static final DeferredItem<CheeseItem> AGED_CHEESE = ITEMS.registerItem("aged_cheese", p -> new CheeseItem(2 * MINUTE, p), p -> snack(p, 5, 0.8F));

    private DrinkKitchen() {}

    static void init() {}

    /** A food that is always eaten, hungry or not. */
    private static Item.Properties snack(Item.Properties p, int nutrition, float saturation) {
        return p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build());
    }

    public static List<DeferredItem<? extends Item>> all() {
        return List.of(CURD, CHEESE_WHEEL_ITEM, CHEESE, AGED_CHEESE);
    }

    static void tab(CreativeModeTab.Output output) {
        all().forEach(item -> output.accept(item.get()));
    }
}
