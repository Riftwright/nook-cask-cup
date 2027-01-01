package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.BLOCK_ENTITY_TYPES;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.List;
import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.cafe.CocoaPotBlock;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlock;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlock;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlock;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlock;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.cafe.TeaTrayBlock;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The café's machines and what is made on the way to its cups (the user, 2026-12-08: 「紅茶、コーヒー、ココア それぞれ専用
 * の液体として用意し…それぞれの液体を作る農場、機材も専用で作る。NWやTechの機械を流用できるものは流用して、必要なものは新規で
 * 作る」):
 * <ul>
 * <li>coffee - cherries dried whole on Nookworks' drying lines into green beans, roasted in the Coffee Roaster, ground in
 * Nookworks' Hand Quern, brewed in the Espresso Machine;</li>
 * <li>black tea - fresh leaves withered on the drying lines, rolled in the Tea Roller, oxidized on a Tea Tray and fired in
 * any furnace into Black Tea Leaves (the user, 2026-12-20: the steps that make it tea not left out), brewed in the Samovar,
 * or in a Teapot over heat;</li>
 * <li>hot cocoa - cocoa beans roasted in the Coffee Roaster, ground in the Hand Quern into Cocoa Powder, whisked with
 * milk and sugar in the Cocoa Pot.</li>
 * </ul>
 * The three that serve pour a cup set into them under their spout ({@link dev.nookcask.machine.CupStand}).
 */
public final class DrinkCafe {
    public static final DeferredBlock<CoffeeRoasterBlock> COFFEE_ROASTER = BLOCKS.registerBlock("coffee_roaster",
            CoffeeRoasterBlock::new, p -> p.mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(BlockSoundSets.METAL)
                    .noOcclusion().forceSolidOn()); // (it holds no liquid, so it is no keeper: a pickaxe for it, as for Nookworks' machines without a tank)
    public static final DeferredBlock<CoffeeMachineBlock> COFFEE_MACHINE = BLOCKS.registerBlock("coffee_machine",
            CoffeeMachineBlock::new, p -> DrinkMachines.metal(p));
    public static final DeferredBlock<SamovarBlock> SAMOVAR = BLOCKS.registerBlock("samovar",
            SamovarBlock::new, p -> DrinkMachines.metal(p).mapColor(MapColor.GOLD).sound(BlockSoundSets.COPPER)
                    .lightLevel(state -> state.getValue(DrinkMachineBlock.RUNNING) ? 6 : 0));
    public static final DeferredBlock<CocoaPotBlock> COCOA_POT = BLOCKS.registerBlock("cocoa_pot",
            CocoaPotBlock::new, p -> DrinkMachines.keeper(DrinkMachines.metal(p), 2.0F).mapColor(MapColor.COLOR_ORANGE).sound(BlockSoundSets.COPPER)
                    .lightLevel(state -> state.getValue(DrinkMachineBlock.RUNNING) ? 6 : 0));

    public static final DeferredBlock<TeaRollerBlock> TEA_ROLLER = BLOCKS.registerBlock("tea_roller", TeaRollerBlock::new, p -> wood(p));
    public static final DeferredBlock<TeaTrayBlock> TEA_TRAY = BLOCKS.registerBlock("tea_tray", TeaTrayBlock::new, p -> wood(p).strength(1.0F));

    public static final DeferredItem<BlockItem> TEA_ROLLER_ITEM = ITEMS.registerSimpleBlockItem(TEA_ROLLER);
    public static final DeferredItem<BlockItem> TEA_TRAY_ITEM = ITEMS.registerSimpleBlockItem(TEA_TRAY);
    public static final DeferredItem<BlockItem> COFFEE_ROASTER_ITEM = ITEMS.registerSimpleBlockItem(COFFEE_ROASTER);
    public static final DeferredItem<BlockItem> COFFEE_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(COFFEE_MACHINE);
    public static final DeferredItem<BlockItem> SAMOVAR_ITEM = ITEMS.registerSimpleBlockItem(SAMOVAR);
    public static final DeferredItem<BlockItem> COCOA_POT_ITEM = ITEMS.registerSimpleBlockItem(COCOA_POT);

