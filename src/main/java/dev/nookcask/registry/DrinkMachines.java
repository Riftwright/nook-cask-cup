package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.BLOCK_ENTITY_TYPES;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.nookcask.brewery.BrewKettleBlock;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlock;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.MaltKilnBlock;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.brewery.PotStillBlock;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.winery.BasketPressBlock;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.CrusherDestemmerBlock;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookcask.winery.FermentationTankBlock;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookcask.winery.OakCaskBlock;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The winery's and the brewery's machines, and what they leave on the way (the user, 2026-12-08: 「それぞれの液体を作る
 * 農場、機材も専用で作る」), at about the depth of Nook Technology's steelworks:
 * <ul>
 * <li>wine - red: Crusher-Destemmer, Fermentation Tank, Basket Press (the fermented skins); white: Basket Press (whole
 * grapes), Fermentation Tank;</li>
 * <li>beer - Malt Kiln, Brew Kettle (with hops), Fermentation Tank;</li>
 * <li>whisky - Malt Kiln, Brew Kettle (no hops), Fermentation Tank (wash), Pot Still, Oak Cask;</li>
 * <li>vodka - as whisky to the Pot Still, then the Charcoal Filter.</li>
 * </ul>
 * Grinding is Nookworks' Hand Quern's, drying its drying lines', so those are not made again here.
 */
public final class DrinkMachines {
    public static final DeferredBlock<CrusherDestemmerBlock> CRUSHER_DESTEMMER = BLOCKS.registerBlock("crusher_destemmer",
            CrusherDestemmerBlock::new, p -> metal(p));
    public static final DeferredBlock<BasketPressBlock> BASKET_PRESS = BLOCKS.registerBlock("basket_press",
            BasketPressBlock::new, p -> wood(p));
    public static final DeferredBlock<FermentationTankBlock> FERMENTATION_TANK = BLOCKS.registerBlock("fermentation_tank",
            FermentationTankBlock::new, p -> keeper(metal(p), 3.5F));
    public static final DeferredBlock<OakCaskBlock> OAK_CASK = BLOCKS.registerBlock("oak_cask",
            OakCaskBlock::new, p -> wood(p));
    public static final DeferredBlock<MaltKilnBlock> MALT_KILN = BLOCKS.registerBlock("malt_kiln",
            MaltKilnBlock::new, p -> metal(p).mapColor(MapColor.COLOR_ORANGE) // (its copper tray, from above)
                    .lightLevel(state -> state.getValue(dev.nookcask.machine.DrinkMachineBlock.RUNNING) ? 9 : 0));
    public static final DeferredBlock<BrewKettleBlock> BREW_KETTLE = BLOCKS.registerBlock("brew_kettle",
            BrewKettleBlock::new, p -> copper(p));
    public static final DeferredBlock<PotStillBlock> POT_STILL = BLOCKS.registerBlock("pot_still",
            PotStillBlock::new, p -> copper(p));
    public static final DeferredBlock<CharcoalFilterBlock> CHARCOAL_FILTER = BLOCKS.registerBlock("charcoal_filter",
            CharcoalFilterBlock::new, p -> metal(p));

    public static final DeferredItem<BlockItem> CRUSHER_DESTEMMER_ITEM = ITEMS.registerSimpleBlockItem(CRUSHER_DESTEMMER);
    public static final DeferredItem<BlockItem> BASKET_PRESS_ITEM = ITEMS.registerSimpleBlockItem(BASKET_PRESS);
    public static final DeferredItem<BlockItem> FERMENTATION_TANK_ITEM = ITEMS.registerSimpleBlockItem(FERMENTATION_TANK);
    public static final DeferredItem<BlockItem> OAK_CASK_ITEM = ITEMS.registerSimpleBlockItem(OAK_CASK);
    public static final DeferredItem<BlockItem> MALT_KILN_ITEM = ITEMS.registerSimpleBlockItem(MALT_KILN);
    public static final DeferredItem<BlockItem> BREW_KETTLE_ITEM = ITEMS.registerSimpleBlockItem(BREW_KETTLE);
    public static final DeferredItem<BlockItem> POT_STILL_ITEM = ITEMS.registerSimpleBlockItem(POT_STILL);
    public static final DeferredItem<BlockItem> CHARCOAL_FILTER_ITEM = ITEMS.registerSimpleBlockItem(CHARCOAL_FILTER);

