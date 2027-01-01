package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Malt Kiln's own fire (the user, 2026-12-25: its door was drawn, and no fuel went in): fuel behind the door, by hand, hopper and
 * pipe; burnt only for work there is, and none of it over heat from below; kept with the world.
 */
final class KilnTests {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    /** What a malt takes, by the recipe there is: ticks and mB. */
    private static final int MALTING = 100;
    private static final int STEEP = 100;
    private static final int CHARCOAL = 1_600;

    private KilnTests() {}

    static void register() {
        test("kiln_malts_over_a_fire_of_its_own", KilnTests::ownFire);
        test("kiln_lights_no_fuel_for_nothing", KilnTests::nothingForNothing);
        test("kiln_burns_none_of_its_fuel_over_heat", KilnTests::heatBelow);
        test("kiln_fuel_goes_in_by_hopper_and_pipe_and_only_what_it_leaves_comes_out", KilnTests::lines);
        test("kiln_its_fire_is_saved_with_the_world", KilnTests::saved);
        test("kiln_fuel_goes_in_at_a_click_and_comes_out_by_the_door", KilnTests::byHand);
        test("kiln_a_burnt_fuels_bucket_is_never_lost", KilnTests::buckets);
    }

    private static MaltKilnBlockEntity kiln(GameTestHelper helper, Direction facing, int barley, int water) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, DrinkMachines.MALT_KILN.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, facing));
        MaltKilnBlockEntity kiln = helper.getBlockEntity(AT, MaltKilnBlockEntity.class);
        if (barley > 0) {
            kiln.setItem(MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), barley));
        }
        Tanks.set(kiln.tanks().getFirst().handler(), Fluids.WATER, water);
        return kiln;
    }

    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), helper.getLevel().getBlockState(machine.getBlockPos()), machine);
        }
    }

    private static int malt(MaltKilnBlockEntity kiln) {
        return kiln.getItem(MaltKilnBlockEntity.OUTPUT).getCount();
    }

    private static int fuel(MaltKilnBlockEntity kiln) {
        return kiln.getItem(MaltKilnBlockEntity.FUEL).getCount();
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents says ? says.getKey() : line.getString();
    }

    private static boolean lamp(GameTestHelper helper) {
        BlockState state = helper.getBlockState(AT);
        return state.getValue(DrinkMachineBlock.RUNNING) && state.getLightEmission() > 0;
    }

    /** No fire under it: it asks for fuel or heat; charcoal behind its door, it malts, sixteen for a piece, and goes out when there is none. */
    private static void ownFire(GameTestHelper helper) {
        MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 20, MaltKilnBlockEntity.WATER);
        run(helper, kiln, 200);
        check(helper, malt(kiln) == 0 && !kiln.fire() && !lamp(helper), "with no fuel and no heat, cold");
        check(helper, key(kiln.said()).equals("nookcask.malt_kiln.no_heat") && MachineAlerts.statusOf(kiln) == MachineStatus.NO_FUEL,
                "and it says what is wanting: " + kiln.said() + ", " + MachineAlerts.statusOf(kiln));
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.CHARCOAL, 2));
        check(helper, key(kiln.said()).equals("nookcask.malt_kiln.working"), "fuel laid, it does not ask for it: " + kiln.said());
        run(helper, kiln, MALTING - 1);
        check(helper, malt(kiln) == 0 && kiln.fire() && lamp(helper) && kiln.steams() && fuel(kiln) == 1 && kiln.done() == MALTING - 1, "lit, one piece burning, its door glows");
        check(helper, MachineAlerts.statusOf(kiln) == MachineStatus.RUNNING, "running: " + MachineAlerts.statusOf(kiln));
        run(helper, kiln, 1);
        check(helper, malt(kiln) == 1 && kiln.getItem(MaltKilnBlockEntity.INPUT).getCount() == 19
                && kiln.tanks().getFirst().amount() == MaltKilnBlockEntity.WATER - STEEP, "a malt for a grain and its water: " + malt(kiln));
        run(helper, kiln, CHARCOAL - MALTING);
        check(helper, malt(kiln) == CHARCOAL / MALTING && fuel(kiln) == 1, "sixteen for a piece of charcoal: " + malt(kiln) + ", " + fuel(kiln) + " left");
        run(helper, kiln, 1);
        check(helper, fuel(kiln) == 0 && kiln.fire(), "then the next is lit");
        // the grain runs out: the fire burns down by itself, its door glowing until then
        run(helper, kiln, 4 * MALTING);
        check(helper, malt(kiln) == 20 && kiln.getItem(MaltKilnBlockEntity.INPUT).isEmpty() && kiln.fire() && lamp(helper) && !kiln.steams(),
                "all malted, the fire burns on, and nothing steams on it: " + malt(kiln));
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.CHARCOAL, 3));
        run(helper, kiln, CHARCOAL);
        check(helper, !kiln.fire() && !lamp(helper) && fuel(kiln) == 3, "out, and nothing lit after it: " + fuel(kiln));
        helper.succeed();
    }

    /** No grain, no water, no room for the malt, held by redstone: no piece is lit, whatever is laid. */
    private static void nothingForNothing(GameTestHelper helper) {
        for (String why : List.of("no grain", "no water", "too little water", "no room", "other malt in the way", "redstone")) {
            helper.setBlock(AT.east(), Blocks.AIR);
            MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, why.equals("no grain") ? 0 : 4,
                    why.equals("no water") ? 0 : why.equals("too little water") ? STEEP - 1 : 1_000);
            kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.CHARCOAL, 3));
            if (why.equals("no room")) {
                kiln.setItem(MaltKilnBlockEntity.OUTPUT, new ItemStack(DrinkMachines.MALT.get(), 64));
            } else if (why.equals("other malt in the way")) {
                kiln.setItem(MaltKilnBlockEntity.OUTPUT, new ItemStack(Items.STICK));
            } else if (why.equals("redstone")) {
                helper.setBlock(AT.east(), Blocks.REDSTONE_BLOCK);
            }
            run(helper, kiln, 2 * MALTING);
            check(helper, fuel(kiln) == 3 && !kiln.fire() && !lamp(helper) && kiln.getItem(MaltKilnBlockEntity.INPUT).getCount() == (why.equals("no grain") ? 0 : 4),
                    why + ": " + fuel(kiln) + " of 3 pieces left, says " + kiln.said());
            check(helper, !key(kiln.said()).equals("nookcask.malt_kiln.no_heat"), why + " is what it says, not that it is cold: " + kiln.said());
        }
        helper.setBlock(AT.east(), Blocks.AIR);
        helper.succeed();
    }

    /** Over a campfire it burns none of its own; the campfire out, it lights a piece; lit again, that piece burns down and no other is lit. */
    private static void heatBelow(GameTestHelper helper) {
        for (Block fire : List.of(Blocks.CAMPFIRE, Blocks.MAGMA_BLOCK)) {
            helper.setBlock(AT.below(), fire);
            MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 40, MaltKilnBlockEntity.WATER);
            kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.STICK, 3)); // 100 ticks each
            run(helper, kiln, 5 * MALTING);
            check(helper, malt(kiln) == 5 && fuel(kiln) == 3, fire + " works it: " + malt(kiln) + " malt, " + fuel(kiln) + " of 3 sticks left");
            helper.setBlock(AT.below(), Blocks.STONE);
            run(helper, kiln, MALTING);
            check(helper, malt(kiln) == 6 && fuel(kiln) == 2, "with that gone, a stick a malt: " + malt(kiln) + ", " + fuel(kiln));
            run(helper, kiln, 10);
            helper.setBlock(AT.below(), fire);
            run(helper, kiln, 2 * MALTING - 10);
            check(helper, malt(kiln) == 8 && fuel(kiln) == 1, "and back, no other is lit: " + malt(kiln) + ", " + fuel(kiln));
        }
        helper.succeed();
    }

    /** Grain and fuel in one hopper, from the top or a side, and by pipe from anywhere, each to its place; out come malt and a burnt fuel's bucket alone. */
    private static void lines(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(AT);
        for (Direction side : Direction.values()) {
            MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 0, 1_000);
            ItemStack coal = HopperBlockEntity.addItem(null, kiln, new ItemStack(Items.COAL), side);
            ItemStack grain = HopperBlockEntity.addItem(null, kiln, new ItemStack(DrinkCrops.BARLEY_GRAIN.get()), side);
            ItemStack stone = HopperBlockEntity.addItem(null, kiln, new ItemStack(Items.COBBLESTONE), side);
            check(helper, coal.isEmpty() && kiln.getItem(MaltKilnBlockEntity.FUEL).is(Items.COAL) && stone.getCount() == 1, "a hopper's coal from " + side + ": " + kiln.getItem(MaltKilnBlockEntity.FUEL));
            check(helper, grain.isEmpty() == (side != Direction.DOWN), "and its barley: " + kiln.getItem(MaltKilnBlockEntity.INPUT));
        }
        for (Direction side : new Direction[] {null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.EAST}) {
            MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 0, 0);
            ResourceHandler<ItemResource> pipe = helper.getLevel().getCapability(Capabilities.Item.BLOCK, abs, side);
            check(helper, moved(pipe, Items.CHARCOAL, 9, true) == 9 && moved(pipe, DrinkCrops.BARLEY_GRAIN.get(), 5, true) == 5
                    && moved(pipe, Items.COBBLESTONE, 5, true) == 0, "a pipe at " + side + " brings both");
            check(helper, fuel(kiln) == 9 && kiln.getItem(MaltKilnBlockEntity.INPUT).getCount() == 5, "each in its place: " + kiln.getItem(MaltKilnBlockEntity.FUEL));
            check(helper, moved(pipe, Items.CHARCOAL, 9, false) == 0 && moved(pipe, DrinkCrops.BARLEY_GRAIN.get(), 5, false) == 0, "and takes neither away");
            kiln.setItem(MaltKilnBlockEntity.OUTPUT, new ItemStack(DrinkMachines.MALT.get(), 4));
            kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.BUCKET));
            check(helper, moved(pipe, DrinkMachines.MALT.get(), 4, false) == 4 && moved(pipe, Items.BUCKET, 1, false) == 1, "but the malt, and a burnt fuel's bucket");
        }
        // a hopper under it draws the same: malt and bucket, never the grain or the coal
        helper.setBlock(AT.below(), Blocks.HOPPER);
        MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 3, 0);
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.COAL, 3));
        HopperBlockEntity hopper = helper.getBlockEntity(AT.below(), HopperBlockEntity.class);
        check(helper, !HopperBlockEntity.suckInItems(helper.getLevel(), hopper), "nothing for a hopper yet");
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.BUCKET));
        check(helper, HopperBlockEntity.suckInItems(helper.getLevel(), hopper) && hopper.getItem(0).is(Items.BUCKET) && fuel(kiln) == 0, "the bucket drawn: " + hopper.getItem(0));
        helper.succeed();
    }

    private static int moved(ResourceHandler<ItemResource> pipe, Item item, int amount, boolean in) {
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = in ? pipe.insert(ItemResource.of(item), amount, transaction) : pipe.extract(ItemResource.of(item), amount, transaction);
            transaction.commit();
            return moved;
        }
    }

    /** Saved and loaded in the middle of a piece, it burns on from there: no second piece lit early, none burnt for nothing. */
    private static void saved(GameTestHelper helper) {
        MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 30, MaltKilnBlockEntity.WATER);
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.CHARCOAL, 2));
        run(helper, kiln, 1_000 + 40);
        CompoundTag tag = kiln.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockState state = kiln.getBlockState();
        helper.getLevel().removeBlockEntity(kiln.getBlockPos());
        MaltKilnBlockEntity again = (MaltKilnBlockEntity) BlockEntity.loadStatic(kiln.getBlockPos(), state, tag, helper.getLevel().registryAccess());
        helper.getLevel().setBlockEntity(again);
        check(helper, again.fire() && malt(again) == 10 && again.done() == 40 && fuel(again) == 1, "as it was: " + malt(again) + " malt, " + again.done() + " ticks, " + fuel(again) + " left");
        run(helper, again, CHARCOAL - 1_040);
        check(helper, malt(again) == 16 && fuel(again) == 1, "the first piece burns to its end: " + malt(again) + ", " + fuel(again));
        run(helper, again, 1);
        check(helper, fuel(again) == 0 && again.fire(), "then the second");
        // and the chunk is marked while it burns with nothing to malt: a restart is not to give the piece back
        again.setItem(MaltKilnBlockEntity.INPUT, ItemStack.EMPTY);
        run(helper, again, 1);
        var chunk = helper.getLevel().getChunkAt(again.getBlockPos());
        chunk.tryMarkSaved();
        run(helper, again, 20);
        check(helper, chunk.isUnsaved(), "a second of its fire marks the chunk");
        helper.succeed();
    }

    /** Fuel in hand goes in wherever on it it is used, all of it, or sneaking one; behind the door a sneaking empty hand finds it, on the tray the grain. */
    private static void byHand(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        var player = DrinkGameTests.survivalPlayer(helper, said);
        player.getInventory().clearContent();
        Vec3 stand = helper.absoluteVec(new Vec3(3.5, 2, 0.5));
        player.snapTo(stand.x, stand.y, stand.z);
        BlockPos abs = helper.absolutePos(AT);
        Vec3 eye = new Vec3(8, 25.92, -24);
        Vec3 door = new Vec3(8, 5, 0);
        Vec3 tray = new Vec3(8, 14, 8);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            MaltKilnBlockEntity kiln = kiln(helper, facing, 7, 0);
            DrinkMachineBlock block = DrinkMachines.MALT_KILN.get();
            BlockHitResult atDoor = DrinkGameTests.look(helper, abs, facing, eye, door);
            BlockHitResult atTray = DrinkGameTests.look(helper, abs, facing, eye, tray);
            var part = DrinkGameTests.on(atDoor, abs) ? block.partAt(abs, kiln.getBlockState(), atDoor.getLocation()) : null;
            check(helper, part != null && part.holds(MaltKilnBlockEntity.FUEL), facing + ": the door seen from the front: " + part);
            var outlined = block.partFor(kiln, new ItemStack(Items.COAL));
            check(helper, outlined != null && outlined.drawn().equals(part.drawn()), facing + ": with coal in hand the door is outlined: " + outlined);
            use(player, helper, new ItemStack(Items.COAL, 5), false, atTray);
            check(helper, fuel(kiln) == 5 && player.getMainHandItem().isEmpty() && kiln.getItem(MaltKilnBlockEntity.INPUT).getCount() == 7, facing + ": five coals in: " + fuel(kiln));
            use(player, helper, new ItemStack(Items.COAL, 5), true, atDoor);
            check(helper, fuel(kiln) == 6 && player.getMainHandItem().getCount() == 4, facing + ": sneaking, one more: " + fuel(kiln));
            use(player, helper, new ItemStack(Items.OAK_PLANKS, 4), false, atDoor);
            check(helper, fuel(kiln) == 6 && player.getMainHandItem().getCount() == 4 && said.stream().map(KilnTests::key).toList().equals(List.of("nookcask.machine.slot_holds")),
                    facing + ": planks on top of coal are refused with a word: " + said);
            said.clear();
            use(player, helper, ItemStack.EMPTY, false, atDoor);
            check(helper, player.containerMenu instanceof DrinkMenu && player.getMainHandItem().isEmpty() && fuel(kiln) == 6, facing + ": an empty hand at the door opens its screen");
            player.closeContainer();
            use(player, helper, ItemStack.EMPTY, true, atDoor);
            check(helper, player.getMainHandItem().is(Items.COAL) && player.getMainHandItem().getCount() == 6 && fuel(kiln) == 0, facing + ": sneaking, it takes the coal out: " + player.getMainHandItem());
            said.clear();
        }
        helper.succeed();
    }

    private static void use(DrinkGameTests.Guest player, GameTestHelper helper, ItemStack held, boolean sneaking, BlockHitResult hit) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
    }

    /** A lava bucket burnt leaves its bucket in the place of the fuel, and of several in one stack each its own, at the kiln as at the Samovar. */
    private static void buckets(GameTestHelper helper) {
        MaltKilnBlockEntity kiln = kiln(helper, Direction.NORTH, 4, 1_000);
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.LAVA_BUCKET));
        run(helper, kiln, MALTING);
        check(helper, malt(kiln) == 1 && kiln.getItem(MaltKilnBlockEntity.FUEL).is(Items.BUCKET), "lava burns, its bucket left: " + kiln.getItem(MaltKilnBlockEntity.FUEL));
        ItemStack three = new ItemStack(Items.LAVA_BUCKET);
        three.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 16);
        three.setCount(3);
        for (boolean samovar : new boolean[] {false, true}) {
            DrinkMachineBlockEntity machine;
            int slot;
            if (samovar) {
                helper.setBlock(AT, Blocks.AIR);
                helper.setBlock(AT, DrinkCafe.SAMOVAR.get());
                machine = helper.getBlockEntity(AT, SamovarBlockEntity.class);
                machine.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get()));
                Tanks.set(machine.tanks().getFirst().handler(), Fluids.WATER, 1_000);
                slot = SamovarBlockEntity.FUEL;
            } else {
                machine = kiln(helper, Direction.NORTH, 4, 1_000);
                slot = MaltKilnBlockEntity.FUEL;
            }
            machine.setItem(slot, three.copy());
            lying(helper).forEach(ItemEntity::discard); // (what the one before it held)
            run(helper, machine, 1);
            check(helper, machine.fire() && machine.getItem(slot).is(Items.LAVA_BUCKET) && machine.getItem(slot).getCount() == 2
                    && lying(helper).stream().filter(lies -> lies.getItem().is(Items.BUCKET)).mapToInt(lies -> lies.getItem().getCount()).sum() == 1,
                    machine.getBlockState().getBlock() + ": one of three burning, its bucket beside it: " + machine.getItem(slot) + ", " + lying(helper));
        }
        helper.succeed();
    }

    private static List<ItemEntity> lying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3), ItemEntity::isAlive);
    }
}
