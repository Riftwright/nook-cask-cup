package dev.nookcask.drink;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Something in the stomach before the wine (おつまみ): after a slice of cheese a drink makes one a level less Tipsy than it would
 * ({@link Drinks#tipsy}; the user, 2026-12-22: 「チーズで酔いにくくなるようにして」). What one is already is not helped.
 */
public class LinedStomachEffect extends MobEffect {
    public LinedStomachEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xF2C14E);
    }
}