    /** Coffee cherries dried whole in the sun and hulled: the green coffee of the trade. */
    public static final DeferredItem<Item> GREEN_COFFEE_BEANS = ITEMS.registerSimpleItem("green_coffee_beans", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Green coffee roasted brown in the Coffee Roaster. */
    public static final DeferredItem<Item> ROASTED_COFFEE_BEANS = ITEMS.registerSimpleItem("roasted_coffee_beans", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Roasted coffee ground in the Hand Quern: what the Espresso Machine's basket takes. */
    public static final DeferredItem<Item> GROUND_COFFEE = ITEMS.registerSimpleItem("ground_coffee", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Fresh tea leaves gone limp on a Thin Rope: soft enough to roll. */
    public static final DeferredItem<Item> WITHERED_TEA_LEAVES = ITEMS.registerSimpleItem("withered_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    /** Withered leaves bruised and twisted in the Tea Roller, still green. */
    public static final DeferredItem<Item> ROLLED_TEA_LEAVES = ITEMS.registerSimpleItem("rolled_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    /** Rolled leaves turned copper brown in the air on a Tea Tray: damp yet, to be fired. */
    public static final DeferredItem<Item> OXIDIZED_TEA_LEAVES = ITEMS.registerSimpleItem("oxidized_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    /** Oxidized leaves fired dry and dark: the Samovar's teapot takes them. */
    public static final DeferredItem<Item> BLACK_TEA_LEAVES = ITEMS.registerSimpleItem("black_tea_leaves", p -> p.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    /** Cocoa beans roasted in the Coffee Roaster. */
    public static final DeferredItem<Item> ROASTED_COCOA_BEANS = ITEMS.registerSimpleItem("roasted_cocoa_beans", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));
    /** Roasted cocoa ground in the Hand Quern: what the Cocoa Pot whisks into milk. */
    public static final DeferredItem<Item> COCOA_POWDER = ITEMS.registerSimpleItem("cocoa_powder", p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM));

    /** The harvests the drying lines take, by the tags the plants' part fills (any mod's may join them). */
    public static final TagKey<Item> COFFEE_CHERRIES = TagKey.create(Registries.ITEM, NookCask.id("coffee_cherries"));
    public static final TagKey<Item> TEA_LEAVES = TagKey.create(Registries.ITEM, NookCask.id("tea_leaves"));

    public static final Supplier<BlockEntityType<TeaRollerBlockEntity>> TEA_ROLLER_ENTITY = BLOCK_ENTITY_TYPES.register(
            "tea_roller", () -> new BlockEntityType<>(TeaRollerBlockEntity::new, TEA_ROLLER.get()));
    public static final Supplier<BlockEntityType<TeaTrayBlockEntity>> TEA_TRAY_ENTITY = BLOCK_ENTITY_TYPES.register(
            "tea_tray", () -> new BlockEntityType<>(TeaTrayBlockEntity::new, TEA_TRAY.get()));
    public static final Supplier<BlockEntityType<CoffeeRoasterBlockEntity>> COFFEE_ROASTER_ENTITY = BLOCK_ENTITY_TYPES.register(
            "coffee_roaster", () -> new BlockEntityType<>(CoffeeRoasterBlockEntity::new, COFFEE_ROASTER.get()));
    public static final Supplier<BlockEntityType<CoffeeMachineBlockEntity>> COFFEE_MACHINE_ENTITY = BLOCK_ENTITY_TYPES.register(
            "coffee_machine", () -> new BlockEntityType<>(CoffeeMachineBlockEntity::new, COFFEE_MACHINE.get()));
    public static final Supplier<BlockEntityType<SamovarBlockEntity>> SAMOVAR_ENTITY = BLOCK_ENTITY_TYPES.register(
            "samovar", () -> new BlockEntityType<>(SamovarBlockEntity::new, SAMOVAR.get()));
    public static final Supplier<BlockEntityType<CocoaPotBlockEntity>> COCOA_POT_ENTITY = BLOCK_ENTITY_TYPES.register(
            "cocoa_pot", () -> new BlockEntityType<>(CocoaPotBlockEntity::new, COCOA_POT.get()));

    private DrinkCafe() {}

    static void init() {}

    /** Every café machine, in the order of the line. */
    public static List<DeferredBlock<? extends DrinkMachineBlock>> blocks() {
        return List.of(TEA_ROLLER, TEA_TRAY, SAMOVAR, COFFEE_ROASTER, COFFEE_MACHINE, COCOA_POT);
    }

    /** What is made on the way, in the order of the line. */
    public static List<DeferredItem<Item>> goods() {
        return List.of(WITHERED_TEA_LEAVES, ROLLED_TEA_LEAVES, OXIDIZED_TEA_LEAVES, BLACK_TEA_LEAVES, GREEN_COFFEE_BEANS, ROASTED_COFFEE_BEANS,
                GROUND_COFFEE, ROASTED_COCOA_BEANS, COCOA_POWDER);
    }

    /** Every block entity type of a café machine, for their capabilities. */
    public static List<Supplier<? extends BlockEntityType<? extends DrinkMachineBlockEntity>>> entities() {
        return List.of(TEA_ROLLER_ENTITY, TEA_TRAY_ENTITY, SAMOVAR_ENTITY, COFFEE_ROASTER_ENTITY, COFFEE_MACHINE_ENTITY, COCOA_POT_ENTITY);
    }

    /** The machines and what is made on the way, into the creative tab. */
    public static void tab(CreativeModeTab.Output output) {
        blocks().forEach(block -> output.accept(block.get()));
        goods().forEach(item -> output.accept(item.get()));
    }

    private static BlockBehaviour.Properties wood(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F).sound(BlockSoundSets.WOOD).noOcclusion().forceSolidOn();
    }
}
