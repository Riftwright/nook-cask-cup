package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.nookcask.client.TreatSeen;
import dev.nookcask.drink.Treats;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** What is in a glass sinks by the ticks it is in use; a villager's, which is not in a hand of theirs, by those they have been drinking. */
@Mixin(UseDuration.class)
abstract class UseDurationMixin {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void nookcask$villagers(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed, CallbackInfoReturnable<Float> info) {
        if (owner != null && owner.asLivingEntity() instanceof AbstractVillager villager && Treats.drinks(villager) && !((UseDuration) (Object) this).remaining()
                && villager.getUseItem() != stack) {
            info.setReturnValue((float) TreatSeen.time(villager));
        }
    }
}
