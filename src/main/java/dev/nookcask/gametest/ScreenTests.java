package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkVessels;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookworks.feature.BehindFrames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The machines worked as a player works them (the user, 2026-12-20): every machine's screen, opened by a click on its
 * body, its slots by what they take, nothing made or lost by whatever is clicked in it; and the clicks on the machine
 * itself, each where it is aimed: the handle, the hopper and the tray, one thing put in at a time.
 */
final class ScreenTests {
    private ScreenTests() {}

    static void register() {
        test("screens_every_machine_opens_its_own", ScreenTests::opens);
        test("screens_open_through_what_hangs_on_a_machine", ScreenTests::behind);
        test("screens_slots_take_what_the_machine_takes", ScreenTests::slots);
        test("screens_clicks_neither_make_nor_lose_anything", 200, ScreenTests::fuzz);
        test("screens_a_clients_tea_tray_takes_what_the_servers_does", ScreenTests::tray);
        test("clicks_each_part_does_its_own", ScreenTests::parts);
        test("clicks_parts_turn_with_the_machine", ScreenTests::turned);
        test("clicks_sneaking_puts_in_one", ScreenTests::one);
        test("clicks_a_seed_is_not_sown_nor_a_plank_put_in_sneaking", ScreenTests::builds);
        test("clicks_a_cup_is_taken_where_it_is_seen", ScreenTests::cupsSeen);
        test("screens_shift_click_out_goes_as_a_furnaces_does", ScreenTests::shiftedOut);
        test("clicks_the_bottle_at_the_bottlers_filler", ScreenTests::bottleSeen);
        test("clicks_the_teapot_on_the_samovars_crown", ScreenTests::teapotSeen);
        test("clicks_what_is_made_comes_up_into_an_empty_hand", ScreenTests::madeTaken);
        test("clicks_held_on_after_taking_what_is_made_do_nothing", 200, ScreenTests::madeHeldOn);
        test("screens_the_power_gauge_goes_by_the_power", ScreenTests::powerTold);
    }

    private static final BlockPos AT = new BlockPos(3, 1, 3);

    static List<DrinkMachineBlock> machines() {
        List<DrinkMachineBlock> all = new ArrayList<>();
        DrinkMachines.blocks().forEach(block -> all.add(block.get()));
        DrinkCafe.blocks().forEach(block -> all.add(block.get()));
        all.add(DrinkBottling.BOTTLER.get());
        return all;
    }

