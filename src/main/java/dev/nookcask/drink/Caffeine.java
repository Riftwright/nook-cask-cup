package dev.nookcask.drink;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.nookcask.NookCask;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkEffects;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Too much coffee or tea, and a player lies awake (the user, 2026-12-21: 「コーヒーや紅茶を取りすぎたら、夜寝られなくなる
 * （カフェインを取りすぎて寝れない！と出る）機能が欲しいな。設定でオンオフかえれる。デフォルトはオフ。」): a cup of coffee is two
 * parts, a cup of black tea one; from {@link #TOO_MUCH} parts on a bed is refused, until they have worn off, a part in
 * {@link #WEARS_TICKS}. Three coffees at dusk keep one up for half the night, those of the morning are gone by then.
 * <p>
 * Whether it does is each player's own setting, off unless they turn it on (client/DrinkClientConfig, told to the server
 * as their {@link Tolerance} is). What they have drunk is counted either way.
 */
public final class Caffeine {
    /**
     * Parts from which on there is no sleeping: three coffees, or five teas. Half a part under the five, since the first
     * cup is wearing off while the last is drunk.
     */
    public static final float TOO_MUCH = 4.5F;
    /** The most counted: past this another cup keeps nobody up longer. */
    public static final int MOST = 9;
    /** Ticks a part takes to wear off. */
    public static final int WEARS_TICKS = 4_000;

    private Caffeine() {}

    /** The parts a cup of {@code liquid} has. */
    public static int in(Liquid liquid) {
        return switch (liquid) {
            case COFFEE -> 2;
            case BLACK_TEA -> 1;
            default -> 0;
        };
    }

    /** What the server keeps on a drinker: whether it keeps them awake, and the parts in them as of {@code since} (game time). */
    public record Drunk(boolean keepsAwake, float parts, long since) {
        public static final Drunk NONE = new Drunk(false, 0, 0);
        public static final MapCodec<Drunk> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("keeps_awake", false).forGetter(Drunk::keepsAwake),
                Codec.FLOAT.optionalFieldOf("parts", 0.0F).forGetter(Drunk::parts),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(Drunk::since)).apply(instance, Drunk::new));

        float left(long now) {
            // (drunk by the clock of an older world, on a server that kept its players: long gone)
            return now < this.since ? 0 : Math.max(0, this.parts - (now - this.since) / (float) WEARS_TICKS);
        }
    }

    /** The parts in {@code drinker} now. */
    public static float left(LivingEntity drinker) {
        return drinker.getData(DrinkEffects.CAFFEINE).left(drinker.level().getGameTime());
    }

    /** {@code drinker} has had a cup of {@code liquid}. */
    public static void drunk(LivingEntity drinker, Liquid liquid) {
        int more = in(liquid);
        if (more > 0) {
            boolean awake = drinker.getData(DrinkEffects.CAFFEINE).keepsAwake();
            drinker.setData(DrinkEffects.CAFFEINE, new Drunk(awake, Math.min(MOST, left(drinker) + more), drinker.level().getGameTime()));
        }
    }

    public static void set(LivingEntity drinker, boolean keepsAwake) {
        Drunk was = drinker.getData(DrinkEffects.CAFFEINE);
        drinker.setData(DrinkEffects.CAFFEINE, new Drunk(keepsAwake, was.parts(), was.since()));
    }

    /** Whether {@code drinker} has had too much to sleep, and minds. */
    public static boolean awake(LivingEntity drinker) {
        return drinker.getData(DrinkEffects.CAFFEINE).keepsAwake() && left(drinker) >= TOO_MUCH;
    }

    /** A client's setting, told to the server when it joins and whenever the player changes it. */
    public record Told(boolean keepsAwake) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(NookCask.id("caffeine"));
        public static final StreamCodec<ByteBuf, Told> STREAM_CODEC = ByteBufCodecs.BOOL.map(Told::new, Told::keepsAwake);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Events {
        private Events() {}

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(Told.TYPE, Told.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    set(player, payload.keepsAwake());
                }
            });
        }

        /** Where a bed would take them, it does not; what else keeps them from it (day, monsters) is said as ever. */
        @SubscribeEvent
        static void bed(CanPlayerSleepEvent event) {
            if (event.getProblem() == null && awake(event.getEntity())) {
                event.setProblem(new Player.BedSleepingProblem(Component.translatable("nookcask.caffeine.awake")));
            }
        }
    }
}
