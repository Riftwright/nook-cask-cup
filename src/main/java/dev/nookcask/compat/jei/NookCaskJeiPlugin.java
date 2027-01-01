package dev.nookcask.compat.jei;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

import dev.nookcask.NookCask;
import dev.nookcask.client.DrinkScreen;
import dev.nookcask.compat.jei.DrinkPages.Page;
import dev.nookcask.compat.jei.DrinkPages.Table;
import dev.nookcask.machine.DrinkLayout;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModOil;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

/**
 * JEI integration (optional: JEI is compile-only, and only JEI itself loads this class, by its annotation; nothing of
 * the add-on's own code names it). A page for every drink machine's table - the Crusher-Destemmer, Basket Press,
 * Fermentation Tank, Oak Cask, Malt Kiln, Brew Kettle, Pot Still, Charcoal Filter, Tea Roller, Tea Tray, Coffee Roaster, Samovar,
 * Espresso Machine, Cocoa Pot and Bottler - as the client has them ({@link DrinkPages}), each with its machine as its icon and station, and
 * Nookworks' Motor too for those worked by a handle, as Nookworks' own pages have it.
 */
@JeiPlugin
public class NookCaskJeiPlugin implements IModPlugin {
    private static final Map<String, IRecipeType<Page>> TYPES = new LinkedHashMap<>();
    /** The width of an information page's text: JEI's page, less its scroll bar. */
    private static final int INFO_WIDTH = 170 - 16 - 2;

    @Override
    public Identifier getPluginUid() {
        return NookCask.id("jei_plugin");
    }

    /** The page type of {@code table}. */
    static IRecipeType<Page> type(Table table) {
        return TYPES.computeIfAbsent(table.id(), id -> IRecipeType.create(NookCask.id(id), Page.class));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        for (Table table : DrinkPages.tables()) {
            registration.addRecipeCategories(new DrinkCategory(gui, type(table), table.machine().get(),
                    DrinkCategory.height(table.pages().get())));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (Table table : DrinkPages.tables()) {
            registration.addRecipes(type(table), table.pages().get());
        }
        ToIntFunction<String> measure = Minecraft.getInstance().font::width;
        InfoPages.each((item, page) -> registration.addIngredientInfo(item, InfoPages.fitted(page, INFO_WIDTH, measure)));
    }

    /** A click on the arrow of a drink machine's screen opens its pages, as on Nookworks' machine screens. */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(DrinkScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(DrinkScreen screen, double mouseX, double mouseY) {
                DrinkLayout layout = screen.getMenu().layout();
                String id = DrinkPages.table(layout);
                return DrinkPages.tables().stream().filter(table -> table.id().equals(id)).<IGuiClickableArea>map(table -> IGuiClickableArea
                        .createBasic(layout.arrow().x(), layout.arrow().y(), MachineStyle.ARROW_W, MachineStyle.ARROW_H, type(table))).toList();
            }
        });
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (Table table : DrinkPages.tables()) {
            ItemLike machine = table.machine().get();
            ItemLike motor = ModOil.MOTOR_ITEM.get();
            if (table.cranked() && Features.enabled(motor.asItem())) { // not while a pack has Nookworks' Motor switched off
                registration.addCraftingStation(type(table), machine, motor);
            } else {
                registration.addCraftingStation(type(table), machine);
            }
        }
    }
}