    private static DrinkMachineBlockEntity place(GameTestHelper helper, DrinkMachineBlock block, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, facing);
        helper.setBlock(AT.above(), net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(AT, state);
        if (block instanceof TallMachineBlock) {
            helper.setBlock(AT.above(), state.setValue(TallMachineBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        }
        return (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(AT));
    }

    private static DrinkGameTests.Guest player(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        player.getInventory().clearContent();
        Vec3 stand = helper.absoluteVec(new Vec3(3.5, 1, 0.5));
        player.snapTo(stand.x, stand.y, stand.z);
        return player;
    }

    /** A click at a point of the machine given in pixels as it faces north, on the machine as it stands. */
    private static void click(GameTestHelper helper, DrinkGameTests.Guest player, double x, double y, double z) {
        BlockPos abs = helper.absolutePos(AT);
        Direction facing = helper.getBlockState(AT).getValue(DrinkMachineBlock.FACING);
        double[] at = dev.nookcask.machine.Shapes.point(facing, x / 16, z / 16);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + at[0], abs.getY() + y / 16, abs.getZ() + at[1]), Direction.UP, abs, false));
    }

    /**
     * An item frame or a sign on a machine's front, on either half of a tall one: a click on it is a click on the machine, by Nookworks'
     * tag (the user, 2027-01-01), and its screen opens; sneaking, it is the frame's or the sign's own. Each of ours that stands as a
     * machine, so that a new one is not left out.
     */
    private static void behind(GameTestHelper helper) {
        var player = player(helper);
        int machines = 0;
        for (var any : BuiltInRegistries.BLOCK) {
            if (!(any instanceof DrinkMachineBlock block)) {
                continue;
            }
            machines++;
            DrinkMachineBlockEntity machine = place(helper, block, Direction.NORTH);
            for (BlockPos on : block instanceof TallMachineBlock ? List.of(AT, AT.above()) : List.of(AT)) {
                String what = block + (on.equals(AT) ? "" : ", its upper half");
                check(helper, BehindFrames.opens(helper.getLevel(), helper.absolutePos(on)), what + ": told to open, by the tag");
                BlockPos before = on.north();
                ItemFrame frame = new ItemFrame(EntityTypes.ITEM_FRAME, helper.getLevel(), helper.absolutePos(before), Direction.NORTH);
                frame.setItem(new ItemStack(Items.DIAMOND), false);
                check(helper, frame.survives(), what + ": an item frame hangs on it");
                helper.getLevel().addFreshEntity(frame);
                opened(helper, player, machine, BehindFrames.behindFrame(player, frame, frame.position()), what + ", through a frame");
                player.setShiftKeyDown(true);
                check(helper, BehindFrames.behindFrame(player, frame, frame.position()) == null, what + ": sneaking, the frame is meant");
                player.setShiftKeyDown(false);
                check(helper, frame.getItem().is(Items.DIAMOND) && frame.getRotation() == 0, what + ": what is in the frame is as it was");
                frame.discard();

                helper.setBlock(before, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
                check(helper, helper.getBlockState(before).canSurvive(helper.getLevel(), helper.absolutePos(before)), what + ": a sign hangs on it");
                BlockHitResult sign = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(before)).add(0, 0, 0.4), Direction.NORTH,
                        helper.absolutePos(before), false);
                opened(helper, player, machine, BehindFrames.behindSign(player, InteractionHand.MAIN_HAND, sign), what + ", through a sign");
                player.setShiftKeyDown(true);
                check(helper, BehindFrames.behindSign(player, InteractionHand.MAIN_HAND, sign) == null, what + ": sneaking, the sign is meant");
                player.setShiftKeyDown(false);
                helper.setBlock(before, Blocks.AIR);
            }
        }
        check(helper, machines == machines().size() && machines > 0, machines + " machines of ours, " + machines().size() + " in the other tests");
        helper.succeed();
    }

    private static void opened(GameTestHelper helper, DrinkGameTests.Guest player, DrinkMachineBlockEntity machine, BlockHitResult hit, String what) {
        check(helper, hit != null, what + ": a click on the machine");
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        check(helper, player.containerMenu instanceof DrinkMenu menu && menu.machine() == machine, what + ": its screen, not " + player.containerMenu);
        player.closeContainer();
    }

    private static void opens(GameTestHelper helper) {
        var player = player(helper);
        for (DrinkMachineBlock block : machines()) {
            DrinkMachineBlockEntity machine = place(helper, block, Direction.NORTH);
            click(helper, player, 8, 7, 12);
            check(helper, player.containerMenu instanceof DrinkMenu menu && menu.machine() == machine && menu.layout() == machine.layout(),
                    block + ": a click on its body opens its screen, not " + player.containerMenu);
            DrinkLayout layout = machine.layout();
            check(helper, layout.slots() <= machine.getContainerSize(), block + ": its screen shows a slot it has not");
            for (DrinkLayout.Gauge gauge : layout.gauges()) {
                check(helper, gauge.tank() < machine.tanks().size(), block + ": its screen shows a tank it has not");
            }
            check(helper, layout.gauges().size() == machine.tanks().size(), block + ": every tank is on its screen");
            boolean[] shown = new boolean[machine.getContainerSize()];
            layout.spots().forEach(spot -> shown[spot.slot()] = true);
            for (int slot = 0; slot < shown.length; slot++) {
                check(helper, shown[slot], block + ": slot " + slot + " is on its screen");
            }
            check(helper, layout.spots().stream().anyMatch(spot -> spot.kind() == DrinkLayout.Kind.CUP) == (machine.cups() != null),
                    block + ": a cup on the screen of one that pours, and no other");
            player.containerMenu.broadcastChanges();
            check(helper, ((DrinkMenu) player.containerMenu).sheet().tanks().size() == machine.tanks().size()
                    && !((DrinkMenu) player.containerMenu).sheet().said().getString().isEmpty(), block + ": its screen says how it stands");
            player.closeContainer();
        }
        helper.succeed();
    }

    /** The slots a client shows of the Tea Tray hold as many leaves as the tray does, and none while finished ones lie on it. */
    private static void tray(GameTestHelper helper) {
        var player = player(helper);
        DrinkMachineBlockEntity tray = place(helper, DrinkCafe.TEA_TRAY.get(), Direction.NORTH);
        for (boolean done : new boolean[] {false, true}) {
            tray.setItem(TeaTrayBlockEntity.OUTPUT, done ? new ItemStack(DrinkCafe.OXIDIZED_TEA_LEAVES.get()) : ItemStack.EMPTY);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
            buf.writeVarInt(DrinkLayout.TEA_TRAY.ordinal());
            buf.writeBlockPos(tray.getBlockPos());
            Slot leaves = DrinkMenu.client(1, player.getInventory(), buf).getSlot(0);
            ItemStack rolled = new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get(), 64);
            check(helper, leaves.mayPlace(rolled) == !done && leaves.getMaxStackSize(rolled) == TeaTrayBlockEntity.HOLDS,
                    "finished leaves on it: " + done + ", takes more: " + leaves.mayPlace(rolled) + ", as many as " + leaves.getMaxStackSize(rolled));
        }
        helper.succeed();
    }

    private static void slots(GameTestHelper helper) {
        var player = player(helper);
        // shift-clicked from the inventory, each thing goes where the machine takes it
        DrinkMachineBlockEntity samovar = place(helper, DrinkCafe.SAMOVAR.get(), Direction.NORTH);
        player.getInventory().setItem(0, new ItemStack(Items.CHARCOAL, 5));
        player.getInventory().setItem(1, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 3));
        player.getInventory().setItem(2, new ItemStack(DrinkVessels.TEA_CUP_ITEM.get(), 4));
        player.getInventory().setItem(3, new ItemStack(Items.COBBLESTONE, 7));
        player.getInventory().setSelectedSlot(8);
        DrinkMenu.open(player, samovar);
        for (int i = 0; i < player.containerMenu.slots.size(); i++) {
            Slot slot = player.containerMenu.slots.get(i);
            if (slot.container == player.getInventory() && slot.hasItem()) {
                player.containerMenu.clicked(i, 0, ContainerInput.QUICK_MOVE, player);
            }
        }
        check(helper, samovar.getItem(SamovarBlockEntity.FUEL).getCount() == 5 && samovar.getItem(SamovarBlockEntity.LEAVES).getCount() == 3
                && samovar.getItem(SamovarBlockEntity.CUP).getCount() == 1, "fuel, leaves and one cup each in their place");
        check(helper, player.getInventory().countItem(DrinkVessels.TEA_CUP_ITEM.get()) == 3
                && player.getInventory().countItem(Items.COBBLESTONE) == 7, "the other cups and the cobblestone stay");
        DrinkMenu open = (DrinkMenu) player.containerMenu;
        check(helper, open.inMachine(SamovarBlockEntity.FUEL).is(Items.CHARCOAL) && open.inMachine(SamovarBlockEntity.LEAVES).is(DrinkCafe.BLACK_TEA_LEAVES),
                "each asked for by the machine's own slot, whatever the order on the screen");
        // one taken out with the other button: as many as the player likes
        player.containerMenu.clicked(1, 1, ContainerInput.PICKUP, player);
        int halved = player.containerMenu.slots.get(1).getItem().getCount();
        check(helper, player.containerMenu.getCarried().getCount() + halved == (player.containerMenu.slots.get(1).getContainerSlot() == SamovarBlockEntity.FUEL ? 5 : 3)
                && halved > 0, "half of a slot taken");
        player.closeContainer();
        // what a machine has made is taken, never put
        DrinkMachineBlockEntity roaster = place(helper, DrinkCafe.COFFEE_ROASTER.get(), Direction.NORTH);
        DrinkMenu.open(player, roaster);
        for (Slot slot : player.containerMenu.slots.subList(0, roaster.layout().spots().size())) {
            boolean in = slot.getContainerSlot() == CoffeeRoasterBlockEntity.INPUT;
            check(helper, slot.mayPlace(new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get())) == in, "green beans go into the hopper alone");
            check(helper, !slot.mayPlace(new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get())), "nothing is put where the roasted ones come out");
        }
        player.closeContainer();
        helper.succeed();
    }

    /** Random clicks of every kind in every machine's screen: the things in the machine, the player and on the floor stay as many. */
    private static void fuzz(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20261220);
        var player = player(helper);
        List<Item> things = List.of(Items.CHARCOAL, DrinkCafe.BLACK_TEA_LEAVES.get(), DrinkVessels.TEA_CUP_ITEM.get(), DrinkCafe.GROUND_COFFEE.get(),
                DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), DrinkCafe.COCOA_POWDER.get(), Items.SUGAR, DrinkBottling.EMPTY_WINE_BOTTLE.get(),
                DrinkBottling.CORK.get(), DrinkCafe.GREEN_COFFEE_BEANS.get(), Items.COBBLESTONE, DrinkMachines.MALT.get());
        ContainerInput[] kinds = {ContainerInput.PICKUP, ContainerInput.QUICK_MOVE, ContainerInput.SWAP, ContainerInput.PICKUP_ALL, ContainerInput.THROW};
        for (DrinkMachineBlock block : machines()) {
            DrinkMachineBlockEntity machine = place(helper, block, Direction.NORTH);
            player.getInventory().clearContent();
            for (int i = 0; i < things.size(); i++) {
                player.getInventory().setItem(i * 3, new ItemStack(things.get(i), Math.min(things.get(i).getDefaultMaxStackSize(), 1 + random.nextInt(40))));
            }
            int before = count(helper, player, machine);
            DrinkMenu.open(player, machine);
            for (int i = 0; i < 400; i++) {
                ContainerInput kind = kinds[random.nextInt(kinds.length)];
                int slot = random.nextInt(3) == 0 ? random.nextInt(Math.max(1, machine.layout().spots().size()))
                        : random.nextInt(player.containerMenu.slots.size());
                player.containerMenu.clicked(slot, kind == ContainerInput.SWAP ? random.nextInt(9) : random.nextInt(2), kind, player);
            }
            for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                ItemStack held = machine.getItem(slot);
                check(helper, held.isEmpty() || machine.canPlaceItem(slot, held), block + ": " + held + " got into slot " + slot);
            }
            player.closeContainer();
            int after = count(helper, player, machine);
            check(helper, before == after, block + ": " + before + " things before the clicks, " + after + " after");
            for (ItemEntity lying : lying(helper)) {
                lying.discard();
            }
            for (int slot = 0; slot < machine.getContainerSize(); slot++) {
                machine.setItem(slot, ItemStack.EMPTY);
            }
        }
        helper.succeed();
    }

    private static List<ItemEntity> lying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(6));
    }

    private static int count(GameTestHelper helper, DrinkGameTests.Guest player, DrinkMachineBlockEntity machine) {
        int all = player.containerMenu.getCarried().getCount();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            all += player.getInventory().getItem(i).getCount();
        }
        for (int i = 0; i < machine.getContainerSize(); i++) {
            all += machine.getItem(i).getCount();
        }
        for (ItemEntity lying : lying(helper)) {
            all += lying.getItem().getCount();
        }
        return all;
    }

    private static void parts(GameTestHelper helper) {
        var player = player(helper);
        // the crusher: its handle turns it, its body opens the screen
        DrinkMachineBlockEntity crusher = place(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), Direction.NORTH);
        crusher.setItem(CrusherDestemmerBlockEntity.INPUT, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 8));
        click(helper, player, 15, 8, 8);
        check(helper, crusher.done() == 1 && player.containerMenu == player.inventoryMenu, "the handle goes round, and no screen opens");
        click(helper, player, 8, 7, 2);
        check(helper, crusher.done() == 1 && player.containerMenu instanceof DrinkMenu, "its body opens the screen and turns nothing");
        player.closeContainer();
        // the press: its bar on top, its basket under it
        DrinkMachineBlockEntity press = place(helper, DrinkMachines.BASKET_PRESS.get(), Direction.NORTH);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkCrops.CHARDONNAY.grapes().get(), 8));
        click(helper, player, 2, 15, 8);
        check(helper, press.done() == 1 && player.containerMenu == player.inventoryMenu, "the press's bar is its handle");
        click(helper, player, 8, 6, 2);
        check(helper, press.done() == 1 && player.containerMenu instanceof DrinkMenu, "its basket is not");
        player.closeContainer();
        // the roaster: from the hopper what is in the hopper, from the tray what is in the tray
        DrinkMachineBlockEntity roaster = place(helper, DrinkCafe.COFFEE_ROASTER.get(), Direction.NORTH);
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 5));
        roaster.setItem(CoffeeRoasterBlockEntity.OUTPUT, new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get(), 3));
        player.setShiftKeyDown(true);
        click(helper, player, 7, 16, 8);
        check(helper, player.getMainHandItem().is(DrinkCafe.GREEN_COFFEE_BEANS.get()), "the hopper's beans from the hopper");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(helper, player, 8, 2.5, 1);
        check(helper, player.getMainHandItem().is(DrinkCafe.ROASTED_COFFEE_BEANS.get()), "the tray's from the tray");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // the tray empty now: aimed at it, nothing comes out, and the hopper keeps its beans
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 4));
        click(helper, player, 8, 2.5, 1);
        check(helper, player.getMainHandItem().isEmpty() && roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount() == 4,
                "an empty tray gives nothing, not the hopper's beans: " + player.getMainHandItem());
        player.setShiftKeyDown(false);
        // beans in hand go to the hopper wherever the roaster is clicked, and the hopper is the part outlined for them
        DrinkMachineBlock.Part forBeans = ((DrinkMachineBlock) roaster.getBlockState().getBlock()).partFor(roaster,
                new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get()));
        check(helper, forBeans != null && forBeans.holds(CoffeeRoasterBlockEntity.INPUT), "the hopper is where beans go: " + forBeans);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 2));
        click(helper, player, 8, 2.5, 1);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount() == 6, "used on the tray, they go into the hopper");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    /** Faced any way, the same part is worked by a click where it has turned to. */
    private static void turned(GameTestHelper helper) {
        var player = player(helper);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            DrinkMachineBlockEntity crusher = place(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), facing);
            crusher.setItem(CrusherDestemmerBlockEntity.INPUT, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 8));
            click(helper, player, 15, 8, 8);
            check(helper, crusher.done() == 1, "facing " + facing + ", its handle turns");
            crusher.setItem(CrusherDestemmerBlockEntity.INPUT, ItemStack.EMPTY);
            DrinkMachineBlockEntity samovar = place(helper, DrinkCafe.SAMOVAR.get(), facing);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()));
            click(helper, player, 8, 1, 3);
            check(helper, CupStand.vessel(samovar.getItem(SamovarBlockEntity.CUP)), "facing " + facing + ", a cup is set in it");
            player.setShiftKeyDown(true);
            click(helper, player, 8, 1, 3);
            player.setShiftKeyDown(false);
            check(helper, samovar.getItem(SamovarBlockEntity.CUP).isEmpty(), "facing " + facing + ", and taken back");
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    private static void one(GameTestHelper helper) {
        var player = player(helper);
        DrinkMachineBlockEntity roaster = place(helper, DrinkCafe.COFFEE_ROASTER.get(), Direction.NORTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 10));
        player.setShiftKeyDown(true);
        click(helper, player, 7, 16, 8);
        click(helper, player, 7, 16, 8);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount() == 2 && player.getMainHandItem().getCount() == 8,
                "sneaking, one at a click: " + roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount());
        player.setShiftKeyDown(false);
        click(helper, player, 7, 16, 8);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount() == 10 && player.getMainHandItem().isEmpty(), "standing, the rest");
        helper.succeed();
    }

    private static void builds(GameTestHelper helper) {
        var player = player(helper);
        for (DrinkMachineBlock block : List.of(DrinkCafe.SAMOVAR.get(), DrinkMachines.MALT_KILN.get())) {
            DrinkMachineBlockEntity machine = place(helper, block, Direction.NORTH);
            int fuel = machine.layout().fuel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 4));
            player.setShiftKeyDown(true);
            click(helper, player, 8, 16, 11);
            check(helper, machine.getItem(fuel).isEmpty() && helper.getBlockState(AT.above()).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS),
                    block + ": sneaking, planks are built with, not burnt: " + helper.getBlockState(AT.above()));
            helper.setBlock(AT.above(), net.minecraft.world.level.block.Blocks.AIR);
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 4));
            click(helper, player, 8, 3, block == DrinkCafe.SAMOVAR.get() ? 6 : 0);
            check(helper, machine.getItem(fuel).is(Items.OAK_PLANKS) && machine.getItem(fuel).getCount() == 4, block + ": standing, they are its fuel: " + machine.getItem(fuel));
        }
        player.setGameMode(GameType.CREATIVE);
        helper.succeed();
    }

    /** A full cup looked at in its middle is the part clicked, and comes into the hand; no screen opens. */
    private static void cupsSeen(GameTestHelper helper) {
        var player = player(helper);
        BlockPos abs = helper.absolutePos(AT);
        for (DrinkMachineBlock block : List.of(DrinkCafe.SAMOVAR.get(), DrinkCafe.COCOA_POT.get(), DrinkCafe.COFFEE_MACHINE.get(),
                DrinkMachines.FERMENTATION_TANK.get())) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                // the machine on a counter, two blocks off (eyes 0.62 over its foot); on the floor, 2.75 blocks off
                for (Vec3 eye : List.of(new Vec3(8, 9.92, -32), new Vec3(8, 25.92, -44))) {
                    DrinkMachineBlockEntity machine = place(helper, block, facing);
                    machine.setItem(machine.cupSlot(), dev.nookcask.drink.HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()),
                            dev.nookcask.registry.DrinkLiquids.fluid(dev.nookcask.liquid.Liquid.BLACK_TEA)));
                    BlockHitResult hit = DrinkGameTests.look(helper, abs, facing, eye, new Vec3(CupStand.X, 3.5, CupStand.Z));
                    var part = DrinkGameTests.on(hit, abs) ? block.partAt(abs, machine.getBlockState(), hit.getLocation()) : null;
                    check(helper, part != null && part.use() == DrinkMachineBlock.Use.CUP, block + " facing " + facing + ", its cup seen from " + eye
                            + ": the look lands on " + part);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
                    check(helper, dev.nookcask.drink.HandDrinks.in(player.getMainHandItem()) != null && machine.getItem(machine.cupSlot()).isEmpty()
                            && player.containerMenu == player.inventoryMenu, block + " facing " + facing + ": the cup in the hand, not " + player.getMainHandItem());
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
            }
        }
        helper.succeed();
    }

    /** Shift-clicked out of a machine: what went in back to the inventory first, what it made to the hotbar first. */
    private static void shiftedOut(GameTestHelper helper) {
        var player = player(helper);
        DrinkMachineBlockEntity roaster = place(helper, DrinkCafe.COFFEE_ROASTER.get(), Direction.NORTH);
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 5));
        roaster.setItem(CoffeeRoasterBlockEntity.OUTPUT, new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get(), 3));
        DrinkMenu.open(player, roaster);
        for (int i = 0; i < roaster.layout().spots().size(); i++) {
            player.containerMenu.clicked(i, 0, ContainerInput.QUICK_MOVE, player);
        }
        int green = -1, roasted = -1;
        for (int i = 0; i < 36; i++) { // 0-8 the hotbar, 9-35 above it
            green = player.getInventory().getItem(i).is(DrinkCafe.GREEN_COFFEE_BEANS.get()) ? i : green;
            roasted = player.getInventory().getItem(i).is(DrinkCafe.ROASTED_COFFEE_BEANS.get()) ? i : roasted;
        }
        check(helper, roasted >= 0 && roasted < 9, "what it made in the hotbar: slot " + roasted);
        check(helper, green >= 9, "what went in back above the hotbar: slot " + green);
        player.closeContainer();
        helper.succeed();
    }

    /** The bottle at the filler, seen from the front, is the part a look finds. */
    private static void bottleSeen(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(AT);
        DrinkMachineBlock block = DrinkBottling.BOTTLER.get();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            DrinkMachineBlockEntity bottler = place(helper, block, facing);
            BlockHitResult hit = DrinkGameTests.look(helper, abs, facing, new Vec3(8, 9.92, -32), new Vec3(8, 4, 8));
            var part = DrinkGameTests.on(hit, abs) ? block.partAt(abs, bottler.getBlockState(), hit.getLocation()) : null;
            check(helper, part != null && part.holds(BottlerBlockEntity.BOTTLES), "facing " + facing + ", its bottle seen: " + part);
        }
        helper.succeed();
    }

    /** The teapot on the Samovar's crown, seen from the front, is where its leaves are. */
    private static void teapotSeen(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(AT);
        DrinkMachineBlock block = DrinkCafe.SAMOVAR.get();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            DrinkMachineBlockEntity samovar = place(helper, block, facing);
            BlockHitResult hit = DrinkGameTests.look(helper, abs, facing, new Vec3(8, 25.92, -32), new Vec3(8, 14.5, 10.5));
            var part = DrinkGameTests.on(hit, abs) ? block.partAt(abs, samovar.getBlockState(), hit.getLocation()) : null;
            check(helper, part != null && part.holds(SamovarBlockEntity.LEAVES), "facing " + facing + ", its teapot seen: " + part);
        }
        helper.succeed();
    }

    /** A machine whose work is seen to lie on it when it is done: what it is, where it is looked at, and what is on its way there. */
    private record Made(DrinkMachineBlock block, int out, Item made, int in, Item working, Vec3 eye, Vec3 at) {}

    private static List<Made> made() {
        Vec3 standing = new Vec3(8, 25.92, -24); // eyes 1.62 blocks up, a block and a half off
        return List.of(
                new Made(DrinkBottling.BOTTLER.get(), BottlerBlockEntity.OUTPUT, DrinkBottling.BOTTLED_RED_WINE.get(), BottlerBlockEntity.BOTTLES,
                        DrinkBottling.EMPTY_WINE_BOTTLE.get(), new Vec3(8, 9.92, -32), new Vec3(8, 4, 8)),
                new Made(DrinkCafe.TEA_ROLLER.get(), TeaRollerBlockEntity.OUTPUT, DrinkCafe.ROLLED_TEA_LEAVES.get(), TeaRollerBlockEntity.INPUT,
                        DrinkCafe.WITHERED_TEA_LEAVES.get(), standing, new Vec3(6, 9, 3)),
                new Made(DrinkCafe.COFFEE_ROASTER.get(), CoffeeRoasterBlockEntity.OUTPUT, DrinkCafe.ROASTED_COFFEE_BEANS.get(), CoffeeRoasterBlockEntity.INPUT,
                        DrinkCafe.GREEN_COFFEE_BEANS.get(), standing, new Vec3(8, 3, 2)),
                new Made(DrinkMachines.MALT_KILN.get(), MaltKilnBlockEntity.OUTPUT, DrinkMachines.MALT.get(), MaltKilnBlockEntity.INPUT,
                        DrinkCrops.BARLEY_GRAIN.get(), standing, new Vec3(8, 14, 6)),
                new Made(DrinkCafe.TEA_TRAY.get(), TeaTrayBlockEntity.OUTPUT, DrinkCafe.OXIDIZED_TEA_LEAVES.get(), -1, null, standing, new Vec3(8, 2, 8)));
    }

    /** A click of a look at {@code made}'s own place on the machine that stands there. */
    private static void clickMade(GameTestHelper helper, DrinkGameTests.Guest player, Made made, DrinkMachineBlockEntity machine) {
        BlockHitResult hit = DrinkGameTests.look(helper, helper.absolutePos(AT), machine.getBlockState().getValue(DrinkMachineBlock.FACING), made.eye(), made.at());
        check(helper, DrinkGameTests.on(hit, helper.absolutePos(AT)), made.block() + ": the look lands on it, not " + hit.getBlockPos());
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /**
     * What a machine has made comes up into an empty hand where it is seen to lie (the user, 2026-12-25): the bottle under the valve, the
     * leaves on the table, the beans and the malt in their trays. What is on its way there stays; with nothing done, or something in hand, the
     * same click opens the screen.
     */
    private static void madeTaken(GameTestHelper helper) {
        var player = player(helper);
        for (Made made : made()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                String what = made.block() + " facing " + facing;
                DrinkMachineBlockEntity machine = place(helper, made.block(), facing);
                if (made.in() >= 0) {
                    machine.setItem(made.in(), new ItemStack(made.working(), 4));
                    clickMade(helper, player, made, machine);
                    check(helper, player.getMainHandItem().isEmpty() && player.containerMenu instanceof DrinkMenu, what + ", nothing done: its screen, not " + player.getMainHandItem());
                    player.closeContainer();
                }
                machine.setItem(made.out(), new ItemStack(made.made(), 3));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT));
                clickMade(helper, player, made, machine);
                check(helper, player.getMainHandItem().is(Items.FLINT) && player.containerMenu instanceof DrinkMenu && machine.getItem(made.out()).getCount() == 3,
                        what + ", a flint in hand: its screen");
                player.closeContainer();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                clickMade(helper, player, made, machine);
                check(helper, player.getMainHandItem().is(made.made()) && player.getMainHandItem().getCount() == 3 && machine.getItem(made.out()).isEmpty(),
                        what + ": in the hand " + player.getMainHandItem());
                check(helper, player.containerMenu == player.inventoryMenu && player.said.isEmpty(), what + ": and no screen, nothing said: " + player.said);
                check(helper, made.in() < 0 || machine.getItem(made.in()).getCount() == 4, what + ": what is not done stays");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        }
        helper.succeed();
    }

    /** The press that took it, held on, does nothing more: no screen, no word on where it goes next, and nothing put back. */
    private static void madeHeldOn(GameTestHelper helper) {
        var player = player(helper);
        var steps = helper.startSequence();
        for (Made made : made()) {
            DrinkMachineBlockEntity[] machine = {null};
            Runnable held = () -> {
                clickMade(helper, player, made, machine[0]);
                check(helper, player.getMainHandItem().is(made.made()) && machine[0].getItem(made.out()).isEmpty() && player.said.isEmpty()
                        && player.containerMenu == player.inventoryMenu, made.block() + ", held on: " + player.getMainHandItem() + " in hand, said " + player.said);
            };
            steps = steps.thenExecuteAfter(12, () -> {
                machine[0] = place(helper, made.block(), Direction.NORTH);
                machine[0].setItem(made.out(), new ItemStack(made.made(), 3));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                held.run();
            }).thenExecuteAfter(4, held).thenExecuteAfter(4, held);
        }
        steps.thenSucceed();
    }

    /** The power gauge is coloured by the power there is, whether the machine works or rests. */
    private static void powerTold(GameTestHelper helper) {
        var player = player(helper);
        var machine = (dev.nookcask.cafe.CoffeeMachineBlockEntity) place(helper, DrinkCafe.COFFEE_MACHINE.get(), Direction.NORTH);
        DrinkMenu.open(player, machine);
        for (int energy : new int[] {dev.nookcask.cafe.CoffeeMachineBlockEntity.CAPACITY, 0}) {
            machine.energy().set(energy);
            player.containerMenu.broadcastChanges();
            var tone = ((DrinkMenu) player.containerMenu).sheet().power();
            check(helper, tone == (energy == 0 ? dev.nookworks.machine.MachineStatus.Tone.BAD : dev.nookworks.machine.MachineStatus.Tone.GOOD),
                    "at rest with " + energy + " FE its gauge is " + tone);
        }
        player.closeContainer();
        helper.succeed();
    }
}
