package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.drink.HandDrinks;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Nookworks' tableware, a drink in it: an empty hand takes the vessel up instead of drinking it where it stands
 * ({@link HandDrinks}); and a full one set down sneaking - as a drink in the hand is set down - joins others of its kind,
 * as an empty one does.
 */
@Mixin(TablewareBlock.class)
abstract class TablewareMixin {
    @Inject(method = "sip(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;ILdev/nookworks/decor/TablewareBlockEntity;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true)
    private static void nookcask$takeInHand(BlockState state, Level level, BlockPos pos, Player player, int place, TablewareBlockEntity vessels,
            CallbackInfoReturnable<InteractionResult> result) {
        InteractionResult taken = HandDrinks.take(state, level, pos, player, place, vessels);
        if (taken != null) {
            result.setReturnValue(taken);
        }
    }

    @ModifyReturnValue(method = "canBeReplaced(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/context/BlockPlaceContext;)Z",
            at = @At("RETURN"))
    private boolean nookcask$fullJoinsSneaking(boolean replaced, BlockState state, BlockPlaceContext context) {
        return replaced || context.isSecondaryUseActive() && state.getValue(TablewareBlock.COUNT) < 4
                && context.getItemInHand().is(state.getBlock().asItem()) && HandDrinks.in(context.getItemInHand()) != null;
    }
}
