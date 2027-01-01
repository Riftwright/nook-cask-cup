package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bottling.BottlerBlock;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlock;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkRegistries;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.Carrying;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.PipePorts;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Drive;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModOil;
import dev.nookworks.rope.TiedLoadEntity;
import dev.nookworks.rope.TiedLoads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Our blocks under Nookworks' carried blocks - its rope, Nook Technology's Hand Truck (the user, 2026-12-24): which go and which stay;
 * each of our machines of one block taken full and at work and set down turned, all in it as it was; what it knew of its old
 * neighbours forgotten - their drive, their belt too - and its new ones met; a two-high one left whole.
 */
final class CarryTests {
    private static final BlockPos FROM = new BlockPos(1, 2, 1);
    private static final BlockPos TO = new BlockPos(5, 2, 5);
    /** Full cubes with nothing in them go as any such block does. */
    private static final Set<String> CUBES = Set.of("cork_oak_log", "cork_oak_wood", "stripped_cork_oak_log", "stripped_cork_oak_wood", "cork_oak_leaves");

    private CarryTests() {}

    static void register() {
        test("carry_every_block_goes_or_stays_as_decided", CarryTests::everyBlock);
        test("carry_takes_each_machine_full_and_at_work", CarryTests::whole);
        test("carry_leaves_its_old_neighbours_behind", CarryTests::neighbours);
        test("carry_leaves_its_old_drive_behind", CarryTests::oldDrive);
        test("carry_meets_the_drive_where_it_is_set_down", CarryTests::newDrive);
        test("carry_brings_a_bottler_off_its_belt", CarryTests::offItsBelt);
        test("carry_brings_an_espresso_machine_off_its_signal", CarryTests::signal);
        test("carry_leaves_a_two_high_machine_whole", CarryTests::twoHigh);
        test("carry_says_what_is_in_it", CarryTests::says);
        test("carry_the_press_that_unties_a_roaster_takes_no_beans", helper -> heldOn(helper, DrinkCafe.COFFEE_ROASTER.get(), 0, DrinkCafe.GREEN_COFFEE_BEANS.get()));
        test("carry_the_press_that_unties_a_tea_tray_takes_no_leaves", helper -> heldOn(helper, DrinkCafe.TEA_TRAY.get(), TeaTrayBlockEntity.OUTPUT, Items.WHEAT));
    }

