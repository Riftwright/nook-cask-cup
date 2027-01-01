package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Caffeine;
import dev.nookcask.drink.Tolerance;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The player's own settings (nookcask-client.toml; Mods > Nook Cask & Cup > Config): how well they hold their drink
 * ({@link Tolerance}), and whether too much coffee keeps them awake ({@link Caffeine}). Told to the server when they join a world and whenever they change it, so every server and
 * every world of theirs uses their own ({@link #tell}).
 */
public final class DrinkClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<Tolerance> TOLERANCE = BUILDER
            .comment("How fast wine, beer and spirits make you tipsy: weak, a glass counts as two; strong, two glasses as one;",
                    "never, not at all. Your own setting, used on every server you join.")
            .translation(NookCask.MODID + ".configuration.alcoholTolerance")
            .defineEnum("alcoholTolerance", Tolerance.AVERAGE);

    public static final ModConfigSpec.BooleanValue CAFFEINE = BUILDER
            .comment("Whether too much coffee or tea (three coffees, or five teas) keeps you from sleeping until it wears off.",
                    "Your own setting, used on every server you join.")
            .translation(NookCask.MODID + ".configuration.caffeineKeepsAwake")
            .define("caffeineKeepsAwake", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** What this client last told the server it is on; nothing yet on a fresh connection. */
    private static @Nullable Tolerance told;
    private static @Nullable Boolean toldCaffeine;

    private DrinkClientConfig() {}

    /** Each client tick: once in a world, the server is told the settings, again whenever one changes. */
    static void tell() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null || !SPEC.isLoaded()) {
            return;
        }
        Tolerance now = TOLERANCE.get();
        if (now != told) {
            ClientPacketDistributor.sendToServer(new Tolerance.Told(now));
            told = now;
        }
        Boolean awake = CAFFEINE.get();
        if (!awake.equals(toldCaffeine)) {
            ClientPacketDistributor.sendToServer(new Caffeine.Told(awake));
            toldCaffeine = awake;
        }
    }

    /** Left the world: the next one is told afresh. */
    static void forget() {
        told = null;
        toldCaffeine = null;
    }
}
