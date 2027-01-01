package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.drink.DrinkingPose;
import dev.nookcask.drink.HandDrinks;
import net.minecraft.world.entity.player.Player;

/** One who drinks faces the way they look, as behind a shield: with the head turned over the far shoulder no arm would reach the lips. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @ModifyReturnValue(method = "getMaxHeadRotationRelativeToBody", at = @At("RETURN"))
    private float nookcask$facesTheGlass(float turned) {
        Player player = (Player) (Object) this;
        return player.isUsingItem() && HandDrinks.in(player.getUseItem()) != null
                ? Math.min(turned, DrinkingPose.neck(player.getTicksUsingItem())) : turned;
    }
}
