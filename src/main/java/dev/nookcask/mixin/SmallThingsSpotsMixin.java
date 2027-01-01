package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.nookcask.drink.Saucers;
import dev.nookworks.decor.SmallThingsBlockEntity;
import net.minecraft.core.Direction;

/**
 * Cups and saucers mixed on a block, and nothing else with them, stand where cups alike do: Nookworks lays mixed things out its own
 * way, and the other cups changed places as one was taken from its saucer ({@link Saucers}).
 */
@Mixin(SmallThingsBlockEntity.class)
abstract class SmallThingsSpotsMixin {
    @WrapOperation(method = "spots()[[D", at = @At(value = "INVOKE",
            target = "Ldev/nookworks/decor/SmallThingsLayout;spots([D[ZLnet/minecraft/core/Direction;)[[D"))
    private double[][] nookcask$asCups(double[] half, boolean[] front, Direction facing, Operation<double[][]> spots) {
        double[][] cups = Saucers.spots(((SmallThingsBlockEntity) (Object) this).things(), facing);
        return cups != null ? cups : spots.call(half, front, facing);
    }
}
