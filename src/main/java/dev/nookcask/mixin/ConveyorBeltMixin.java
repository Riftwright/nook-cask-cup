package dev.nookcask.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.bottling.BeltOnward;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;

/**
 * Nook Technology's Conveyor Belt holds the empty bottles a Bottler over the next belt fills at its end, as it holds for
 * a Loading Arm what the arm's machine takes: they wait there for the Bottler to take them
 * ({@link BottlerBlockEntity#holdsBack}), while everything else rides on under it.
 */
@Mixin(ConveyorBeltBlockEntity.class)
abstract class ConveyorBeltMixin implements BeltOnward {
    @Shadow
    private @Nullable BlockPos onward(Level level, int sign) {
        throw new AssertionError();
    }

    @Shadow
    public abstract int speed();

    @Shadow
    public abstract boolean running();

    @Shadow
    public abstract boolean jammed();

    @Override
    public boolean nookcask$carries() {
        return this.running() || this.jammed();
    }

    @Override
    public @Nullable BlockPos nookcask$carriesTo(Level level) {
        return this.onward(level, this.speed() < 0 ? -1 : 1);
    }

    @ModifyReturnValue(method = "stops(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/entity/Entity;ZLnet/minecraft/core/Direction;)Z",
            at = @At("RETURN"))
    private boolean nookcask$waitsForTheBottler(boolean stops, Level level, int sign, Entity entity, boolean flat, @Nullable Direction aside) {
        if (stops || aside != null || !flat || !(entity instanceof ItemEntity item)) {
            return stops;
        }
        BlockPos next = this.onward(level, sign);
        return next != null && level.isLoaded(next.above()) && level.getBlockEntity(next.above()) instanceof BottlerBlockEntity bottler
                && bottler.holdsBack(item.getItem());
    }
}
