package dev.nookcask.registry;

import static dev.nookcask.registry.DrinkRegistries.BLOCKS;
import static dev.nookcask.registry.DrinkRegistries.FLUIDS;
import static dev.nookcask.registry.DrinkRegistries.ITEMS;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nookcask.drink.DrinkBottleItem;
import dev.nookcask.liquid.Liquid;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.KeptFluid;
import dev.nookworks.fluid.LiquidCauldronBlock;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Each {@link Liquid} as NeoForge and Nookworks know a liquid: its fluid (one fluid since 26.4, its flowing forms states
 * of it, as Nookworks' own {@link KeptFluid}s), the block it is when poured out, its bucket and its cauldron (a bucket in three levels, filled and drained by pipes, as Nookworks'
 * own liquids' cauldrons are); for a drink also its bottle (a quarter of a bucket, in Nookworks' bottle table, so Copper
 * Tanks, machine gauges and dispensers fill and pour it).
 */
public final class DrinkLiquids {
    /** One liquid's registrations. */
    public record Set(Liquid liquid, DeferredHolder<Fluid, FlowingFluid> source, DeferredBlock<LiquidBlock> block, DeferredItem<BucketItem> bucket,
            @Nullable DeferredItem<DrinkBottleItem> bottle, DeferredBlock<LiquidCauldronBlock> cauldron,
            CauldronInteraction.Dispatcher interactions) {}

    private static final Map<Liquid, Set> SETS = new EnumMap<>(Liquid.class);

    private DrinkLiquids() {}

    static void init() {
        for (Liquid liquid : Liquid.values()) {
            SETS.put(liquid, make(liquid));
        }
    }

    public static Set of(Liquid liquid) {
        return SETS.get(liquid);
    }

    public static List<Set> all() {
        return List.copyOf(SETS.values());
    }

    /** The liquid's fluid (still and flowing are its states). */
    public static FlowingFluid fluid(Liquid liquid) {
        return of(liquid).source().get();
    }

    /** The colour {@code fluid} is shown in on a screen: ours in its own - must, wort and wash too, which no glass holds. */
    public static int colour(Fluid fluid) {
        Liquid ours = liquidOf(fluid);
        return 0xFF000000 | (ours != null ? ours.color() : TablewareDrinks.color(fluid));
    }

    /** Which of ours {@code fluid} is, or null for anything else. */
    public static @Nullable Liquid liquidOf(@Nullable Fluid fluid) {
        if (fluid == null) {
            return null;
        }
        for (Set set : SETS.values()) {
            if (fluid == set.source().get()) {
                return set.liquid();
            }
        }
        return null;
    }

    private static Set make(Liquid liquid) {
        String id = liquid.id();
        // thick ones (red must, hot cocoa) creep, as NeoForge's viscosity had them up to 26.3: two levels lost a block, a
        // spread every 10 ticks, a body slowed more in them (keeping 0.7 of its speed a tick, water's 0.8) and pushed less
        boolean thick = liquid.viscosity() > 2_000;
        // the holders are made before the properties that name them, which are read only when the fluid is made
        @SuppressWarnings("unchecked")
        DeferredBlock<LiquidBlock>[] block = new DeferredBlock[1];
        @SuppressWarnings("unchecked")
        DeferredItem<BucketItem>[] bucket = new DeferredItem[1];
        DeferredHolder<Fluid, FlowingFluid> fluid = FLUIDS.register(id, () -> new KeptFluid(
                KeptFluid.properties(id, bucket[0], thick ? 0.7F : 0.8F).descriptionId("block.nookcask." + id),
                () -> block[0].get(), 4, thick ? 2 : 1, thick ? 10 : 5, thick ? 0.007 : 0.010, false));
        block[0] = BLOCKS.registerBlock(id, p -> new LiquidBlock(fluid.get(), p),
                p -> p.mapColor(MapColor.WATER).replaceable().noCollision().strength(100.0F).pushReaction(PushReaction.POPPED)
                        .noLootTable().liquid().noSound());
        bucket[0] = ITEMS.registerItem(id + "_bucket", p -> new BucketItem(fluid.get(), p),
                p -> p.craftRemainder(Items.BUCKET).stacksTo(1));
        DeferredItem<DrinkBottleItem> bottle = liquid.drink()
                ? ITEMS.registerItem(id + "_bottle", p -> new DrinkBottleItem(liquid, p), p -> DrinkBottleItem.properties(p, liquid)) : null;
        // every liquid has its cauldron, the ones made on the way too: Nook Technology gives any other mod's bucket with
        // no cauldron of its own its Liquid Cauldron
        CauldronInteraction.Dispatcher interactions = new CauldronInteraction.Dispatcher();
        DeferredBlock<LiquidCauldronBlock> cauldron = BLOCKS.registerBlock(id + "_cauldron",
                p -> new LiquidCauldronBlock(interactions, LiquidCauldronBlock.Touch.NONE, p),
                p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F).noOcclusion());
        return new Set(liquid, fluid, block[0], bucket[0], bottle, cauldron, interactions);
    }
}
