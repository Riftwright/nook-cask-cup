package dev.nookcask.bar.client;

import dev.nookcask.NookCask;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.registry.DrinkBar;
import dev.nookworks.Decimals;
import dev.nookworks.decor.TablewareDrinks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The bar's colours: the clip of a Beer Tap's handle in the colour of what is on tap; and a Keg's item, what it holds, under its name.
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class BarTints {
    /** The clip with nothing on tap: a cream card, as a blank pump clip. */
    static final int BLANK_CLIP = 0xFFE6DCC6;

    private BarTints() {}

    /** A liquid's colour as a glass shows it ({@link TablewareDrinks#color}), water's blue for water, or {@code none}. */
    static int colour(Fluid fluid, int none) {
        if (fluid == Fluids.EMPTY) {
            return none;
        }
        return fluid == Fluids.WATER ? 0xFF3F76E4 : TablewareDrinks.color(fluid);
    }

    @SubscribeEvent
    static void tooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(DrinkBar.KEG.get().asItem())) {
            return;
        }
        var held = KegBlockEntity.held(event.getItemStack());
        if (held != null) {
            event.getToolTip().add(Math.min(1, event.getToolTip().size()), Component.translatable("nookworks.copper_tank.holds",
                    held.getHoverName(), Decimals.grouped(held.getAmount()), Decimals.grouped(KegBlockEntity.CAPACITY)).withStyle(ChatFormatting.GRAY));
        }
    }
}
