package dev.nookcask.drink;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Tipsy (ほろ酔い): a glass of wine or beer is a level, a spirit two ({@link Drinks}). One or two levels do nothing but
 * show; from the third the drinker's head swims now and then (vanilla's nausea, a few seconds), from the fifth they
 * walk a little slow as well. It wears off a level at a time ({@link Drinks#levels}). How many levels a glass brings is
 * each player's own ({@link Tolerance}, the user, 2026-12-08); what the levels do is the light first try.
 */
public class TipsyEffect extends MobEffect {
    public TipsyEffect() {
        super(MobEffectCategory.NEUTRAL, 0xC8566E);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return amplifier >= 2 && tickCount % 200 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
        if (amplifier >= 2 && mob.getRandom().nextInt(3) == 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, true));
        }
        if (amplifier >= 4) {
            mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 220, 0, false, false, true));
        }
        return true;
    }
}
