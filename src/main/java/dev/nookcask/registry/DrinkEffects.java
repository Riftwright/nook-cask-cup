package dev.nookcask.registry;

import java.util.List;

import dev.nookcask.drink.TipsyEffect;
import dev.nookcask.drink.Caffeine;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.LinedStomachEffect;
import dev.nookcask.drink.Tolerance;
import dev.nookcask.drink.Treats;
import dev.nookcask.drink.WarmthEffect;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * The add-on's own effects - Tipsy, Warmth, a stomach lined with cheese - and what is kept on a drinker: their tolerance
 * ({@link Tolerance}), the caffeine in them, a glass held out, and what a villager has been treated to.
 */
public final class DrinkEffects {
    public static final DeferredHolder<MobEffect, TipsyEffect> TIPSY = DrinkRegistries.MOB_EFFECTS.register("tipsy", TipsyEffect::new);
    public static final DeferredHolder<MobEffect, WarmthEffect> WARMTH = DrinkRegistries.MOB_EFFECTS.register("warmth", WarmthEffect::new);
    public static final DeferredHolder<MobEffect, LinedStomachEffect> LINED_STOMACH = DrinkRegistries.MOB_EFFECTS.register("lined_stomach",
            LinedStomachEffect::new);
    /** A drinker's tolerance and what their last glasses left: kept through death (a client tells it again only when its
     * setting changes), saved with the player. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Tolerance.Drinking>> DRINKING = DrinkRegistries.ATTACHMENT_TYPES.register(
            "drinking", () -> AttachmentType.builder(() -> Tolerance.Drinking.DEFAULT).serialize(Tolerance.Drinking.CODEC).copyOnDeath().build());

    /** The coffee and tea in a drinker, and whether it keeps them awake ({@link Caffeine}): kept as their tolerance is. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Caffeine.Drunk>> CAFFEINE = DrinkRegistries.ATTACHMENT_TYPES.register(
            "caffeine", () -> AttachmentType.builder(() -> Caffeine.Drunk.NONE).serialize(Caffeine.Drunk.CODEC).copyOnDeath().build());

    /** A glass held out to someone, or just clinked ({@link Cheers}): not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Cheers.Glass>> CHEERS = DrinkRegistries.ATTACHMENT_TYPES.register(
            "cheers", () -> AttachmentType.builder(Cheers.Glass::new).build());

    /** What a villager has been treated to ({@link Treats}): saved with them, and told to whoever sees them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Treats.Treat>> TREAT = DrinkRegistries.ATTACHMENT_TYPES.register(
            "treat", () -> AttachmentType.builder(() -> Treats.Treat.NONE).serialize(Treats.Treat.CODEC).sync(Treats.Treat.STREAM_CODEC).build());

    /** The vessels a villager keeps for those who treated them and are away ({@link Treats.Owed}): saved with them, told to nobody. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Treats.Owed>>> OWED = DrinkRegistries.ATTACHMENT_TYPES.register(
            "owed_vessels", () -> AttachmentType.builder(() -> List.<Treats.Owed>of()).serialize(Treats.Owed.CODEC).build());

    private DrinkEffects() {}

    static void init() {}
}
