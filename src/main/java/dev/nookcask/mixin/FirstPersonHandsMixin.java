package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.drink.HandDrinks;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A glass drunk empty stays in the hand: the game would put it away, full again as it went, and bring an empty one up, as it
 * does with one thing changed for another.
 */
@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsMixin {
    @ModifyReturnValue(method = "shouldInstantlyReplaceVisibleItem", at = @At("RETURN"))
    private boolean nookcask$drunkUp(boolean atOnce, ItemStack seen, ItemStack held, LocalPlayer player) {
        return atOnce || HandDrinks.in(seen) != null && held.is(seen.getItem()) && HandDrinks.in(held) == null;
    }
}
