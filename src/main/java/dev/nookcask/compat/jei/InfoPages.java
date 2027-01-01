package dev.nookcask.compat.jei;

import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMilk;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.compat.jei.CjkLines;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * The items with a JEI info page, and its text's key (tools/lang_info.py): only what a player would not find out by
 * looking, and no page of a machine's table tells. Apart from JEI's own classes, so a headless test reads it.
 */
public final class InfoPages {
    private InfoPages() {}

    /**
     * {@code page} as JEI can show it, {@code width} wide: Japanese and Chinese broken into lines here, as Nookworks breaks its
     * own ({@link CjkLines}), anything else as it is. JEI breaks a text at its spaces and hyphenates what is too long for a
     * line; with none, every line of theirs ended in a "-".
     */
    public static Component fitted(Component page, int width, ToIntFunction<String> measure) {
        String text = page.getString();
        return CjkLines.needed(text) ? Component.literal(CjkLines.wrap(text, width, measure)) : page;
    }

    public static void each(BiConsumer<ItemLike, MutableComponent> page) {
        for (ItemLike cork : new ItemLike[] {DrinkCrops.CORK_BARK, DrinkCrops.CORK_OAK_SAPLING_ITEM, DrinkCrops.CORK_OAK_LOG_ITEM,
                DrinkCrops.STRIPPED_CORK_OAK_LOG}) {
            page.accept(cork, Component.translatable("jei.nookcask.info.cork"));
        }
        DrinkCrops.varieties().forEach(variety -> page.accept(variety.cutting(), Component.translatable("jei.nookcask.info.vines")));
        page.accept(DrinkCrops.TRELLIS_POST_ITEM, Component.translatable("jei.nookcask.info.vines"));
        page.accept(DrinkCrops.TRELLIS_WIRE, Component.translatable("jei.nookcask.info.vines"));
        page.accept(DrinkCrops.TEA_SEEDS, Component.translatable("jei.nookcask.info.planting"));
        page.accept(DrinkCrops.COFFEE_SEEDLING, Component.translatable("jei.nookcask.info.planting"));
        page.accept(DrinkCrops.HOP_RHIZOME, Component.translatable("jei.nookcask.info.hops"));
        page.accept(DrinkCrops.HOP_POLE_ITEM, Component.translatable("jei.nookcask.info.hops"));
        page.accept(DrinkCrops.TRELLIS_WIRE, Component.translatable("jei.nookcask.info.hops"));
        // what is picked from them: a player who looks up the grapes is told what to plant (and that comes out of the Sifter)
        DrinkCrops.varieties().forEach(variety -> picked(page, variety.grapes(), variety.cutting()));
        picked(page, DrinkCrops.TEA_LEAVES, DrinkCrops.TEA_SEEDS);
        picked(page, DrinkCrops.COFFEE_CHERRIES, DrinkCrops.COFFEE_SEEDLING);
        picked(page, DrinkCrops.HOPS, DrinkCrops.HOP_RHIZOME);
        picked(page, DrinkCrops.BARLEY_GRAIN, DrinkCrops.BARLEY_SEEDS);
        page.accept(DrinkBar.BEER_TAP, Component.translatable("jei.nookcask.info.beer_tap"));
        page.accept(DrinkBar.KEG, Component.translatable("jei.nookcask.info.beer_tap"));
        page.accept(DrinkBar.TEAPOT_ITEM, Component.translatable("jei.nookcask.info.teapot"));
        page.accept(DrinkMilk.BOTTLE, Component.translatable("jei.nookcask.info.milk"));
        for (ItemLike part : new ItemLike[] {DrinkVessels.SAUCERLESS_TEA_CUP, DrinkVessels.SAUCERLESS_COFFEE_CUP, DrinkVessels.SAUCER}) {
            page.accept(part, Component.translatable("jei.nookcask.info.saucer")); // (there is no recipe for a cup without one)
        }
        DrinkVessels.all().forEach(vessel -> page.accept(vessel, Component.translatable("jei.nookcask.info.cheers")));
        page.accept(ModBlocks.WINE_GLASS, Component.translatable("jei.nookcask.info.cheers"));
        page.accept(ModBlocks.MUG, Component.translatable("jei.nookcask.info.cheers"));
        page.accept(DrinkBottling.BOTTLER_ITEM, Component.translatable("jei.nookcask.info.bottler"));
        for (ItemLike cheese : new ItemLike[] {DrinkKitchen.CHEESE_WHEEL_ITEM, DrinkKitchen.CHEESE, DrinkKitchen.AGED_CHEESE}) {
            page.accept(cheese, Component.translatable("jei.nookcask.info.cheese"));
        }
        DrinkBottling.bottled().forEach(bottle -> page.accept(bottle, Component.translatable("jei.nookcask.info.bottled")));
        DrinkLiquids.all().stream().filter(liquid -> liquid.bottle() != null)
                .forEach(liquid -> page.accept(liquid.bottle(), Component.translatable("jei.nookcask.info.bottled")));
    }

    private static void picked(BiConsumer<ItemLike, MutableComponent> page, ItemLike crop, ItemLike planted) {
        page.accept(crop, Component.translatable("jei.nookcask.info.picked", new ItemStack(planted).getHoverName()));
    }
}
