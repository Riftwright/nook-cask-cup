package dev.nookcask.registry;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlesTogether;
import dev.nookcask.drink.Drinks;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.Saucers;
import dev.nookcask.liquid.Liquid;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.LiquidCauldrons;
import dev.nookworks.fluid.LiquidDispensing;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.RegisterCauldronFluidContentEvent;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;

/**
 * The add-on's liquids made known to Nookworks and the game: the drinks' bottles to Nookworks' bottle table (tanks,
 * gauges, dispensers, glasses), every bucket to its dispensers (poured out and taken back up as water is, filled and
 * emptied at a tank in front), the drinks to its tableware (a sip: {@link Drinks#sip}), and every liquid's cauldron to
 * the game (a bucket fills any cauldron, an empty bucket takes a full one back, pipes fill and drain them a bucket at a time).
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class DrinkSetup {
    private DrinkSetup() {}

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // on one block with Nookworks' candles, glasses and the like: our bottles and saucers, and a drink there taken up into the hand
            SmallThings.register(BottlesTogether.KIND);
            SmallThings.register(Saucers.KIND);
            TablewareDrinks.register(HandDrinks::takeFromSet);
            if (!CopperTankBlockEntity.holds(DrinkLiquids.fluid(Liquid.BEER))) { // (our hooks are left out where they find nothing, without a word)
                NookCask.LOGGER.warn("Nookworks' Copper Tank takes no drinks: this Nookworks is newer than this Nook Cask & Cup knows; update both");
            }
            for (DrinkLiquids.Set set : DrinkLiquids.all()) {
                LiquidDispensing.bucket(set.bucket().get());
                if (set.bottle() != null) {
                    Bottles.register(set.source().get(), set.bottle().get());
                    Liquid liquid = set.liquid();
                    TablewareDrinks.register(set.source().get(), (player, fluid, vessels) -> {
                        Drinks.sip(player, liquid);
                        return true;
                    });
                }
            }
        });
    }

    @SubscribeEvent
    static void dispatchers(RegisterCauldronInteractionEvent.Dispatcher event) {
        for (DrinkLiquids.Set set : DrinkLiquids.all()) {
            event.register(NookCask.id(set.liquid().id()), set.interactions());
        }
    }

    @SubscribeEvent
    static void interactions(RegisterCauldronInteractionEvent.Interaction event) {
        for (DrinkLiquids.Set set : DrinkLiquids.all()) {
            CauldronInteraction.Dispatcher dispatcher = set.interactions();
            event.registerToAll(set.bucket().get(), (state, level, pos, player, hand, held) -> CauldronInteractions.emptyBucket(
                    level, pos, player, hand, held, LiquidCauldrons.full(set.cauldron().get()), SoundEvents.BUCKET_EMPTY));
            CauldronInteractions.addDefaultInteractions(dispatcher);
            dispatcher.put(Items.BUCKET, (state, level, pos, player, hand, held) -> CauldronInteractions.fillBucket(state, level,
                    pos, player, hand, held, new ItemStack(set.bucket().get()), s -> s.getValue(LayeredCauldronBlock.LEVEL) == 3,
                    SoundEvents.BUCKET_FILL));
        }
    }

    @SubscribeEvent
    static void cauldronFluids(RegisterCauldronFluidContentEvent event) {
        for (DrinkLiquids.Set set : DrinkLiquids.all()) {
            event.register(set.cauldron().get(), set.source().get(), 1000, LayeredCauldronBlock.LEVEL);
        }
    }
}
