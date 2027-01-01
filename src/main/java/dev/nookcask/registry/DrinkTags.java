package dev.nookcask.registry;

import dev.nookcask.NookCask;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

/**
 * The item tags the machines find their goods by, so a machine is not tied to the plants that make them (grown from the
 * Sifter's finds) - and a pack may add its own: another mod's grapes in {@code #nookcask:red_grapes}, its hops in
 * {@code #c:crops/hops}.
 */
public final class DrinkTags {
    public static final TagKey<Item> RED_GRAPES = item(NookCask.id("red_grapes"));
    public static final TagKey<Item> WHITE_GRAPES = item(NookCask.id("white_grapes"));
    public static final TagKey<Item> HOPS = item(Identifier.fromNamespaceAndPath("c", "crops/hops"));
    public static final TagKey<Item> BARLEY = item(Identifier.fromNamespaceAndPath("c", "crops/barley"));
    /** What a Charcoal Filter's bed is packed with: charcoal (not coal: it would taint the spirit). */
    public static final TagKey<Item> FILTER_CHARCOAL = item(NookCask.id("filter_charcoal"));

    /** Beer, ours and another mod's: it is heard to froth as the Beer Tap draws it. */
    public static final TagKey<Fluid> BEER = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "beer"));

    private DrinkTags() {}

    private static TagKey<Item> item(Identifier id) {
        return TagKey.create(Registries.ITEM, id);
    }
}
