package dev.nookcask.drink;

import java.util.List;

import dev.nookcask.NookCask;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkEffects;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * What a drink does, a glass of it (a bottle, 250 mB, or a set-down glass or mug drunk with an empty hand): a little
 * food, an effect of its own, and for wine, beer and spirits a level of {@link TipsyEffect}, for hot drinks and spirits
 * {@link WarmthEffect}. Tea and coffee clear a level of tipsiness. Numbers for a first try (2026-12-08).
 */
public final class Drinks {
    private static final int SECOND = 20;
    /** How long a level of tipsiness lasts before it wears down to the next. */
    public static final int TIPSY_TICKS = 90 * SECOND;
    /** The most levels of tipsiness: Tipsy V. */
    static final int TIPSY_MOST = 4;

    /** One drink's: food, effects, warmth (ticks), tipsy levels added (negative: cleared). */
    public record Drink(int nutrition, float saturation, List<Pattern> effects, int warmth, int tipsy) {}

    /** An effect as a drink gives it; a fresh instance each time. */
    public record Pattern(Holder<MobEffect> effect, int ticks, int amplifier) {
        MobEffectInstance make() {
            return given(this.effect, this.ticks, this.amplifier);
        }
    }

    /** An effect as a drink gives it: its icon on the screen, and none of a potion's swirls about whoever sits over a cup of tea. */
    private static MobEffectInstance given(Holder<MobEffect> effect, int ticks, int amplifier) {
        return new MobEffectInstance(effect, ticks, amplifier, false, false, true);
    }

    private Drinks() {}

    /** What a glass of {@code liquid} does; nothing for what is not a drink. */
    public static Drink of(Liquid liquid) {
        return switch (liquid) {
            // wine: the red mends a little, the white is light and quick
            case RED_WINE -> new Drink(1, 0.4F, List.of(new Pattern(MobEffects.REGENERATION, 10 * SECOND, 0)), 0, 1);
            case WHITE_WINE -> new Drink(1, 0.4F, List.of(new Pattern(MobEffects.SPEED, 30 * SECOND, 0)), 0, 1);
            // beer is liquid bread: a little more food, and a cushion
            case BEER -> new Drink(2, 0.6F, List.of(new Pattern(MobEffects.ABSORPTION, 45 * SECOND, 0)), 0, 1);
            // spirits warm and steady
            case WHISKY -> new Drink(0, 0.0F, List.of(new Pattern(MobEffects.RESISTANCE, 45 * SECOND, 0)), 120 * SECOND, 2);
            case VODKA -> new Drink(0, 0.0F, List.of(new Pattern(MobEffects.STRENGTH, 30 * SECOND, 0)), 240 * SECOND, 2);
            // tea and coffee wake you up; cocoa fills and warms
            case BLACK_TEA -> new Drink(1, 0.6F, List.of(new Pattern(MobEffects.REGENERATION, 4 * SECOND, 0)), 90 * SECOND, -1);
            case COFFEE -> new Drink(1, 0.4F, List.of(new Pattern(MobEffects.HASTE, 90 * SECOND, 0),
                    new Pattern(MobEffects.SPEED, 30 * SECOND, 0)), 60 * SECOND, -1);
            case HOT_COCOA -> new Drink(3, 0.6F, List.of(new Pattern(MobEffects.REGENERATION, 3 * SECOND, 0)), 180 * SECOND, 0);
            default -> new Drink(0, 0.0F, List.of(), 0, 0);
        };
    }

    /** {@code drinker} drinks a glass of {@code liquid}: its effects, warmth and tipsiness (the food is the caller's). */
    public static void drink(LivingEntity drinker, Liquid liquid) {
        if (drinker.level().isClientSide()) {
            return;
        }
        Drink drink = of(liquid);
        drink.effects().forEach(pattern -> drinker.addEffect(pattern.make()));
        Caffeine.drunk(drinker, liquid);
        if (drinker instanceof ServerPlayer player) {
            award(player, "first_drink");
        }
        if (drink.warmth() > 0) {
            warm(drinker, drink.warmth());
        }
        if (drink.tipsy() != 0) {
            tipsy(drinker, drink.tipsy());
        }
    }

    /** Something warm in the belly: Warmth for {@code ticks}, or what is left of more, and the frost gone. */
    public static void warm(LivingEntity one, int ticks) {
        if (one.level().isClientSide()) {
            return;
        }
        MobEffectInstance warm = one.getEffect(DrinkEffects.WARMTH);
        int left = warm == null ? 0 : warm.getDuration();
        one.addEffect(given(DrinkEffects.WARMTH, Math.max(left, ticks), 0));
        one.setTicksFrozen(0);
        one.removeEffect(net.minecraft.world.effect.MobEffects.FREEZING); // 26.4's: refused from now on (WarmthEffect)
    }

    /** Something eaten with the drinks: for {@code ticks}, or what is left of more, each goes to the head a level less. */
    public static void snack(LivingEntity one, int ticks) {
        if (one.level().isClientSide()) {
            return;
        }
        MobEffectInstance lined = one.getEffect(DrinkEffects.LINED_STOMACH);
        one.addEffect(given(DrinkEffects.LINED_STOMACH, Math.max(lined == null ? 0 : lined.getDuration(), ticks), 0));
    }

    /** One of the tab's advancements the game knows nothing of (tools/lang_advancements.py): a drink had, from whatever it was in; glasses clinked. */
    static void award(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(NookCask.id(name));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "done");
        }
    }

    /** A glass drunk from the table: the food too, as from a bottle. */
    public static void sip(Player player, Liquid liquid) {
        Drink drink = of(liquid);
        if (drink.nutrition() > 0) {
            player.getFoodData().eat(drink.nutrition(), drink.saturation());
        }
        drink(player, liquid);
    }

    /**
     * Adds {@code levels} of a drink's tipsiness, as many as the drinker's {@link Tolerance} makes of them - one less on a stomach
     * lined with cheese ({@link #snack}) - or takes them
     * off (tea, coffee), up to Tipsy V; each fresh level lasts {@link #TIPSY_TICKS}. It wears off a level at a time: the
     * levels under the top one are held in it as vanilla holds a weaker effect under a stronger one (a hidden effect, each
     * running {@link #TIPSY_TICKS} longer than the one above it), so the game itself steps it down, saved and all.
     */
    public static void tipsy(LivingEntity drinker, int levels) {
        int change = levels > 0 ? Math.max(0, Tolerance.taken(drinker, levels) - (drinker.hasEffect(DrinkEffects.LINED_STOMACH) ? 1 : 0)) : levels;
        if (change == 0) {
            return;
        }
        MobEffectInstance now = drinker.getEffect(DrinkEffects.TIPSY);
        int had = now == null ? 0 : now.getAmplifier() + 1;
        int will = Math.max(0, Math.min(TIPSY_MOST + 1, had + change));
        if (now != null) {
            drinker.removeEffect(DrinkEffects.TIPSY);
        }
        if (will > 0) {
            drinker.addEffect(levels(will));
        }
    }

    /** Tipsy at {@code will} levels, the ones under it held in it, each to begin as the one above runs out. */
    static MobEffectInstance levels(int will) {
        MobEffectInstance under = null;
        for (int amplifier = 0; amplifier < will; amplifier++) {
            under = new MobEffectInstance(DrinkEffects.TIPSY, TIPSY_TICKS * (will - amplifier), amplifier, false, false, true, under);
        }
        return under;
    }
}
