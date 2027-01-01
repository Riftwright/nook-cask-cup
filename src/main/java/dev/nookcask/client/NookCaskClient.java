package dev.nookcask.client;

import dev.nookcask.NookCask;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** The add-on on a client: the player's own settings ({@link DrinkClientConfig}) and their page in the mod list. */
@Mod(value = NookCask.MODID, dist = Dist.CLIENT)
public final class NookCaskClient {
    public NookCaskClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, DrinkClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> DrinkClientConfig.tell());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> DrinkClientConfig.forget());
        // sent on by a proxy, the server before was never logged out of
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> DrinkClientConfig.forget());
    }
}
