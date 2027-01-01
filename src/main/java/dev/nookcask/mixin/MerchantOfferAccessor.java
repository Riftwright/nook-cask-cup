package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.item.trading.MerchantOffer;

/** How much a trade is asked for, which makes it dearer: vanilla only lets it go up and down with what is sold. */
@Mixin(MerchantOffer.class)
public interface MerchantOfferAccessor {
    @Accessor("demand")
    void nookcask$setDemand(int demand);
}