    /** A machine of one block - a new one too - goes, and the Keg; a two-high one, furniture, what stands on a table and what grows stay. */
    private static void everyBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        int go = 0;
        for (var entry : DrinkRegistries.BLOCKS.getEntries()) {
            Block block = entry.get();
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            boolean machine = block instanceof DrinkMachineBlock && !(block instanceof TallMachineBlock) || block == DrinkBar.KEG.get();
            boolean goes = machine || CUBES.contains(name) || name.endsWith("_bar_counter");
            helper.setBlock(FROM, block.defaultBlockState());
            BlockState state = helper.getBlockState(FROM);
            Carrying.Check carry = Carrying.check(level, helper.absolutePos(FROM), null);
            if (carry.isOk() != goes || Carrying.couldCarry(state) != goes) {
                wrong.add(name + (goes ? " should go: " + carry.reason() : " should stay"));
            }
            if (machine != state.is(Carrying.CARRIABLE)) {
                wrong.add(name + (machine ? " should be" : " should not be") + " in #nookworks:carriable");
            }
            go += machine ? 1 : 0;
            level.setBlock(helper.absolutePos(FROM), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        check(helper, wrong.isEmpty() && go == 14, go + " machines go; " + wrong);
        helper.succeed();
    }

    /** Every slot and tank filled, every count it keeps under way: taken, nothing left or dropped; put down a quarter turned, all as it was. */
    private static void whole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (var entry : DrinkRegistries.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!block.defaultBlockState().is(Carrying.CARRIABLE)) {
                continue;
            }
            helper.setBlock(FROM, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
            BlockEntity machine = level.getBlockEntity(helper.absolutePos(FROM));
            CompoundTag was = busy(helper, machine);
            check(helper, was.size() > (block == DrinkBar.KEG.get() ? 0 : 2), block + " holds something: " + was);
            CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElse(null);
            check(helper, carried != null && helper.getBlockState(FROM).isAir(), block + " taken: " + helper.getBlockState(FROM));
            check(helper, dropped(helper).isEmpty(), block + " dropped " + dropped(helper));
            Carrying.Put put = Carrying.put(level, helper.absolutePos(TO), Rotation.CLOCKWISE_90, carried, null);
            BlockState there = helper.getBlockState(TO);
            check(helper, put.placed() && there.is(block) && there.getValue(HorizontalDirectionalBlock.FACING) == Direction.EAST, block + " put down turned: " + there);
            CompoundTag now = level.getBlockEntity(helper.absolutePos(TO)).saveCustomOnly(level.registryAccess());
            check(helper, now.equals(was), block + " as it was: " + was + " became " + now);
            helper.setBlock(TO, Blocks.AIR);
            dropped(helper).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** {@code machine} with something in each tank and slot, and each number it keeps set to one of its own, as it then saves itself. */
    private static CompoundTag busy(GameTestHelper helper, BlockEntity machine) {
        ServerLevel level = helper.getLevel();
        if (machine instanceof KegBlockEntity keg) {
            Tanks.set(keg.tank(), DrinkLiquids.fluid(Liquid.BEER), 3_000);
        } else if (machine instanceof DrinkMachineBlockEntity drinks) {
            drinks.tanks().forEach(tank -> Tanks.set(tank.handler(), DrinkLiquids.fluid(Liquid.RED_WINE), Math.min(750, tank.capacity())));
            for (int slot = 0; slot < drinks.getContainerSize(); slot++) {
                drinks.setItem(slot, new ItemStack(Items.WHEAT, slot == drinks.cupSlot() ? 1 : 2 + slot));
            }
        }
        CompoundTag saved = machine.saveCustomOnly(level.registryAccess());
        int number = 3;
        for (String key : List.copyOf(saved.keySet())) {
            if (saved.get(key) instanceof IntTag && !key.equals("fed_sides") && !key.equals("gave_sides")) {
                saved.putInt(key, number++);
            }
        }
        machine.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        return machine.saveCustomOnly(level.registryAccess());
    }

    /**
     * A filter fed through a pipe at its west, carried: where it stands now no pipe is drawn joined to it, and it lets its vodka
     * out to the west, into a tank there. The side it was fed at kept, it would hold it for good.
     */
    private static void neighbours(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM.west(), ModBlocks.COPPER_PIPE.get());
        helper.setBlock(FROM, DrinkMachines.CHARCOAL_FILTER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        CharcoalFilterBlockEntity filter = helper.getBlockEntity(FROM, CharcoalFilterBlockEntity.class);
        check(helper, helper.getBlockState(FROM).getValue(PipePorts.PORTS.get(Direction.WEST)), "joined to its pipe");
        check(helper, Move.insert(filter.fluids(Direction.WEST), FluidResource.of(DrinkLiquids.fluid(Liquid.NEW_MAKE)), 250) == 250 && filter.fedAt(Direction.WEST),
                "fed at its west side");
        Tanks.set(filter.tanks().get(1).handler(), DrinkLiquids.fluid(Liquid.VODKA), 1_000);
        helper.setBlock(TO.west(), ModBlocks.COPPER_TANK.get());
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        check(helper, Carrying.put(level, helper.absolutePos(TO), Rotation.NONE, carried, null).placed(), "put down");
        check(helper, !helper.getBlockEntity(TO, CharcoalFilterBlockEntity.class).fedAt(Direction.WEST), "nothing has fed it here");
        helper.succeedWhen(() -> {
            check(helper, !helper.getBlockState(TO).getValue(PipePorts.PORTS.get(Direction.WEST)), "no pipe drawn joined to it");
            check(helper, helper.getBlockEntity(TO.west(), CopperTankBlockEntity.class).amount() > 0, "its vodka let out to the west");
        });
    }

    /** A crusher with a Motor at its handle's side, carried: where it stands now nothing turns it, and its handle is there again. */
    private static void oldDrive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM, DrinkMachines.CRUSHER_DESTEMMER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        helper.setBlock(FROM.east(), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.WEST));
        BlockState was = helper.getBlockState(FROM);
        check(helper, was.getValue(Drive.PROPERTY) == Drive.EAST && !((DrinkMachineBlock) was.getBlock()).handleDrawn(was), "the Motor turns it, its handle off: " + was);
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        check(helper, Carrying.put(level, helper.absolutePos(TO), Rotation.NONE, carried, null).placed(), "put down");
        BlockState now = helper.getBlockState(TO);
        check(helper, now.getValue(Drive.PROPERTY) == Drive.NONE && ((DrinkMachineBlock) now.getBlock()).handleDrawn(now),
                "nothing turns it here, and its handle is on: " + now);
        helper.succeed();
    }

