package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.BLOCK_ENTITY_TYPES;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.bottling.BottlerBlock;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.bottling.StandingBottleItem;
import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.MachineItems;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Bottling, shared by the winery, the brewery and the distillery (the user, 2026-12-08: 「瓶詰めなどなど共用であるもの
 * は共用でよい」「コルク、専用瓶などの製造過程で必要な素材…も追加してよい」): the bottles of their own - a dark green wine
 * bottle, a brown beer bottle, a clear spirits bottle -, the corks (from cork oak bark) and crown caps that shut them,
 * the Bottler that fills and shuts them, and the bottled drinks, which pour into glasses and stand on tables.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class DrinkBottling {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, NookCask.MODID);
    /** The glasses left in a bottled drink ({@link BottledDrinkItem}); a full one's is its item's default. */
    public static final Supplier<DataComponentType<Integer>> SERVINGS = COMPONENTS.registerComponentType("servings",
            b -> b.persistent(Codec.intRange(1, 16)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredItem<StandingBottleItem> EMPTY_WINE_BOTTLE = ITEMS.registerItem("empty_wine_bottle", StandingBottleItem::new,
            p -> p.stacksTo(16));
    public static final DeferredItem<StandingBottleItem> EMPTY_BEER_BOTTLE = ITEMS.registerItem("empty_beer_bottle", StandingBottleItem::new,
            p -> p.stacksTo(16));
    public static final DeferredItem<StandingBottleItem> EMPTY_SPIRITS_BOTTLE = ITEMS.registerItem("empty_spirits_bottle",
            StandingBottleItem::new, p -> p.stacksTo(16));
    /** A cork, cut from cork oak bark: a wine's or a spirit's stopper. */
    public static final DeferredItem<Item> CORK = ITEMS.registerSimpleItem("cork");
    /** A crown cap, pressed from iron: a beer's. */
    public static final DeferredItem<Item> CROWN_CAP = ITEMS.registerSimpleItem("crown_cap");

    public static final DeferredItem<BottledDrinkItem> BOTTLED_RED_WINE = bottled("bottled_red_wine", Liquid.RED_WINE, 3, EMPTY_WINE_BOTTLE);
    public static final DeferredItem<BottledDrinkItem> BOTTLED_WHITE_WINE = bottled("bottled_white_wine", Liquid.WHITE_WINE, 3, EMPTY_WINE_BOTTLE);
    public static final DeferredItem<BottledDrinkItem> BOTTLED_BEER = bottled("bottled_beer", Liquid.BEER, 1, EMPTY_BEER_BOTTLE);
    public static final DeferredItem<BottledDrinkItem> BOTTLED_WHISKY = bottled("bottled_whisky", Liquid.WHISKY, 3, EMPTY_SPIRITS_BOTTLE);
    public static final DeferredItem<BottledDrinkItem> BOTTLED_VODKA = bottled("bottled_vodka", Liquid.VODKA, 3, EMPTY_SPIRITS_BOTTLE);

    public static final DeferredBlock<BottlerBlock> BOTTLER = BLOCKS.registerBlock("bottler", BottlerBlock::new,
            p -> DrinkMachines.metal(p));
    public static final DeferredItem<BlockItem> BOTTLER_ITEM = ITEMS.registerSimpleBlockItem(BOTTLER);
    /** Bottles set down on a block: it has no item of its own (each bottle is its own). */
    public static final DeferredBlock<StandingBottlesBlock> STANDING_BOTTLES = BLOCKS.registerBlock("standing_bottles",
            StandingBottlesBlock::new, p -> p.mapColor(MapColor.NONE).strength(0.3F).sound(BlockSoundSets.GLASS).noOcclusion()
                    .pushReaction(PushReaction.POPPED).noLootTable());

    public static final Supplier<BlockEntityType<BottlerBlockEntity>> BOTTLER_ENTITY = BLOCK_ENTITY_TYPES.register("bottler",
            () -> new BlockEntityType<>(BottlerBlockEntity::new, BOTTLER.get()));
    public static final Supplier<BlockEntityType<StandingBottlesBlockEntity>> STANDING_BOTTLES_ENTITY = BLOCK_ENTITY_TYPES.register(
            "standing_bottles", () -> new BlockEntityType<>(StandingBottlesBlockEntity::new, STANDING_BOTTLES.get()));

    private DrinkBottling() {}

    static void init() {}

    /**
     * A bottled drink of {@code servings} glasses: the one place they are said. The {@code nookcask:bottling} map's
     * amount for it follows them ({@link dev.nookcask.bottling.Bottling#holds}), and an entry naming another is refused.
     */
    private static DeferredItem<BottledDrinkItem> bottled(String name, Liquid liquid, int servings, Supplier<? extends Item> empty) {
        return ITEMS.registerItem(name, p -> new BottledDrinkItem(liquid, servings, empty, p), p -> BottledDrinkItem.properties(p, servings));
    }

    /** The bottled drinks. */
    public static List<DeferredItem<BottledDrinkItem>> bottled() {
        return List.of(BOTTLED_RED_WINE, BOTTLED_WHITE_WINE, BOTTLED_BEER, BOTTLED_WHISKY, BOTTLED_VODKA);
    }

    /** The empty bottles. */
    public static List<DeferredItem<StandingBottleItem>> empties() {
        return List.of(EMPTY_WINE_BOTTLE, EMPTY_BEER_BOTTLE, EMPTY_SPIRITS_BOTTLE);
    }

    /** Into the creative tab: the Bottler, the bottles and what shuts them, then the bottled drinks. */
    public static void tab(CreativeModeTab.Output output) {
        output.accept(BOTTLER_ITEM.get());
        empties().forEach(item -> output.accept(item.get()));
        output.accept(CORK.get());
        output.accept(CROWN_CAP.get());
        bottled().forEach(item -> output.accept(item.get()));
    }

    /** The Bottler to pipes, hoppers and belts, as every machine of ours: its reservoir, its slots by their faces. */
    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BOTTLER_ENTITY.get(), (machine, side) -> machine.fluids(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, BOTTLER_ENTITY.get(), (machine, side) -> new MachineItems(machine));
    }
}
