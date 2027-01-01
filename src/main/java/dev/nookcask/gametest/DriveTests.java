package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.List;

import dev.nookcask.bottling.BottlerBlock;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.shaft.ShaftBlock;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.fluid.PipePorts;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The machines turned by Nookworks' Motor and Nook Technology's Shaft, piped by Nookworks' copper pipes, and the Bottler
 * on a Tec belt (the user, 2026-12-09: 「モーターや歯車、tecのシャフトとかで回るように…つなぎ目が自然に見えるように」,
 * 「注ぐ系の機械は、タンクやパイプと繋がって、コンベアから流れてきた瓶に自動で詰めていく」, 「パイプも綺麗に繋がるように」).
 * A drive meets a machine only where what turns in it is: the press's upright screw from above, the crusher's rollers
 * at their shaft's ends; its axle is drawn there.
 */
final class DriveTests {
    /** An item's feet on a flat belt one block up the test's floor, a little over it. */
    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;

    private DriveTests() {}

    static void register() {
        test("drive_the_press_is_met_from_above_only", 200, DriveTests::pressFromAbove);
        test("drive_rollers_are_met_at_their_shafts_ends", 200, DriveTests::rollersAtTheirEnds);
        test("drive_a_tec_shaft_line_turns_the_crusher", 200, DriveTests::shaftLine);
        test("drive_a_motor_at_its_side_rolls_the_tea", 400, DriveTests::teaRoller);
        test("drive_pipes_show_ports_where_they_join", DriveTests::ports);
        test("drive_the_bottler_fills_bottles_riding_a_belt", 800, DriveTests::bottlerOnBelt);
        test("drive_empty_bottles_wait_before_the_bottler", 900, DriveTests::bottlesWait);
        test("drive_a_bottler_yet_to_have_a_drink_holds_its_bottles", 900, DriveTests::firstBottles);
        test("drive_bottles_and_closures_for_two_bottlers_ride_one_belt", 1_200, DriveTests::twoBottlers);
        test("drive_a_bottler_gives_back_closures_not_for_its_first_drink", 400, DriveTests::wrongClosures);
        test("drive_a_loading_arm_feeds_a_bottler", 900, DriveTests::loadingArm);
        test("drive_a_standing_belt_keeps_its_bottles", 700, DriveTests::standingBelt);
        test("drive_a_bottler_under_a_signal_keeps_its_bottles_off_the_belt", 400, DriveTests::bottlerHeld);
    }

