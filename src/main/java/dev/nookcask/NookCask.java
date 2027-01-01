package dev.nookcask;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.nookcask.registry.DrinkRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Nook Cask & Cup: the drinks add-on to Nookworks and Nook Technology - wine, beer, whisky, vodka, tea,
 * coffee and cocoa, made in facilities close to real ones, served in glasses and mugs at a bar or a café.
 */
@Mod(NookCask.MODID)
public final class NookCask {
    public static final String MODID = "nookcask";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NookCask(IEventBus modEventBus) {
        net.neoforged.neoforge.common.NeoForgeMod.enableMilkFluid(); // the milk bucket pours into a Cocoa Pot, pipes carry milk
        DrinkRegistries.register(modEventBus);
        registerGameTests(modEventBus);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    /** The GameTests are in the dev build only (build.gradle leaves their package out of the jar): looked up by name. */
    private static void registerGameTests(IEventBus modEventBus) {
        try {
            Class.forName("dev.nookcask.gametest.DrinkGameTests").getMethod("register", IEventBus.class).invoke(null, modEventBus);
        } catch (ClassNotFoundException notShipped) {
            // the published jar
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not register the GameTests", e);
        }
    }
}
