package dev.nookcask.compat.jei;

import java.util.List;

import dev.nookcask.compat.jei.DrinkPages.Fire;
import dev.nookcask.compat.jei.DrinkPages.Page;
import dev.nookcask.compat.jei.DrinkPages.Slot;
import dev.nookworks.Decimals;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * A drink machine's JEI page ({@link Page}), in the manner of Nookworks' own: what goes in on the left - items, and
 * liquids drawn full with how much under them -, the arrow (filling as the work goes; still for a machine worked by
 * turns of its handle), what comes out on the right, a flame under the arrow for a machine that needs heat under it,
 * and how long it takes or how many turns. A chance or a rate (a byproduct, hops, charcoal) is in its slot's tooltip.
 */
public class DrinkCategory extends AbstractRecipeCategory<Page> {
    static final int WIDTH = 150;
    private static final int SLOT_Y = 5;
    /** The input slots' spacing, and the outputs' (their frames are 26 wide). */
    private static final int IN_STEP = 18;
    private static final int OUT_STEP = 26;
    private static final int ARROW_W = 24;
    private static final int AMOUNT_Y = 28;
    private static final int FLAME_Y = 25;
    private static final int LINE_H = 11;
    private static final int TEXT = 0xFF404040;

    public DrinkCategory(IGuiHelper gui, IRecipeType<Page> type, ItemLike machine, int height) {
        super(type, new ItemStack(machine).getHoverName(), gui.createDrawableItemLike(machine), WIDTH, height);
    }

    /** How tall a page is: its slots, the amounts and flame under them if any, and its lines. */
    static int height(Page page) {
        return linesY(page) + LINE_H * rows(page).size();
    }

    private static List<Component> rows(Page page) {
        return page.rows(WIDTH - 2, Minecraft.getInstance().font::width);
    }

    /** The tallest of {@code pages}, and never less than a page of slots and a line. */
    static int height(List<Page> pages) {
        return Math.max(40, pages.stream().mapToInt(DrinkCategory::height).max().orElse(0));
    }

    private static boolean liquids(Page page) {
        return page.inputs().stream().anyMatch(s -> s.liquid() != null) || page.outputs().stream().anyMatch(s -> s.liquid() != null);
    }

    private static int linesY(Page page) {
        return liquids(page) || page.fire() != Fire.NONE ? 41 : 28;
    }

    private static int inputX(int i) {
        return 1 + IN_STEP * i;
    }

    /** The outputs end at the right edge, the last one's frame on it. */
    private static int outputX(Page page, int i) {
        return WIDTH - 21 - OUT_STEP * (page.outputs().size() - 1 - i);
    }

    /** The arrow, half way between the inputs and the first output's frame. */
    private static int arrowX(Page page) {
        int left = IN_STEP * page.inputs().size();
        int right = page.outputs().isEmpty() ? WIDTH : outputX(page, 0) - 5;
        return left + (right - left - ARROW_W) / 2;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Page page, IFocusGroup focuses) {
        for (int i = 0; i < page.inputs().size(); i++) {
            fill(builder.addInputSlot(inputX(i), SLOT_Y).setStandardSlotBackground(), page.inputs().get(i));
        }
        for (int i = 0; i < page.outputs().size(); i++) {
            fill(builder.addOutputSlot(outputX(page, i), SLOT_Y).setOutputSlotBackground(), page.outputs().get(i));
        }
        // a bucket or a bottle of a liquid finds the pages the liquid is on: JEI looks an item up as itself only
        page.inputs().forEach(slot -> builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(slot.containers()));
        page.outputs().forEach(slot -> builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStacks(slot.containers()));
    }

    /** A liquid drawn filling its slot, as Nookworks' pages draw theirs (how much is written under it); or the items. */
    private static void fill(IRecipeSlotBuilder slot, Slot what) {
        if (what.liquid() != null) {
            slot.add(what.liquid().fluid(), what.liquid().amount()).setFluidRenderer(Math.max(1, what.liquid().amount()), false, 16, 16);
        } else {
            slot.addItemStacks(what.items());
        }
        if (what.note() != null) {
            Component note = what.note().copy().withStyle(ChatFormatting.GOLD);
            slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(note));
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Page page, IFocusGroup focuses) {
        int arrow = arrowX(page);
        if (page.ticks() > 0) {
            builder.addAnimatedRecipeArrowWidget(Math.clamp(page.ticks(), 20, 400)).setPosition(arrow, SLOT_Y);
        } else {
            builder.addRecipeArrowWidget().setPosition(arrow, SLOT_Y);
        }
        if (page.fire() != Fire.NONE) {
            builder.addAnimatedRecipeFlameWidget(300).setPosition(arrow + (ARROW_W - 14) / 2, FLAME_Y).setTooltip(page.heat()
                    ? List.<FormattedText>of(page.wants(),
                            Component.translatable("jei.nookcask.heat.sources").withStyle(ChatFormatting.GRAY),
                            Component.translatable("jei.nookcask.heat.hopper").withStyle(ChatFormatting.GRAY))
                    : List.<FormattedText>of(page.wants()));
        }
        for (int i = 0; i < page.inputs().size(); i++) {
            amount(builder, page.inputs().get(i), inputX(i));
        }
        for (int i = 0; i < page.outputs().size(); i++) {
            amount(builder, page.outputs().get(i), outputX(page, i));
        }
        int y = linesY(page);
        for (Component line : rows(page)) {
            builder.addText(line.copy().withStyle(ChatFormatting.DARK_GRAY), WIDTH - 2, 10).setPosition(1, y).setColor(TEXT);
            y += LINE_H;
        }
    }

    /** How much of a liquid, centred under its slot and kept on the page. */
    private static void amount(IRecipeExtrasBuilder builder, Slot slot, int slotX) {
        if (slot.liquid() == null) {
            return;
        }
        Component text = Component.translatable("jei.nookcask.millibuckets", Decimals.grouped(slot.liquid().amount())).withStyle(ChatFormatting.DARK_GRAY);
        int width = Minecraft.getInstance().font.width(text) + 1;
        int x = Math.clamp(slotX + 8 - width / 2, 0, WIDTH - width);
        builder.addText(text, width, 10).setPosition(x, AMOUNT_Y).setColor(TEXT);
    }
}
