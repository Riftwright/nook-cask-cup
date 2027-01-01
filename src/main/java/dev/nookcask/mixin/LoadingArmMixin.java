package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Nook Technology's Loading Arm pays for each swing out of its machine's power, and feeds one with none of its own for
 * nothing - but it knows only Nookworks' Sifter as such. On a Bottler, which is turned and holds no power, it waited for
 * power that could never come, holding all the belt carried back (a line built and run, 2026-12-21).
 */
@Mixin(LoadingArmBlockEntity.class)
abstract class LoadingArmMixin {
    @ModifyReturnValue(method = "pay(Lnet/minecraft/world/level/block/entity/BlockEntity;)Z", at = @At("RETURN"))
    private static boolean nookcask$hasNoPowerOfItsOwn(boolean paid, BlockEntity machine) {
        return paid || machine instanceof DrinkMachineBlockEntity drink && drink.energy().getCapacityAsLong() <= 0;
    }
}
