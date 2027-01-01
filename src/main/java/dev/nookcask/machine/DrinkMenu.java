package dev.nookcask.machine;

import java.util.List;
import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.fluid.OneTank;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.GaugePouring;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.menu.DataMenuProvider;
import dev.nookworks.menu.ShiftClick;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The one menu of every drink machine's screen: the slots its {@link DrinkLayout} lists - put in and taken out as many at
 * a time as the player likes, from the one they like -, the player's inventory, and Nookworks' machine tabs: its
 * redstone mode, and its Liquids, where a bucket or bottle is emptied or filled. What else the screen shows comes as a
 * {@link MachineSheet} whenever it changes.
 */
public class DrinkMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int BUTTON_REDSTONE = 0;
    /** The machine's own button: the Espresso Machine's. */
    public static final int BUTTON_PRESS = 1;

    private final DrinkLayout layout;
    private final Player player;
    private final @Nullable DrinkMachineBlockEntity machine;
    private final MenuTabs tabs = new MenuTabs(MachineLayout.WIDTH);
    private MachineSheet sheet = MachineSheet.BLANK;

    /** Opens {@code machine}'s screen for {@code player}, under the name it was given, if any. */
    public static void open(Player player, DrinkMachineBlockEntity machine) {
        player.openMenu(new DataMenuProvider((id, inventory, p) -> new DrinkMenu(id, inventory, machine.layout(), machine, machine),
                machine.getName(), buf -> {
                    buf.writeVarInt(machine.layout().ordinal());
                    buf.writeBlockPos(machine.getBlockPos());
                }));
    }

    /** The client's: the machine there says what goes where; what is in its slots and tanks comes from the server. */
    public static DrinkMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        DrinkLayout layout = DrinkLayout.byId(buf.readVarInt());
        DrinkMachineBlockEntity machine = inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof DrinkMachineBlockEntity there
                ? there : null;
        return new DrinkMenu(id, inventory, layout, new SimpleContainer(layout.slots()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return machine != null && machine.canPlaceItem(slot, stack);
            }

            @Override
            public int getMaxStackSize() {
                return machine == null ? super.getMaxStackSize() : machine.getMaxStackSize();
            }
        }, machine);
    }

    private DrinkMenu(int id, Inventory inventory, DrinkLayout layout, Container slots, @Nullable DrinkMachineBlockEntity machine) {
        super(DrinkMachines.MENU.get(), id);
        this.layout = layout;
        this.player = inventory.player;
        this.machine = machine;
        for (DrinkLayout.Spot spot : layout.spots()) {
            this.addSlot(new MachineSlot(slots, spot));
        }
        this.addStandardInventorySlots(inventory, 8, MachineLayout.INVENTORY_Y);
        if (machine != null && machine.hasRedstoneMode()) {
            this.tabs.enable(MachineTab.SETTINGS);
        }
        if (!layout.gauges().isEmpty()) { // (not by the machine: broken before the screen came, it is not there on the client)
            LiquidTab.add(this.tabs, new Liquids(machine == null ? List.of() : machine.tanks(), machine), this::addSlot, this::addDataSlot);
        }
    }

    private final class MachineSlot extends Slot {
        private final DrinkLayout.Kind kind;

        MachineSlot(Container slots, DrinkLayout.Spot spot) {
            super(slots, spot.slot(), spot.x(), spot.y(), spot.kind() == DrinkLayout.Kind.IN ? Slot.Section.INPUT : Slot.Section.RESULT);
            this.kind = spot.kind();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return switch (this.kind) {
                case IN -> this.container.canPlaceItem(this.getContainerSlot(), stack);
                case CUP -> CupStand.vessel(stack); // in place of a full one too: it comes up into the hand
                case OUT -> false;
            };
        }

        @Override
        public int getMaxStackSize() {
            return this.kind == DrinkLayout.Kind.CUP ? 1 : super.getMaxStackSize();
        }

        /** Not while it is being poured into. */
        @Override
        public boolean mayPickup(Player by) {
            return super.mayPickup(by) && !(this.kind == DrinkLayout.Kind.CUP && DrinkMenu.this.pouring());
        }

        @Override
        public void onTake(Player by, ItemStack taken) {
            super.onTake(by, taken);
            if (DrinkMenu.this.machine != null && !by.level().isClientSide()) {
                DrinkMenu.this.machine.takenByHand(this.getContainerSlot());
            }
        }
    }

    private boolean pouring() {
        if (this.player.level().isClientSide()) {
            return this.sheet.poured() > 0 && this.sheet.poured() < 100;
        }
        return this.machine != null && this.machine.cups() != null && this.machine.cups().pouring();
    }

    /** The machine's tanks as the Liquids tab works them: what it is given goes in, and any comes out, by hand. */
    private record Liquids(List<DrinkMachineBlockEntity.Tank> tanks, @Nullable DrinkMachineBlockEntity machine) implements LiquidTab.Tanks {
        @Override
        public int count() {
            return this.tanks.size();
        }

        @Override
        public boolean drawable(int tank) {
            return tank < this.count() && this.tanks.get(tank).amount() > 0;
        }

        @Override
        public boolean takes(ItemStack filled) {
            Fluid fluid = LiquidTab.fluidIn(filled);
            return fluid != null && this.tanks.stream().anyMatch(tank -> this.takes(tank, fluid));
        }

        private boolean takes(DrinkMachineBlockEntity.Tank tank, Fluid fluid) {
            return tank.input() && tank.handler().isValid(0, FluidResource.of(fluid));
        }

        @Override
        public ItemStack draw(int tank, ItemStack empty, boolean simulate) {
            // (blown up this very tick, what is in it has already dropped in its item)
            return tank >= this.count() || this.machine != null && this.machine.isRemoved() ? ItemStack.EMPTY
                    : GaugePouring.drawItem(empty, this.tanks.get(tank).handler(), fluid -> true, simulate);
        }

        @Override
        public ItemStack pour(ItemStack filled, boolean simulate) {
            if (this.machine != null && this.machine.isRemoved()) {
                return ItemStack.EMPTY; // as draw
            }
            for (DrinkMachineBlockEntity.Tank tank : this.tanks) {
                if (!tank.input()) {
                    continue;
                }
                ItemStack left = GaugePouring.pourItem(filled, tank.handler(), fluid -> this.takes(tank, fluid), simulate);
                if (left.isEmpty() && tank.amount() > 0 && this.machine != null && this.machine.washesOut(tank)) {
                    // as by hand in the world (Pouring): the dregs of another liquid are washed out
                    OneTank rinsed = new OneTank(tank.capacity());
                    left = GaugePouring.pourItem(filled, rinsed, fluid -> fluid != tank.fluid() && this.takes(tank, fluid), false);
                    if (!left.isEmpty() && !simulate) {
                        Tanks.set(tank.handler(), rinsed.getResource(0).getFluid(), rinsed.getAmountAsInt(0));
                    }
                }
                if (!left.isEmpty()) {
                    return left;
                }
            }
            return ItemStack.EMPTY;
        }

        @Override
        public boolean pours() {
            return this.tanks.stream().anyMatch(DrinkMachineBlockEntity.Tank::input);
        }

        @Override
        public boolean makes(int tank) {
            return tank < this.count() && !this.tanks.get(tank).input();
        }
    }

    public DrinkLayout layout() {
        return this.layout;
    }

    /** What is in the machine's own slot {@code slot}: the menu's stand in the order of the layout, not the machine's. */
    public ItemStack inMachine(int slot) {
        for (int i = 0; i < this.layout.spots().size(); i++) {
            if (this.layout.spots().get(i).slot() == slot) {
                return this.slots.get(i).getItem();
            }
        }
        return ItemStack.EMPTY;
    }

    /** The machine: on a client, its block entity there; null for one that is gone. */
    public @Nullable DrinkMachineBlockEntity machine() {
        return this.machine;
    }

    /** What the machine is like now, as last told. */
    public MachineSheet sheet() {
        return this.sheet;
    }

    void told(MachineSheet sheet) {
        this.sheet = sheet;
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.machine != null && this.player instanceof ServerPlayer to) {
            MachineSheet now = MachineSheet.of(this.containerId, this.machine);
            if (!now.equals(this.sheet)) {
                this.sheet = now;
                if (to.connection.hasChannel(MachineSheet.TYPE)) {
                    PacketDistributor.sendToPlayer(to, now);
                }
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player by, int id) {
        if (this.tabs.clickMenuButton(by, id)) {
            return true;
        }
        if (this.machine == null) {
            return false;
        }
        if (id == BUTTON_REDSTONE && this.machine.hasRedstoneMode()) {
            this.machine.setRedstoneMode(this.machine.redstoneMode().next());
            return true;
        }
        if (id == BUTTON_PRESS && this.layout.button().there()) {
            if (this.machine.getLevel() instanceof ServerLevel level) {
                var refused = this.machine.press(level);
                if (refused != null) {
                    by.sendOverlayMessage(refused);
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public void removed(Player by) {
        super.removed(by);
        this.tabs.removed(by);
    }

    @Override
    public boolean stillValid(Player by) {
        return this.machine == null || Container.stillValidBlockEntity(this.machine, by);
    }

    @Override
    public ItemStack quickMoveStack(Player by, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(by)) {
            return ItemStack.EMPTY;
        }
        int machineSlots = this.layout.spots().size();
        ItemStack tabbed = this.tabs.quickMove(slot, machineSlots, this::moveItemStackTo);
        if (tabbed != null) {
            return tabbed;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < machineSlots) {
            if (!this.moveItemStackTo(stack, machineSlots, machineSlots + ShiftClick.INVENTORY_SLOTS,
                    this.layout.spots().get(index).kind() != DrinkLayout.Kind.IN)) { // what went in, back above the hotbar: ShiftClick's rule
                return ItemStack.EMPTY;
            }
            slot.onTake(by, original);
        } else if (this.takes(stack) ? !this.moveIn(stack) : !ShiftClick.acrossInventory(stack, index, machineSlots, this::moveItemStackTo)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    private boolean takes(ItemStack stack) {
        for (int i = 0; i < this.layout.spots().size(); i++) {
            if (this.slots.get(i).mayPlace(stack)) {
                return true;
            }
        }
        return false;
    }

    /** One slot at a time, only those that take it: moveItemStackTo tops up a like stack without asking the slot. */
    private boolean moveIn(ItemStack stack) {
        boolean moved = false;
        for (int i = 0; i < this.layout.spots().size() && !stack.isEmpty(); i++) {
            if (this.slots.get(i).mayPlace(stack)) {
                moved |= this.moveItemStackTo(stack, i, i + 1, false);
            }
        }
        return moved;
    }
}
