package dev.nookcask.bottling;

import dev.nookcask.drink.SetDownWords;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A bottle of ours, full or empty: a sneaking use on the top of a block sets it down standing there
 * ({@link StandingBottlesBlock}), drawn as its own model. The empty ones go back to the Bottler.
 */
public class StandingBottleItem extends Item {
    public StandingBottleItem(Properties properties) {
        super(properties);
    }

    /**
     * Whether {@code stack} is a bottle a Back Bar Shelf or a Wine Rack keeps: one of ours, or any bottle Nookworks sets
     * down (its data map {@code nookworks:placed_bottle}).
     */
    public static boolean shelved(net.minecraft.world.item.ItemStack stack) {
        return stack.getItem() instanceof StandingBottleItem || dev.nookworks.decor.BottleLook.of(stack) != null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.isSecondaryUseActive()) {
            InteractionResult set = StandingBottlesBlock.setDown(context);
            if (set != InteractionResult.PASS) {
                return set;
            }
        } else if (!context.getItemInHand().has(DataComponents.CONSUMABLE)) {
            SetDownWords.clicked(context.getPlayer(), context.getClickedPos(), context.getClickedFace(), context.getItemInHand()); // (a full one is being drunk)
        }
        return super.useOn(context);
    }
}
