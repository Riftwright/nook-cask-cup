package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.fluid.CopperTankBlockEntity;
import net.minecraft.world.level.material.Fluid;

/**
 * Nookworks' Copper Tank holds the add-on's liquids too, as its pipes carry them (CopperPipeMixin): a tank of wine by the
 * fermenters, of beer by the taps, of must or wort between the machines, filled and drawn by bucket and bottle. Nookworks'
 * list of what it holds is its own, so this adds to it, as Nook Technology's tanks of tar do. Milk too, for the Cocoa
 * Pot's line.
 */
@Mixin(CopperTankBlockEntity.class)
abstract class CopperTankMixin {
    @ModifyReturnValue(method = "holds(Lnet/minecraft/world/level/material/Fluid;)Z", at = @At("RETURN"))
    private static boolean nookcask$holdsDrinks(boolean holds, Fluid fluid) {
        return holds || DrinkLiquids.liquidOf(fluid) != null || CocoaPotBlockEntity.milk(fluid);
    }
}