    /** A Motor at {@code pos} with its shaft into {@code facing}, charged full. */
    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    private static <T> T machine(GameTestHelper helper, BlockPos at, Block block, Class<T> type) {
        helper.setBlock(at, block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        return type.cast(helper.getLevel().getBlockEntity(helper.absolutePos(at)));
    }

    /** {@code pos}'s block as set down among what is round it now (its shape worked out from its neighbours). */
    private static void settle(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(helper.absolutePos(pos), Block.updateFromNeighbourShapes(helper.getBlockState(pos), helper.getLevel(),
                helper.absolutePos(pos)), Block.UPDATE_ALL);
    }

    private static Drive drive(GameTestHelper helper, BlockPos at) {
        return helper.getBlockState(at).getValue(Drive.PROPERTY);
    }

    /**
     * The Basket Press's screw stands upright: a Motor at its side turns nothing and draws no axle there; one over it,
     * its shaft down onto the ratchet's head, presses the skins.
     */
    private static void pressFromAbove(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        BasketPressBlockEntity press = machine(helper, at, DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get(), 4));
        motor(helper, at.west(), Direction.EAST);
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, drive(helper, at) == Drive.NONE && !press.drivenFrom(Direction.WEST),
                    "a motor at its side meets nothing: " + drive(helper, at));
            check(helper, press.tanks().get(0).amount() == 0, "and presses nothing: " + press.tanks().get(0).amount());
            helper.setBlock(at.west(), Blocks.AIR);
            motor(helper, at.above(), Direction.DOWN);
        }).thenWaitUntil(() -> check(helper, press.tanks().get(0).amount() > 0, "a motor over it presses: " + press.tanks().get(0).amount()))
                .thenExecute(() -> check(helper, drive(helper, at) == Drive.UP && press.drivenFrom(Direction.UP),
                        "its axle drawn coming down from above: " + drive(helper, at)))
                .thenSucceed();
    }

    /** A Motor at the Tea Roller's front meets nothing; one at the end of its shaft rolls the leaves on it. */
    private static void teaRoller(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        TeaRollerBlockEntity roller = machine(helper, at, DrinkCafe.TEA_ROLLER.get(), TeaRollerBlockEntity.class);
        roller.setItem(TeaRollerBlockEntity.INPUT, new ItemStack(DrinkCafe.WITHERED_TEA_LEAVES.get()));
        motor(helper, at.north(), Direction.SOUTH);
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, drive(helper, at) == Drive.NONE && roller.done() == 0, "a motor at its front meets nothing: " + drive(helper, at));
            helper.setBlock(at.north(), Blocks.AIR);
            motor(helper, at.west(), Direction.EAST);
        }).thenWaitUntil(() -> check(helper, roller.getItem(TeaRollerBlockEntity.OUTPUT).is(DrinkCafe.ROLLED_TEA_LEAVES.get()),
                "one at its side rolls the leaf: " + roller.done())).thenSucceed();
    }

    /**
     * The Crusher-Destemmer's rollers turn on a shaft across it: a Motor at its front meets nothing, one at its east side
     * (its handle's side) turns them and the grapes go to must; the west side is the shaft's other end.
     */
    private static void rollersAtTheirEnds(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        CrusherDestemmerBlockEntity crusher = machine(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get(), CrusherDestemmerBlockEntity.class);
        crusher.setItem(CrusherDestemmerBlockEntity.INPUT, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 4));
        motor(helper, at.north(), Direction.SOUTH);
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, drive(helper, at) == Drive.NONE && crusher.tanks().get(0).amount() == 0,
                    "a motor at its front meets nothing and crushes nothing: " + drive(helper, at));
            check(helper, crusher.drivenFrom(Direction.EAST) && crusher.drivenFrom(Direction.WEST) && !crusher.drivenFrom(Direction.SOUTH),
                    "its rollers' shaft runs east to west");
            motor(helper, at.east(), Direction.WEST);
        }).thenWaitUntil(() -> check(helper, crusher.tanks().get(0).amount() > 0, "a motor at its east side crushes: "
                + crusher.tanks().get(0).amount()))
                .thenExecute(() -> check(helper, drive(helper, at) == Drive.EAST, "its axle drawn out to the motor: " + drive(helper, at)))
                .thenSucceed();
    }

    /**
     * A line of Nook Technology's Shafts from a Motor, ending end-on against the crusher's west side, turns its rollers
     * as the Motor itself would, and the crusher draws its axle out to the line.
     */
    private static void shaftLine(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 2);
        CrusherDestemmerBlockEntity crusher = machine(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get(), CrusherDestemmerBlockEntity.class);
        crusher.setItem(CrusherDestemmerBlockEntity.INPUT, new ItemStack(DrinkCrops.MERLOT.grapes().get(), 4));
        for (int x = 2; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        }
        motor(helper, new BlockPos(1, 1, 2), Direction.EAST);
        settle(helper, at);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, crusher.tanks().get(0).amount() > 0, "the shaft line crushes: " + crusher.tanks().get(0).amount()))
                .thenExecute(() -> check(helper, drive(helper, at) == Drive.WEST, "its axle drawn to the line: " + drive(helper, at)))
                .thenSucceed();
    }

    /**
     * A copper pipe joined to a machine shows its port on that side, and loses it when the pipe goes; and so on every side
     * of every machine a pipe joins, a tall one's upper half and the Keg with them (what is drawn there:
     * tools/models/check_ports.py).
     */
    private static void ports(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        machine(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get(), CrusherDestemmerBlockEntity.class);
        BlockPos pipe = at.east();
        helper.setBlock(pipe, ModBlocks.COPPER_PIPE.get());
        settle(helper, pipe);
        check(helper, helper.getBlockState(at).getValue(PipePorts.PORTS.get(Direction.EAST)),
                "a pipe joined at its east side shows a port there: " + helper.getBlockState(at));
        check(helper, !helper.getBlockState(at).getValue(PipePorts.PORTS.get(Direction.WEST)), "and none where no pipe is");
        helper.setBlock(pipe, Blocks.AIR);
        check(helper, !helper.getBlockState(at).getValue(PipePorts.PORTS.get(Direction.EAST)), "the pipe gone, the port goes");
        helper.setBlock(at, Blocks.AIR);

        BlockPos mid = new BlockPos(3, 2, 3);
        int joined = 0;
        java.util.Set<String> flush = new java.util.TreeSet<>(); // where the machine itself reaches the pipe's end
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof DrinkMachineBlock || block == DrinkBar.KEG.get())) {
                continue;
            }
            helper.setBlock(mid, block.defaultBlockState());
            boolean tall = block instanceof TallMachineBlock;
            if (tall) {
                block.setPlacedBy(helper.getLevel(), helper.absolutePos(mid), helper.getBlockState(mid), null, ItemStack.EMPTY);
            }
            for (int y = 0; y < (tall ? 2 : 1); y++) {
                for (Direction side : Direction.values()) {
                    BlockPos half = mid.above(y);
                    BlockPos next = half.relative(side);
                    if (tall && side == (y == 0 ? Direction.UP : Direction.DOWN)) {
                        continue;
                    }
                    helper.setBlock(next, ModBlocks.COPPER_PIPE.get());
                    settle(helper, next);
                    if (helper.getBlockState(next).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()))) {
                        joined++;
                        BlockState seen = helper.getBlockState(half);
                        if (!seen.hasProperty(PipePorts.PORTS.get(side))) {
                            flush.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + " " + side);
                        } else {
                            check(helper, seen.getValue(PipePorts.PORTS.get(side)), "a pipe joins it at the " + side + " and it shows a port there: " + seen);
                        }
                    }
                    helper.setBlock(next, Blocks.AIR);
                }
            }
            helper.setBlock(mid, Blocks.AIR);
        }
        check(helper, flush.equals(java.util.Set.of("bottler up", "brew_kettle up", "malt_kiln down", "charcoal_filter down", "pot_still down",
                "samovar down", "coffee_machine down", "cocoa_pot down")), "sides with no port: only those flush with the block's face: " + flush);
        check(helper, joined == 11 * 6 + 2 * 10, "all sides of the eleven machines of one block and the two tall ones: " + joined);
        helper.succeed();
    }

    /** What the Bottler holds and what lies about, for a failure's message. */
    private static String seen(GameTestHelper helper, BottlerBlockEntity bottler) {
        StringBuilder out = new StringBuilder(" | holds");
        for (int i = 0; i < bottler.getContainerSize(); i++) {
            out.append(' ').append(bottler.getItem(i));
        }
        out.append(", ").append(bottler.tanks().get(0).amount()).append(" mB | lying");
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds())) {
            Vec3 at = helper.relativeVec(item.position());
            out.append(String.format(" %s@(%.2f %.2f %.2f)", item.getItem(), at.x, at.y, at.z));
        }
        return out.toString();
    }

    /**
     * A Bottler standing over a run of belts, wine in it and corks, a Motor on its gearbox: the three empty wine bottles
     * riding the belt are taken off under its valve, filled, corked and set back on the belt, and ride on into the chest
     * at the run's end; an apple riding with them passes under it as it was.
     */
    private static void bottlerOnBelt(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        check(helper, helper.getBlockState(at).getValue(BottlerBlock.ON_BELT), "it stands over the belt: " + helper.getBlockState(at));
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 3 * 750);
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 3));
        motor(helper, at.east(), Direction.WEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 start = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
        helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z,
                new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 3), 0, 0, 0));
        helper.startSequence().thenExecuteAfter(10, () -> {
            Vec3 apple = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
            helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), apple.x, apple.y, apple.z, new ItemStack(Items.APPLE), 0, 0, 0));
        }).thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 3,
                "three bottles of red wine ride into the chest: " + chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) + seen(helper, bottler)))
                .thenExecute(() -> {
                    check(helper, chest.countItem(Items.APPLE) == 1, "the apple passes under it");
                    check(helper, chest.countItem(DrinkBottling.EMPTY_WINE_BOTTLE.get()) == 0, "no bottle rides past it empty");
                    check(helper, bottler.tanks().get(0).amount() == 0 && bottler.getItem(BottlerBlockEntity.CLOSURES).isEmpty(),
                            "its wine and corks spent");
                })
                .thenSucceed();
    }

    /**
     * A line set going from its harvest: its empties come along the belt long before its Bottler has had any wine, and wait
     * before it for the first; a beer bottle, which its corks do not shut, rides on.
     */
    private static void firstBottles(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        check(helper, bottler.holdsBack(new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get())) && !bottler.holdsBack(new ItemStack(Items.APPLE)),
                "with neither drink nor corks it holds any bottle back, and nothing else");
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 8));
        motor(helper, at.east(), Direction.WEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 start = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
        for (ItemStack bottle : List.of(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 3), new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()))) {
            helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z, bottle, 0, 0, 0));
        }
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.EMPTY_BEER_BOTTLE.get()) == 1, "the beer bottle rides on" + seen(helper, bottler)))
                .thenExecuteAfter(120, () -> {
                    check(helper, chest.countItem(DrinkBottling.EMPTY_WINE_BOTTLE.get()) == 0, "no wine bottle rides by empty" + seen(helper, bottler));
                    // its time up while it waits: not five minutes more and in the end no more, but its age set back
                    ItemEntity waiting = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(2, 1, 2)))).getFirst();
                    net.neoforged.neoforge.event.EventHooks.onItemExpire(waiting);
                    check(helper, waiting.getAge() == -6_000, "a bottle that waits does not despawn: " + waiting.getAge());
                    ItemEntity apple = new ItemEntity(helper.getLevel(), waiting.getX(), waiting.getY(), waiting.getZ(), new ItemStack(Items.APPLE));
                    net.neoforged.neoforge.event.EventHooks.onItemExpire(apple);
                    check(helper, apple.getAge() == 0, "what does not wait for it ages as ever");
                    Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 2_250);
                })
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 3, "the first wine come, all three are filled" + seen(helper, bottler)))
                .thenSucceed();
    }

    /**
     * One belt under two Bottlers, dry as yet: caps and corks, beer bottles and wine bottles come along it all together.
     * Then the wine comes, and later the beer: each fills its own, and nothing is in the chest at the end unfilled.
     */
    private static void twoBottlers(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 0; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(0, 1, 1), Direction.SOUTH);
        BottlerBlockEntity[] bottlers = new BottlerBlockEntity[2];
        for (int i = 0; i < 2; i++) { // the beer's first along the belt
            BlockPos at = new BlockPos(1 + 2 * i, 2, 2);
            bottlers[i] = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
            settle(helper, at);
            motor(helper, at.east(), Direction.WEST);
        }
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 start = helper.absoluteVec(new Vec3(0.5, ON_BELT, 2.5));
        List<ItemStack> load = List.of(new ItemStack(DrinkBottling.CROWN_CAP.get(), 2), new ItemStack(DrinkBottling.CORK.get(), 2),
                new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get(), 2), new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 2));
        for (int i = 0; i < load.size(); i++) {
            ItemStack stack = load.get(i);
            helper.runAfterDelay(1 + 20 * i, () -> helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z, stack, 0, 0, 0)));
        }
        java.util.function.Supplier<String> all = () -> seen(helper, bottlers[0]) + " / " + seen(helper, bottlers[1]);
        helper.startSequence().thenExecuteAfter(200, () -> {
            check(helper, bottlers[0].getItem(BottlerBlockEntity.CLOSURES).is(DrinkBottling.CROWN_CAP.get())
                    && bottlers[1].getItem(BottlerBlockEntity.CLOSURES).is(DrinkBottling.CORK.get()) && chest.isEmpty(),
                    "the caps in one, the corks in the other, the bottles waiting before each" + all.get());
            Tanks.set(bottlers[1].tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_500);
        }).thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 2, "the wine is bottled, the beer still to come" + all.get()))
                .thenExecute(() -> Tanks.set(bottlers[0].tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.BEER), 500))
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_BEER.get()) == 2, "then the beer" + all.get()))
                .thenExecute(() -> check(helper, chest.countItem(DrinkBottling.EMPTY_BEER_BOTTLE.get()) + chest.countItem(DrinkBottling.EMPTY_WINE_BOTTLE.get()) == 0,
                        "and no empty rode by"))
                .thenSucceed();
    }

    /**
     * Dry as yet, a Bottler takes the closures that come first, crown caps; when its first drink is wine they go on down
     * the belt, and the corks behind them can come in: it is not left shut up with caps it has no use for.
     */
    private static void wrongClosures(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 start = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
        java.util.function.Consumer<ItemStack> send = stack -> helper.getLevel()
                .addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z, stack, 0, 0, 0));
        send.accept(new ItemStack(DrinkBottling.CROWN_CAP.get(), 2));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, bottler.getItem(BottlerBlockEntity.CLOSURES).is(DrinkBottling.CROWN_CAP.get()), "it takes the caps" + seen(helper, bottler)))
                .thenExecute(() -> Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_500))
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.CROWN_CAP.get()) == 2, "the caps go on down the belt" + seen(helper, bottler)))
                .thenExecute(() -> send.accept(new ItemStack(DrinkBottling.CORK.get(), 2)))
                .thenWaitUntil(() -> check(helper, bottler.getItem(BottlerBlockEntity.CLOSURES).is(DrinkBottling.CORK.get()), "and the corks come in" + seen(helper, bottler)))
                .thenSucceed();
    }

    /**
     * A Loading Arm on a Bottler picks its corks and bottles off the belt: it asks a machine for power for each swing, and
     * a Bottler has none and never will (held back for an arm that waited for power, nothing went by it any more).
     */
    private static void loadingArm(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        motor(helper, at.east(), Direction.WEST);
        helper.setBlock(at.above(), TecBlocks.LOADING_ARM.get());
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_500);
        Vec3 start = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
        for (ItemStack stack : List.of(new ItemStack(DrinkBottling.CORK.get(), 2), new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 2), new ItemStack(Items.APPLE))) {
            helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z, stack, 0, 0, 0));
        }
        helper.succeedWhen(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 2 && chest.countItem(Items.APPLE) == 1,
                "both bottles filled, the apple gone by" + seen(helper, bottler)));
    }

    /** A belt with no drive, an empty bottle at its end before a Bottler ready for it: it lies there until the belt runs. */
    private static void standingBelt(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 750);
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get()));
        motor(helper, at.east(), Direction.WEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 end = helper.absoluteVec(new Vec3(2.85, ON_BELT, 2.5));
        ItemEntity bottle = new ItemEntity(helper.getLevel(), end.x, end.y, end.z, new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()), 0, 0, 0);
        helper.getLevel().addFreshEntity(bottle);
        helper.startSequence().thenExecuteAfter(60, () -> {
            check(helper, bottle.isAlive() && bottler.getItem(BottlerBlockEntity.BOTTLES).isEmpty() && bottler.tanks().get(0).amount() == 750,
                    "a belt that stands keeps what lies on it" + seen(helper, bottler));
            motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        }).thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 1, "once it runs, the bottle is filled" + seen(helper, bottler)))
                .thenSucceed();
    }

    /**
     * Wine for one bottle only, three empty ones on the belt: the two it cannot fill yet wait before it instead of riding
     * by - while it fills the first, and once it has run dry - and are filled when more wine comes; a beer bottle, not for
     * its drink, rides on under it (the user, 2026-12-20).
     */
    private static void bottlesWait(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 750);
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 8));
        motor(helper, at.east(), Direction.WEST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        Vec3 start = helper.absoluteVec(new Vec3(1.5, ON_BELT, 2.5));
        for (ItemStack bottle : List.of(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 3), new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()))) {
            helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), start.x, start.y, start.z, bottle, 0, 0, 0));
        }
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 1
                        && chest.countItem(DrinkBottling.EMPTY_BEER_BOTTLE.get()) == 1, "one filled, the beer bottle gone by" + seen(helper, bottler)))
                .thenExecuteAfter(120, () -> {
                    check(helper, chest.countItem(DrinkBottling.EMPTY_WINE_BOTTLE.get()) == 0, "no wine bottle rides by empty");
                    int waiting = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(2, 1, 2))),
                            item -> item.getItem().is(DrinkBottling.EMPTY_WINE_BOTTLE.get())).stream().mapToInt(item -> item.getItem().getCount()).sum();
                    check(helper, waiting == 2, "the other two wait on the belt before it: " + waiting);
                    Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_500);
                })
                .thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 3, "with more wine, all three are filled" + seen(helper, bottler)))
                .thenSucceed();
    }

    /**
     * A running belt with a chest at its end, a Bottler over it with a bottle of red wine done, and a signal on the Bottler:
     * the bottle waits in it, as what a machine stopped by redstone has made does (Nookworks' MachineBlockEntity.holdsOutput).
     */
    private static void bottlerHeld(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        }
        for (int x = 1; x <= 5; x++) {
            settle(helper, new BlockPos(x, 1, 2));
        }
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        BlockPos at = new BlockPos(3, 2, 2);
        BottlerBlockEntity bottler = machine(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        settle(helper, at);
        check(helper, helper.getBlockState(at).getValue(BottlerBlock.ON_BELT), "it stands over the belt: " + helper.getBlockState(at));
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(6, 1, 2), ChestBlockEntity.class);
        helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK); // its mode is the default one: stop with a signal
        bottler.setItem(BottlerBlockEntity.OUTPUT, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()));
        helper.startSequence().thenExecuteAfter(40, () -> {
            check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).is(DrinkBottling.BOTTLED_RED_WINE.get()),
                    "stopped by a signal, it sets nothing on the belt" + seen(helper, bottler));
            helper.setBlock(at.above(), Blocks.AIR);
        }).thenWaitUntil(() -> check(helper, chest.countItem(DrinkBottling.BOTTLED_RED_WINE.get()) == 1,
                "the signal gone, it rides into the chest" + seen(helper, bottler))).thenSucceed();
    }
}
