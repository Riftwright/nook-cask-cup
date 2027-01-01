package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookcask.machine.Heat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;

/**
 * A campfire right under a machine of ours sends up no smoke of its own, as one under Nookworks' pots on their grate: the column came
 * up through the machine and hid its front, and the cup set there (a newcomer's play, 2026-12-25). The machine's own steam still shows.
 */
@Mixin(CampfireBlock.class)
abstract class CampfireSmokeMixin {
    @Inject(method = "makeParticles", at = @At("HEAD"), cancellable = true)
    private static void nookcask$noSmokeThroughMachines(Level level, BlockPos pos, boolean isSignalFire, boolean smoking, CallbackInfo ci) {
        if (Heat.covers(level.getBlockState(pos.above()))) {
            ci.cancel();
        }
    }
}
