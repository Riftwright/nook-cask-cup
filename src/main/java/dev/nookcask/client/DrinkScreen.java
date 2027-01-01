package dev.nookcask.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.Bottling;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.MachineSheet;
import dev.nookcask.machine.Pouring;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.Decimals;
import dev.nookworks.client.gui.DrawnSlot;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.RedstoneButton;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.GuiTank;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.TabSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Every drink machine's screen, laid out by its {@link DrinkLayout} in the look of Nookworks' machine screens: in the bay
 * what goes in, the arrow filling as the work goes - over a fire, lit while there is heat -, and what comes out, each tank
 * at its level in its liquid's own colour; a machine that pours has its cup at the end, as it stands under the spout, with
 * an arrow of its own. Under the bay its status, in the words a click and Jade give. An empty slot shows what it takes.
 */
public class DrinkScreen extends AbstractContainerScreen<DrinkMenu> implements TabbedScreen {
    private static final int ENERGY_X = 8;
    private static final int ICON_Y = MachineLayout.BAY_TOP + 3;
    private static final int GAUGE_Y = ICON_Y + 10;
    private static final int GAUGE_H = MachineLayout.BAY_BOTTOM - 3 - GAUGE_Y;
    private static final int TANK_W = 14;
    private static final int DISPLAY_X = 7;
    private static final int DISPLAY_H = 12;
    private static final int FIRE = 16;
    /** A drop, eight pixels square: over a tank of drink, in its colour. */
    private static final String[] DROP = {"...##...", "...##...", "..####..", ".######.", ".######.", ".######.", "..####..", "........"};

    private ScreenTabs tabs;

    public DrinkScreen(DrinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MachineLayout.WIDTH, MachineLayout.HEIGHT);
        this.inventoryLabelY = MachineLayout.INVENTORY_Y - 11;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    private DrinkLayout layout() {
        return this.menu.layout();
    }

    private MachineSheet sheet() {
        return this.menu.sheet();
    }

