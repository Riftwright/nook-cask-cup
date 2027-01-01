package dev.nookcask.bottling;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nookcask.NookCask;
import dev.nookcask.machine.DrinkRecipes;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What a drink is bottled in, as a data map on liquids ({@code nookcask:bottling}) a datapack can add to: {@code amount}
 * mB of the liquid in the empty {@code bottle}, shut with one {@code closure} (an item, a {@code #tag} or a list), make
 * one {@code result} - wine and spirits in a corked bottle of three glasses, beer in a capped bottle of one. The Bottler
 * does it ({@link BottlerBlockEntity}). Synced to the client, as the machines' tables are: its Bottler knows what it
 * takes, and a recipe viewer shows it, on a server too.
 * <p>
 * A bottled drink of ours holds its glasses ({@link BottledDrinkItem#servings}, {@link BottledDrinkItem#GLASS} mB each):
 * its {@code amount} may be left out, and one that is not what the bottle holds is refused, so a datapack cannot bottle
 * a litre into a bottle of three glasses. Any other result needs its {@code amount}.
 */
public record Bottling(Holder<Item> bottle, Ingredient closure, Holder<Item> result, int amount) {
    private static final Codec<Holder<Item>> ITEM = Item.CODEC;
    public static final Codec<Bottling> CODEC = RecordCodecBuilder.<Bottling>create(i -> i.group(
            ITEM.fieldOf("bottle").forGetter(Bottling::bottle),
            Ingredient.CODEC.fieldOf("closure").forGetter(Bottling::closure),
            ITEM.fieldOf("result").forGetter(Bottling::result),
            Codec.intRange(1, 4_000).optionalFieldOf("amount").forGetter(b -> Optional.of(b.amount())))
            .apply(i, (bottle, closure, result, amount) -> new Bottling(bottle, closure, result, amount.orElse(holds(result)))))
            .validate(Bottling::inStep);

    public static final DataMapType<Fluid, Bottling> MAP = DataMapType.builder(NookCask.id("bottling"), Registries.FLUID, CODEC)
            .synced(CODEC, false).build();

    /** mB {@code result} holds when it is a bottled drink of ours (its glasses), else 0: it is not ours to say. */
    public static int holds(Holder<Item> result) {
        return result.value() instanceof BottledDrinkItem bottled ? bottled.servings() * BottledDrinkItem.GLASS : 0;
    }

    /** An entry whose amount is what its bottle holds; one with none, or another, refused with why. */
    private static DataResult<Bottling> inStep(Bottling bottling) {
        int holds = holds(bottling.result());
        if (holds > 0 && bottling.amount() != holds) {
            return DataResult.error(() -> bottling.result().getRegisteredName() + " holds " + holds + " mB (its glasses), not "
                    + bottling.amount());
        }
        if (bottling.amount() < 1) {
            return DataResult.error(() -> "bottling into " + bottling.result().getRegisteredName() + " needs an amount");
        }
        return DataResult.success(bottling);
    }

    /** How {@code fluid} is bottled, or null when it is not. */
    public static @Nullable Bottling of(@Nullable Fluid fluid) {
        return DrinkRecipes.of(MAP, fluid);
    }

    /** Whether {@code stack} is an empty bottle some drink is bottled in. */
    public static boolean isBottle(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.FLUID.getDataMap(MAP).values().stream().anyMatch(b -> stack.is(b.bottle()));
    }

    /** Whether {@code closure} shuts {@code bottle} with some drink in it: a cork a wine bottle, a crown cap a beer bottle. */
    public static boolean shuts(ItemStack closure, ItemStack bottle) {
        return BuiltInRegistries.FLUID.getDataMap(MAP).values().stream().anyMatch(b -> bottle.is(b.bottle()) && b.closure().test(closure));
    }

    /** Whether {@code stack} shuts some drink's bottle: a cork, a crown cap. */
    public static boolean isClosure(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.FLUID.getDataMap(MAP).values().stream().anyMatch(b -> b.closure().test(stack));
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void register(RegisterDataMapTypesEvent event) {
            event.register(MAP);
        }
    }
}