    /** The skins of a fermented red, drawn from the tank's foot: pressed for the last of their wine. */
    public static final DeferredItem<Item> FERMENTED_POMACE = ITEMS.registerSimpleItem("fermented_pomace",
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** What is left in a press: skins, seeds and stems, pressed dry. Compost, as the fermented skins are. */
    public static final DeferredItem<Item> POMACE = ITEMS.registerSimpleItem("pomace",
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Barley sprouted and dried in the Malt Kiln: what beer and whisky are brewed from. */
    public static final DeferredItem<Item> MALT = ITEMS.registerSimpleItem("malt", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Malt cracked on Nookworks' Hand Quern, husks and flour: what the Brew Kettle mashes (the user, 2026-12-21). */
    public static final DeferredItem<Item> MALT_GRIST = ITEMS.registerSimpleItem("malt_grist", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));

    public static final Supplier<BlockEntityType<CrusherDestemmerBlockEntity>> CRUSHER_DESTEMMER_ENTITY = BLOCK_ENTITY_TYPES.register(
            "crusher_destemmer", () -> new BlockEntityType<>(CrusherDestemmerBlockEntity::new, CRUSHER_DESTEMMER.get()));
    public static final Supplier<BlockEntityType<BasketPressBlockEntity>> BASKET_PRESS_ENTITY = BLOCK_ENTITY_TYPES.register(
            "basket_press", () -> new BlockEntityType<>(BasketPressBlockEntity::new, BASKET_PRESS.get()));
    public static final Supplier<BlockEntityType<FermentationTankBlockEntity>> FERMENTATION_TANK_ENTITY = BLOCK_ENTITY_TYPES.register(
            "fermentation_tank", () -> new BlockEntityType<>(FermentationTankBlockEntity::new, FERMENTATION_TANK.get()));
    public static final Supplier<BlockEntityType<OakCaskBlockEntity>> OAK_CASK_ENTITY = BLOCK_ENTITY_TYPES.register(
            "oak_cask", () -> new BlockEntityType<>(OakCaskBlockEntity::new, OAK_CASK.get()));
    public static final Supplier<BlockEntityType<MaltKilnBlockEntity>> MALT_KILN_ENTITY = BLOCK_ENTITY_TYPES.register(
            "malt_kiln", () -> new BlockEntityType<>(MaltKilnBlockEntity::new, MALT_KILN.get()));
    public static final Supplier<BlockEntityType<BrewKettleBlockEntity>> BREW_KETTLE_ENTITY = BLOCK_ENTITY_TYPES.register(
            "brew_kettle", () -> new BlockEntityType<>(BrewKettleBlockEntity::new, BREW_KETTLE.get()));
    public static final Supplier<BlockEntityType<PotStillBlockEntity>> POT_STILL_ENTITY = BLOCK_ENTITY_TYPES.register(
            "pot_still", () -> new BlockEntityType<>(PotStillBlockEntity::new, POT_STILL.get()));
    public static final Supplier<BlockEntityType<CharcoalFilterBlockEntity>> CHARCOAL_FILTER_ENTITY = BLOCK_ENTITY_TYPES.register(
            "charcoal_filter", () -> new BlockEntityType<>(CharcoalFilterBlockEntity::new, CHARCOAL_FILTER.get()));
    /** A tall machine's upper half's, which holds nothing: every state of a block with block entities needs one. */
    public static final Supplier<BlockEntityType<dev.nookcask.machine.UpperHalfBlockEntity>> UPPER_HALF_ENTITY = BLOCK_ENTITY_TYPES.register(
            "upper_half", () -> new BlockEntityType<>(dev.nookcask.machine.UpperHalfBlockEntity::new, FERMENTATION_TANK.get(),
                    POT_STILL.get()));

    /** Every drink machine's screen. */
    public static final Supplier<MenuType<dev.nookcask.machine.DrinkMenu>> MENU = DrinkRegistries.MENUS.register("machine",
            () -> IMenuTypeExtension.create(dev.nookcask.machine.DrinkMenu::client));

    private DrinkMachines() {}

    /**
     * What a machine keeps in its item beside its liquids, by name (a cask's age, a filter's bed, a brew under way):
     * broken and set down again, it goes on where it was ({@code DrinkMachineBlockEntity#keep}).
     */
    public static final Supplier<DataComponentType<Map<String, Integer>>> KEPT = DrinkRegistries.COMPONENTS.registerComponentType("kept",
            b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT))
                    .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT)));

    static void init() {}

    /** Every machine block, in the order of their lines. */
    public static List<DeferredBlock<? extends DrinkMachineBlock>> blocks() {
        return List.of(CRUSHER_DESTEMMER, BASKET_PRESS, FERMENTATION_TANK, OAK_CASK, MALT_KILN, BREW_KETTLE, POT_STILL, CHARCOAL_FILTER);
    }

    /** Every block entity type of a machine, for their capabilities. */
    public static List<Supplier<? extends BlockEntityType<? extends dev.nookcask.machine.DrinkMachineBlockEntity>>> entities() {
        return List.of(CRUSHER_DESTEMMER_ENTITY, BASKET_PRESS_ENTITY, FERMENTATION_TANK_ENTITY, OAK_CASK_ENTITY, MALT_KILN_ENTITY,
                BREW_KETTLE_ENTITY, POT_STILL_ENTITY, CHARCOAL_FILTER_ENTITY);
    }

    /** The machines and what they leave, into the creative tab. */
    public static void tab(CreativeModeTab.Output output) {
        blocks().forEach(block -> output.accept(block.get()));
        output.accept(MALT.get());
        output.accept(MALT_GRIST.get());
        output.accept(FERMENTED_POMACE.get());
        output.accept(POMACE.get());
    }

    /**
     * What keeps its liquid in its item when it is broken: it drops to any tool or a bare hand, and no explosion breaks it, as Nookworks' tanks and
     * machines with a tank (the user, 2026-10-01, its docs/decisions/liquids.md) - a full tank of wine or an hour-old cask is never lost to a missing
     * pickaxe or a creeper. The right tool is still the quick way.
     */
    static BlockBehaviour.Properties keeper(BlockBehaviour.Properties p, float hardness) {
        return p.strength(hardness, ModBlocks.KEEPER_BLAST_RESISTANCE);
    }

    // (each solid whatever its shape, so a bucket of water poured at one washes none away)

    static BlockBehaviour.Properties metal(BlockBehaviour.Properties p) {
        return keeper(p.mapColor(MapColor.METAL).sound(BlockSoundSets.METAL).noOcclusion().forceSolidOn(), 3.0F);
    }

    private static BlockBehaviour.Properties copper(BlockBehaviour.Properties p) {
        return keeper(p.mapColor(MapColor.COLOR_ORANGE).sound(BlockSoundSets.COPPER).noOcclusion().forceSolidOn(), 3.0F);
    }

    private static BlockBehaviour.Properties wood(BlockBehaviour.Properties p) {
        return keeper(p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).sound(BlockSoundSets.WOOD).noOcclusion().forceSolidOn(), 2.5F);
    }
}