    private void press(int button) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, button);
    }

    @Override
    protected void init() {
        super.init();
        this.tabs = new ScreenTabs(this, this.menu.tabs());
        if (this.menu.machine() != null && this.menu.machine().hasRedstoneMode()) {
            this.tabs.addSetting(this.addRenderableWidget(new RedstoneButton(0, 0, () -> this.sheet().redstone(),
                    () -> this.press(DrinkMenu.BUTTON_REDSTONE))), () -> Component.translatable(this.sheet().redstone().translationKey()));
        }
        if (this.layout().button().there()) {
            this.addRenderableWidget(new PressButton(this.leftPos + this.layout().button().x(), this.topPos + this.layout().button().y()));
        }
        this.tabs.liquidChoices(new ScreenTabs.LiquidChoices() {
            @Override
            public void icon(GuiGraphicsExtractor g, int tank, int x, int y) {
                DrinkScreen.this.drop(g, DrinkScreen.this.sheet().tank(tank).fluid(), tank, x, y);
            }

            @Override
            public Component name(int tank) {
                return DrinkScreen.name(DrinkScreen.this.sheet().tank(tank).fluid());
            }

            @Override
            public ItemStack drawHint() { // a bottle for what has one; must, wort and the like go in a bucket
                LiquidTab liquid = DrinkScreen.this.menu.tabs().liquid();
                Fluid drawn = liquid == null || liquid.chosen() < 0 ? Fluids.EMPTY : DrinkScreen.this.sheet().tank(liquid.chosen()).fluid();
                return new ItemStack(Pouring.filled(drawn, false).isEmpty() ? Items.BUCKET : Items.GLASS_BOTTLE);
            }

            @Override
            public ItemStack pourHint() {
                return switch (DrinkScreen.this.layout()) {
                    case MALT_KILN, BREW_KETTLE, SAMOVAR, COFFEE_MACHINE -> new ItemStack(Items.WATER_BUCKET);
                    case COCOA_POT -> new ItemStack(Items.MILK_BUCKET);
                    default -> ItemStack.EMPTY;
                };
            }
        });
        this.leftPos -= this.tabs.fit(this.children());
    }

    /** The Espresso Machine's button: a cup, please. */
    private final class PressButton extends AbstractButton {
        PressButton(int x, int y) {
            super(x, y, 41, 16, Component.translatable("gui.nookcask.coffee_machine.brew"));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            DrinkScreen.this.press(DrinkMenu.BUTTON_PRESS);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g) {
            MachineStyle.button(g, this.getX(), this.getY(), this.width, this.height, this.isHovered() || this.isFocused(), true);
            int room = this.width - 4;
            int wide = Math.min(room, DrinkScreen.this.font.width(this.getMessage()));
            if (MachineStyle.fitText(g, DrinkScreen.this.font, this.getMessage(), this.getX() + (this.width - wide) / 2, this.getY() + 4, room,
                    MachineStyle.TEXT, false) && this.isHovered()) {
                g.setTooltipForNextFrame(this.getMessage(), g.mouseX(), g.mouseY());
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    @Override
    protected void updateSlotWidgets() {
        this.setSlotWidgets(DrawnSlot.all(this, this::drawSlot));
    }

    @Override
    public ScreenTabs tabs() {
        return this.tabs;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        return super.hasClickedOutside(mouseX, mouseY) && !this.tabs.inside(mouseX, mouseY);
    }

    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        return DrawnSlot.widgetFirst(this.children(), x, y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.tabs.mouseClicked(event) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return this.tabs.mouseReleased(event) || super.mouseReleased(event);
    }

    // ---- drawing ----

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int was = this.leftPos;
        this.leftPos -= this.tabs.fit(this.children());
        if (this.leftPos != was) {
            this.children().stream().filter(PressButton.class::isInstance).map(PressButton.class::cast)
                    .forEach(button -> button.setX(this.leftPos + this.layout().button().x()));
        }
        super.extractBackground(g);
        int x = this.leftPos;
        int y = this.topPos;
        DrinkLayout layout = this.layout();
        MachineSheet sheet = this.sheet();
        this.tabs.extractBackground(g, g.mouseX(), g.mouseY());
        MachineStyle.panel(g, x, y, this.imageWidth, this.imageHeight);
        MachineStyle.bay(g, x + 5, y + MachineLayout.BAY_TOP, this.imageWidth - 10, MachineLayout.BAY_BOTTOM - MachineLayout.BAY_TOP);
        MachineStyle.display(g, x + DISPLAY_X, y + MachineLayout.STATUS_Y, this.imageWidth - 2 * DISPLAY_X, DISPLAY_H, sheet.tone());
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            if (slot instanceof TabSlot) {
                continue; // the tabs frame their own
            }
            if (i < layout.spots().size() && layout.spots().get(i).kind() == DrinkLayout.Kind.CUP) {
                MachineStyle.fittingSlot(g, x + slot.x - 1, y + slot.y - 1, slot.hasItem());
            } else {
                MachineStyle.slot(g, x + slot.x - 1, y + slot.y - 1);
            }
        }
        if (sheet.capacity() > 0) {
            MachineStyle.icon(g, MachineStyle.Icon.ENERGY, x + ENERGY_X + 1, y + ICON_Y, sheet.energy() <= 0);
            MachineStyle.energy(g, x + ENERGY_X, y + GAUGE_Y, GAUGE_H, sheet.energy(), sheet.capacity(), sheet.power());
        }
        if (layout.arrow().there()) {
            MachineStyle.arrow(g, x + layout.arrow().x(), y + layout.arrow().y(), sheet.progress());
        }
        if (layout.fire().there()) {
            MachineStyle.flame(g, x + layout.fire().x(), y + layout.fire().y(), sheet.fire() ? 1.0F : 0.0F);
        }
        if (layout.pour().there()) {
            MachineStyle.arrow(g, x + layout.pour().x(), y + layout.pour().y(), sheet.poured() % 100 / 100.0F);
        }
        for (DrinkLayout.Gauge gauge : layout.gauges()) {
            MachineSheet.Held held = sheet.tank(gauge.tank());
            int gx = x + gauge.x();
            this.drop(g, held.fluid(), gauge.tank(), gx + 1, y + ICON_Y);
            MachineStyle.flowMark(g, gx + 10, y + ICON_Y + 1, gauge.flow());
            int colour = colour(held.fluid());
            MachineStyle.tank(g, gx, y + GAUGE_Y, GAUGE_H, held.amount(), held.capacity(), colour, lit(colour));
        }
        ItemStack makes = this.makes();
        if (layout.makes().there() && !makes.isEmpty()) {
            MachineStyle.ghost(g, makes, x + layout.makes().x(), y + layout.makes().y());
        }
    }

    /** What a cask's spirit is becoming, bottled. */
    private ItemStack makes() {
        if (this.layout() != DrinkLayout.OAK_CASK) {
            return ItemStack.EMPTY;
        }
        var aging = DrinkRecipes.of(DrinkRecipes.AGING, this.sheet().tank(0).fluid());
        Bottling bottled = aging == null ? null : Bottling.of(aging.fluid());
        return bottled == null ? ItemStack.EMPTY : new ItemStack(bottled.result());
    }

    /** The drop over a tank: in its liquid's colour, dim while it is empty. */
    private void drop(GuiGraphicsExtractor g, Fluid fluid, int tank, int x, int y) {
        if (fluid == Fluids.WATER || fluid == Fluids.EMPTY && this.layout().gauges().stream().anyMatch(gauge -> gauge.tank() == tank
                && gauge.flow() == MachineLayout.Flow.IN) && this.takesWater()) {
            MachineStyle.icon(g, MachineStyle.Icon.WATER, x, y, fluid == Fluids.EMPTY);
            return;
        }
        int colour = fluid == Fluids.EMPTY ? 0xFF3A4046 : colour(fluid);
        for (int row = 0; row < DROP.length; row++) {
            int from = DROP[row].indexOf('#');
            if (from >= 0) {
                g.fill(x + from, y + row, x + DROP[row].lastIndexOf('#') + 1, y + row + 1, colour);
            }
        }
        if (fluid != Fluids.EMPTY) {
            g.fill(x + 2, y + 3, x + 3, y + 5, lit(colour));
        }
    }

    private boolean takesWater() {
        return switch (this.layout()) {
            case MALT_KILN, BREW_KETTLE, SAMOVAR, COFFEE_MACHINE -> true;
            default -> false;
        };
    }

    /** A liquid's colour as a glass shows it; water's as Nookworks' gauges have it. */
    static int colour(Fluid fluid) {
        return fluid == Fluids.WATER || fluid == Fluids.EMPTY ? MachineStyle.colour(GuiTank.Kind.WATER) : DrinkLiquids.colour(fluid);
    }

    private static int lit(int colour) {
        return ARGB.color(255, Math.min(255, ARGB.red(colour) + 34), Math.min(255, ARGB.green(colour) + 34), Math.min(255, ARGB.blue(colour) + 34));
    }

    private static Component name(Fluid fluid) {
        return fluid == Fluids.EMPTY ? Component.translatable("gui.nookcask.empty") : new FluidStack(fluid, 1).getHoverName();
    }

    /** An empty slot shows what goes in it, faded. */
    private void drawSlot(GuiGraphicsExtractor g, DrawnSlot drawn) {
        Slot slot = drawn.slot();
        if (!slot.hasItem()) {
            ItemStack hint = slot instanceof TabSlot ? this.tabs.hint(slot)
                    : slot.index < this.layout().spots().size() ? this.hint(this.layout().spots().get(slot.index)) : ItemStack.EMPTY;
            if (!hint.isEmpty()) {
                MachineStyle.ghost(g, hint, slot.x, slot.y);
                return;
            }
        }
        drawn.drawItem(g);
    }

    /** What an empty slot takes, as one thing of its kind; for the Bottler what is for the drink in it. */
    private ItemStack hint(DrinkLayout.Spot spot) {
        if (spot.kind() == DrinkLayout.Kind.OUT) {
            return ItemStack.EMPTY;
        }
        if (spot.slot() == this.layout().fuel()) {
            return new ItemStack(Items.CHARCOAL);
        }
        boolean first = spot.slot() == 0;
        return switch (this.layout()) {
            case CRUSHER_DESTEMMER -> new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get());
            case BASKET_PRESS -> new ItemStack(DrinkCrops.CHARDONNAY.grapes().get());
            case FERMENTATION_TANK -> new ItemStack(this.sheet().tank(1).fluid() == DrinkLiquids.fluid(Liquid.BEER) ? DrinkVessels.BEER_MUG_ITEM.get()
                    : dev.nookworks.registry.ModBlocks.WINE_GLASS.get());
            case MALT_KILN -> new ItemStack(DrinkCrops.BARLEY_GRAIN.get());
            case BREW_KETTLE -> new ItemStack(first ? DrinkMachines.MALT_GRIST.get() : DrinkCrops.HOPS.get());
            case CHARCOAL_FILTER -> new ItemStack(Items.CHARCOAL);
            case TEA_ROLLER -> new ItemStack(DrinkCafe.WITHERED_TEA_LEAVES.get());
            case TEA_TRAY -> new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get());
            case COFFEE_ROASTER -> new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get());
            case SAMOVAR -> spot.kind() == DrinkLayout.Kind.CUP ? new ItemStack(DrinkVessels.TEA_CUP_ITEM.get())
                    : new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get());
            case COFFEE_MACHINE -> spot.kind() == DrinkLayout.Kind.CUP ? new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get())
                    : new ItemStack(DrinkCafe.GROUND_COFFEE.get());
            case COCOA_POT -> spot.kind() == DrinkLayout.Kind.CUP ? new ItemStack(dev.nookworks.registry.ModBlocks.MUG.get())
                    : first ? new ItemStack(DrinkCafe.COCOA_POWDER.get()) : new ItemStack(Items.SUGAR);
            case BOTTLER -> {
                Bottling bottling = Bottling.of(this.sheet().tank(0).fluid());
                if (bottling == null) {
                    yield new ItemStack(first ? DrinkBottling.EMPTY_WINE_BOTTLE.get() : DrinkBottling.CORK.get());
                }
                yield first ? new ItemStack(bottling.bottle()) : bottling.closure().items().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
            }
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        MachineStyle.fitText(g, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 16, MachineStyle.TITLE, true);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, MachineStyle.DIM, false);
        this.status(g, this.sheet().said(), DISPLAY_X + 11, MachineLayout.STATUS_Y + 2, this.imageWidth - 2 * DISPLAY_X - 14);
    }

    /** Its status; one longer than its display goes to and fro in it, as vanilla's buttons have their long names do. */
    private void status(GuiGraphicsExtractor g, Component said, int x, int y, int room) {
        int colour = MachineStyle.toneColour(this.sheet().tone());
        int over = this.font.width(said) - room;
        if (over <= 0) {
            g.text(this.font, said, x, y, colour, false);
            return;
        }
        double seconds = Util.getMillis() / 1000.0;
        double there = Math.sin(Math.PI / 2 * Math.cos(Math.PI * 2 * seconds / Math.max(over * 0.12, 4.0))) / 2 + 0.5;
        g.enableScissor(x, y - 1, x + room, y + 10);
        g.text(this.font, said, x - (int) Math.round(there * over), y, colour, false);
        g.disableScissor();
    }

    // ---- tooltips ----

    @Override
    protected void extractSlots(GuiGraphicsExtractor g) {
        List<Component> lines = this.tooltipAt(g.mouseX(), g.mouseY());
        if (!lines.isEmpty() && this.menu.getCarried().isEmpty()) {
            g.setTooltipForNextFrame(MachineStyle.wrap(this.font, lines), g.mouseX(), g.mouseY());
        }
        super.extractSlots(g);
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>(this.tabs.tooltip(mouseX, mouseY));
        if (!lines.isEmpty()) {
            return lines;
        }
        DrinkLayout layout = this.layout();
        MachineSheet sheet = this.sheet();
        if (sheet.capacity() > 0 && this.isHovering(ENERGY_X, ICON_Y, 10, GAUGE_Y + GAUGE_H - ICON_Y, mouseX, mouseY)) {
            return List.of(Component.translatable("gui.nookworks.machine.energy", Decimals.grouped(sheet.energy()), Decimals.grouped(sheet.capacity())));
        }
        for (DrinkLayout.Gauge gauge : layout.gauges()) {
            if (this.isHovering(gauge.x(), ICON_Y, TANK_W, GAUGE_Y + GAUGE_H - ICON_Y, mouseX, mouseY)) {
                MachineSheet.Held held = sheet.tank(gauge.tank());
                return List.of(Component.translatable("gui.nookworks.machine.tank", name(held.fluid()), Decimals.grouped(held.amount()),
                        Decimals.grouped(held.capacity())));
            }
        }
        if (layout.arrow().there() && sheet.all() > 0
                && this.isHovering(layout.arrow().x(), layout.arrow().y(), MachineStyle.ARROW_W, MachineStyle.ARROW_H, mouseX, mouseY)) {
            return List.of(this.turned() ? Component.translatable("nookworks.crank.turns", sheet.done(), sheet.all())
                    : Component.translatable("gui.nookworks.machine.progress", (int) (sheet.progress() * 100)));
        }
        if (layout.fire().there() && !sheet.fire() && this.isHovering(layout.fire().x(), layout.fire().y(), FIRE, FIRE, mouseX, mouseY)) {
            if (layout.fuel() >= 0 && !this.menu.inMachine(layout.fuel()).isEmpty()) {
                return List.of(); // it lights once there is something to work: its status says what for
            }
            return layout == DrinkLayout.SAMOVAR ? List.of(Component.translatable("nookcask.samovar.no_fuel"))
                    : List.of(Component.translatable(layout.fuel() >= 0 ? "nookcask.malt_kiln.no_heat" : "nookcask.machine.no_heat"),
                            Component.translatable("jei.nookcask.heat.sources").withStyle(ChatFormatting.GRAY),
                            Component.translatable("jei.nookcask.heat.hopper").withStyle(ChatFormatting.GRAY));
        }
        if (this.font.width(sheet.said()) > this.imageWidth - 2 * DISPLAY_X - 14 && this.isHovering(DISPLAY_X, MachineLayout.STATUS_Y, this.imageWidth - 2 * DISPLAY_X, DISPLAY_H, mouseX, mouseY)) {
            return List.of(sheet.said());
        }
        Slot hovered = this.getRawHoveredSlot();
        if (hovered != null && hovered.index < layout.spots().size() && !hovered.hasItem()) {
            ItemStack hint = this.hint(layout.spots().get(hovered.index));
            if (!hint.isEmpty()) {
                return List.of((layout.spots().get(hovered.index).kind() == DrinkLayout.Kind.CUP ? Component.translatable("nookcask.cafe.no_cup")
                        : Component.translatable("gui.nookworks.machine.slot_takes", hint.getHoverName())).withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }

    /** Whether its arrow counts turns of a handle, not time. */
    private boolean turned() {
        return this.menu.machine() instanceof dev.nookworks.machine.Crankable;
    }

    @EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
    static final class Registration {
        private Registration() {}

        /** In vanilla's client registry of screens (26.4), by the menu's own id, as Nookworks registers its own. */
        @SubscribeEvent
        static void screens(RegisterEvent event) {
            event.register(ClientRegistries.MENU_SCREEN, screens -> {
                MenuScreens.ScreenConstructor<DrinkMenu, DrinkScreen> screen = DrinkScreen::new;
                screens.register(BuiltInRegistries.MENU.getKey(DrinkMachines.MENU.get()), screen);
            });
        }
    }
}
