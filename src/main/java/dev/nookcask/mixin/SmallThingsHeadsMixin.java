package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.nookcask.client.DrinkTints;
import net.minecraft.client.resources.model.geometry.BakedQuad;

/**
 * One of our glasses in a mixed set of small things, a drink in it: the drink's head has a tint of its own
 * ({@link DrinkTints}). Nookworks draws each thing of a set with two tints, the water's and the drink's, so the head was
 * drawn in the drink's colour, and beer lost its foam when a candle was set beside it.
 */
@Mixin(targets = "dev.nookworks.client.render.SmallThingsModel$Moved")
abstract class SmallThingsHeadsMixin {
    /** {@code tints}: the thing's place in the set times two, as Nookworks counts them on. */
    @WrapOperation(method = "move(Lnet/minecraft/client/resources/model/geometry/BakedQuad;FFI)Lnet/minecraft/client/resources/model/geometry/BakedQuad;",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"))
    private static int nookcask$head(int index, int last, Operation<Integer> min, BakedQuad quad, float dx, float dz, int tints) {
        return index >= DrinkTints.HEADS ? DrinkTints.MIXED_HEADS + tints / 2 - tints : min.call(index, last);
    }
}