    /** One that stood alone, set down against a Motor's shaft: joined to it, as one placed there by hand is. */
    private static void newDrive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM, DrinkMachines.CRUSHER_DESTEMMER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        helper.setBlock(TO.east(), ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, Direction.WEST));
        check(helper, helper.getBlockState(FROM).getValue(Drive.PROPERTY) == Drive.NONE, "nothing turns it");
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        check(helper, Carrying.put(level, helper.absolutePos(TO), Rotation.NONE, carried, null).placed(), "put down");
        check(helper, helper.getBlockState(TO).getValue(Drive.PROPERTY) == Drive.EAST, "joined to the Motor there: " + helper.getBlockState(TO));
        helper.succeed();
    }

    /** A Bottler over a belt, set down where there is none: it stands on the floor, and its bottle with it. */
    private static void offItsBelt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM.below(), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        helper.setBlock(FROM, DrinkBottling.BOTTLER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        level.setBlock(helper.absolutePos(FROM), Block.updateFromNeighbourShapes(helper.getBlockState(FROM), level, helper.absolutePos(FROM)), Block.UPDATE_ALL);
        check(helper, helper.getBlockState(FROM).getValue(BottlerBlock.ON_BELT), "it stands over the belt: " + helper.getBlockState(FROM));
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        check(helper, Carrying.put(level, helper.absolutePos(TO), Rotation.NONE, carried, null).placed(), "put down");
        check(helper, !helper.getBlockState(TO).getValue(BottlerBlock.ON_BELT), "no belt under it here: " + helper.getBlockState(TO));
        helper.succeed();
    }

    /** Taken up with a signal on it and set down away from any: the next one starts a brew, as the first on a new machine. */
    private static void signal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM, DrinkCafe.COFFEE_MACHINE.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        helper.setBlock(FROM.east(), Blocks.REDSTONE_BLOCK);
        check(helper, helper.getBlockState(FROM).getValue(CoffeeMachineBlock.TRIGGERED), "its signal is on");
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        check(helper, Carrying.put(level, helper.absolutePos(TO), Rotation.CLOCKWISE_180, carried, null).placed(), "put down");
        check(helper, !helper.getBlockState(TO).getValue(CoffeeMachineBlock.TRIGGERED), "no signal here");
        CoffeeMachineBlockEntity machine = helper.getBlockEntity(TO, CoffeeMachineBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        Tanks.set(machine.tanks().get(0).handler(), net.minecraft.world.level.material.Fluids.WATER, 1_000);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 2));
        helper.setBlock(TO.above(), Blocks.REDSTONE_BLOCK);
        check(helper, machine.brewing(), "the next signal brews: " + machine.status().getString());
        helper.succeed();
    }

    private static void twoHigh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Block block : List.<Block>of(DrinkMachines.FERMENTATION_TANK.get(), DrinkMachines.POT_STILL.get())) {
            helper.setBlock(FROM, block.defaultBlockState());
            helper.setBlock(FROM.above(), block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            for (BlockPos half : List.of(FROM, FROM.above())) {
                check(helper, !Carrying.check(level, helper.absolutePos(half), null).isOk() && Carrying.take(level, helper.absolutePos(half), null).isEmpty()
                        && !Carrying.couldCarry(helper.getBlockState(half)), block + " is not carried by its half at " + half);
                check(helper, helper.getBlockState(half).is(Tags.Blocks.RELOCATION_NOT_SUPPORTED), block + " is left alone by other mods' movers");
            }
            check(helper, helper.getBlockState(FROM).is(block) && helper.getBlockState(FROM.above()).is(block) && dropped(helper).isEmpty(), block + " left whole");
            helper.setBlock(FROM, Blocks.AIR);
            dropped(helper).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** Packed as an item it says what is in its tanks and how many stacks; a keg what it holds; an empty one nothing but its name. */
    private static void says(GameTestHelper helper) {
        helper.setBlock(FROM, DrinkMachines.OAK_CASK.get().defaultBlockState());
        check(helper, said(helper).size() == 1, "an empty cask gives its name alone: " + said(helper));
        OakCaskBlockEntity cask = helper.getBlockEntity(FROM, OakCaskBlockEntity.class);
        Tanks.set(cask.tanks().getFirst().handler(), DrinkLiquids.fluid(Liquid.WHISKY), 1_000);
        check(helper, said(helper).contains("nookcask.machine.tank"), "a full one what is in it: " + said(helper));
        helper.setBlock(FROM, DrinkMachines.CRUSHER_DESTEMMER.get().defaultBlockState());
        helper.getBlockEntity(FROM, DrinkMachineBlockEntity.class).setItem(0, new ItemStack(Items.WHEAT));
        check(helper, said(helper).contains("tooltip.nookworks.carried.stacks"), "a crusher its stacks: " + said(helper));
        helper.setBlock(FROM, DrinkBar.KEG.get().defaultBlockState());
        Tanks.set(helper.getBlockEntity(FROM, KegBlockEntity.class).tank(), DrinkLiquids.fluid(Liquid.BEER), 500);
        check(helper, said(helper).contains("nookworks.copper_tank.holds"), "a keg its beer: " + said(helper));
        helper.succeed();
    }

    /** The rope taken off by a press of the button that is held on: what is in the machine stays there till the next press, which takes it out. */
    private static void heldOn(GameTestHelper helper, Block block, int slot, Item item) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(FROM, block.defaultBlockState());
        helper.getBlockEntity(FROM, DrinkMachineBlockEntity.class).setItem(slot, new ItemStack(item, 5));
        BlockPos at = helper.absolutePos(FROM);
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        player.setShiftKeyDown(true);
        TiedLoadEntity load = TiedLoads.tie(level, at, player);
        check(helper, load != null && helper.getBlockState(FROM).isAir(), "tied up");
        load.interact(player, InteractionHand.MAIN_HAND, load.position());
        check(helper, helper.getBlockState(FROM).is(block), "the rope off");
        Runnable press = () -> player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        Runnable stays = () -> {
            press.run();
            check(helper, player.getMainHandItem().isEmpty() && helper.getBlockEntity(FROM, DrinkMachineBlockEntity.class).getItem(slot).getCount() == 5,
                    "held on, it takes nothing: " + player.getMainHandItem());
        };
        helper.startSequence().thenExecuteAfter(4, stays).thenExecuteAfter(4, stays).thenExecuteAfter(12, () -> {
            press.run();
            check(helper, player.getMainHandItem().is(item) && player.getMainHandItem().getCount() == 5, "a new press takes it out: " + player.getMainHandItem());
        }).thenSucceed();
    }

    /** What the block there says of itself carried, by the keys of its lines. */
    private static List<String> said(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CarriedBlock carried = Carrying.take(level, helper.absolutePos(FROM), null).orElseThrow();
        List<Component> lines = new ArrayList<>();
        carried.summary(level.registryAccess(), lines::add);
        check(helper, Carrying.put(level, helper.absolutePos(FROM), Rotation.NONE, carried, null).placed(), "put back");
        return lines.stream().map(line -> line.getContents() instanceof TranslatableContents words ? words.getKey() : line.getString()).toList();
    }

    private static List<ItemEntity> dropped(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(3, 3, 3))).inflate(4));
    }
}
