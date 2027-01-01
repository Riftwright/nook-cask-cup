package dev.nookcask.client;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.drink.DrinkBottleItem;
import dev.nookcask.drink.HandDrinks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * A drink finished with the button still held down leaves its empty glass in the hand: the button held on does nothing
 * more until it is let go. (The game clicks again at once, which set the empty glass down on the table aimed at.)
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class OneDrinkAPress {
    private static boolean heldOn;

    private OneDrinkAPress() {}

    @SubscribeEvent
    static void onDrunk(LivingEntityUseItemEvent.Finish event) {
        ItemStack stack = event.getItem();
        if (event.getEntity() == Minecraft.getInstance().player && (HandDrinks.in(stack) != null
                || stack.getItem() instanceof BottledDrinkItem || stack.getItem() instanceof DrinkBottleItem)) {
            heldOn = true;
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Pre event) {
        if (heldOn && !Minecraft.getInstance().options.keyUse.isDown()) {
            heldOn = false;
        }
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (heldOn && event.isUseItem()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}
