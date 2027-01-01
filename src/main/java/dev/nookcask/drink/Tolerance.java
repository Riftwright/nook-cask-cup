package dev.nookcask.drink;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nookcask.NookCask;
import dev.nookcask.registry.DrinkEffects;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.TranslatableEnum;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * How well a player holds their drink (the user, 2026-12-08: 「お酒つよい人と弱い人がいるからね。設定でクライアントごとに
 * 変えられるといいね」): each player chooses it in their own client's settings (client/DrinkClientConfig), the client
 * tells the server ({@link Told}), and the server keeps it on the player ({@link DrinkEffects#DRINKING}). It scales the tipsiness a
 * glass brings ({@link #taken}): weak, a glass counts twice; strong, half; never drunk, not at all. Tea and coffee clear
 * a level whatever it is, and what a drink does besides is the same for everyone.
 */
public enum Tolerance implements StringRepresentable, TranslatableEnum {
    WEAK("weak", 2.0F),
    AVERAGE("average", 1.0F),
    STRONG("strong", 0.5F),
    NEVER("never", 0.0F);

    public static final Codec<Tolerance> CODEC = StringRepresentable.fromEnum(Tolerance::values);
    /** By its number, as a client tells it; a number out of range is the nearest setting, not a failed packet. */
    public static final java.util.function.IntFunction<Tolerance> BY_ID = net.minecraft.util.ByIdMap.continuous(Tolerance::ordinal,
            values(), net.minecraft.util.ByIdMap.OutOfBoundsStrategy.CLAMP);
    public static final StreamCodec<ByteBuf, Tolerance> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Tolerance::ordinal);

    private final String name;
    /** The levels of tipsiness one level of a drink brings. */
    private final float factor;

    Tolerance(String name, float factor) {
        this.name = name;
        this.factor = factor;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("nookcask.tolerance." + this.name);
    }

    public float factor() {
        return this.factor;
    }

    /**
     * What the server keeps on a drinker: their tolerance, and the part of a level the last drinks brought that has not
     * made a whole one yet ({@code carry}: a strong drinker's first glass), as of {@code lastDrink} (game time). The
     * part is forgotten once a level's time has gone by without a drink.
     */
    public record Drinking(Tolerance tolerance, float carry, long lastDrink) {
        public static final Drinking DEFAULT = new Drinking(AVERAGE, 0.0F, 0L);
        public static final MapCodec<Drinking> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Tolerance.CODEC.optionalFieldOf("tolerance", AVERAGE).forGetter(Drinking::tolerance),
                Codec.FLOAT.optionalFieldOf("carry", 0.0F).forGetter(Drinking::carry),
                Codec.LONG.optionalFieldOf("last_drink", 0L).forGetter(Drinking::lastDrink)).apply(instance, Drinking::new));
    }

    public static void set(LivingEntity drinker, Tolerance tolerance) {
        Drinking was = drinker.getData(DrinkEffects.DRINKING);
        drinker.setData(DrinkEffects.DRINKING, new Drinking(tolerance, was.carry(), was.lastDrink()));
    }

    /**
     * The whole levels of tipsiness {@code levels} of drink bring {@code drinker}, by their tolerance; the part left over
     * is kept for their next glass, if it comes within a level's time.
     */
    public static int taken(LivingEntity drinker, int levels) {
        Drinking was = drinker.getData(DrinkEffects.DRINKING);
        long now = drinker.level().getGameTime();
        float carry = now - was.lastDrink() > Drinks.TIPSY_TICKS ? 0.0F : was.carry();
        float units = carry + levels * was.tolerance().factor();
        int whole = (int) Math.floor(units + 1.0E-4F);
        drinker.setData(DrinkEffects.DRINKING, new Drinking(was.tolerance(), Math.max(0.0F, units - whole), now));
        return whole;
    }

    /** A client's setting, told to the server when it joins and whenever the player changes it. */
    public record Told(Tolerance tolerance) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(NookCask.id("tolerance"));
        public static final StreamCodec<ByteBuf, Told> STREAM_CODEC = Tolerance.STREAM_CODEC.map(Told::new, Told::tolerance);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Network {
        private Network() {}

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(Told.TYPE, Told.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    set(player, payload.tolerance());
                }
            });
        }
    }
}
