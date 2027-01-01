package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.drink.HandDrinks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

/** A vessel with a drink in it is raised to the mouth and drunk, as a potion is ({@link HandDrinks}): how, and how long. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyReturnValue(method = "getUseAnimation", at = @At("RETURN"))
    private ItemUseAnimation nookcask$drunk(ItemUseAnimation animation) {
        return animation == ItemUseAnimation.NONE && HandDrinks.in((ItemStack) (Object) this) != null ? ItemUseAnimation.DRINK : animation;
    }

    @ModifyReturnValue(method = "getUseDuration", at = @At("RETURN"))
    private int nookcask$drinkingTime(int duration, LivingEntity user) {
        return duration == 0 && HandDrinks.in((ItemStack) (Object) this) != null ? HandDrinks.TICKS : duration;
    }
}
