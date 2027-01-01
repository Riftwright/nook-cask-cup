package dev.nookcask.drink;

import dev.nookcask.NookCask;
import dev.nookcask.registry.DrinkEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Warmth (ぬくもり): after a hot drink or a spirit, the cold does not get in - neither powder snow nor 26.4's Freezing
 * effect (a Frostbite's blow, a potion or arrow of Freezing) freezes the drinker while it lasts (the user, 2026-12-08:
 * the winter update's ice caves, 「ロシアっぽいお酒」). Its frost is thawed every tick, so it never freezes through, and
 * the Freezing effect is refused while it lasts, as vanilla refuses it a mob immune to freezing ({@link #refuseFreezing}):
 * no icon, particles or sound for a cold that does nothing. A warming drink takes off a Freezing already there
 * ({@link Drinks#warm}).
 */
@EventBusSubscriber(modid = NookCask.MODID)
public class WarmthEffect extends MobEffect {
    public WarmthEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xF29A3A);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
        if (mob.getTicksFrozen() > 0) {
            mob.setTicksFrozen(0);
        }
        return true;
    }

    @SubscribeEvent
    static void refuseFreezing(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(MobEffects.FREEZING) && event.getEntity().hasEffect(DrinkEffects.WARMTH)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
