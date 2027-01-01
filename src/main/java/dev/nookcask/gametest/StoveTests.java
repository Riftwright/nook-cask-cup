package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkLayout;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.HeatUser;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.cooking.ElectricStoveBlock;
import dev.nookworks.cooking.ElectricStoveBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModCooking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Nookworks' Electric Stove under what works over heat (the user, 2026-12-29: it warmed Nookworks' own pots and nothing of ours,
 * while our recipe pages send a player to whatever heats an Iron Pot). The stove is hot, and uses power, only while what stands on
 * it has work: since its 1.19.0 Nookworks asks ours too.
 */
final class StoveTests {
    private static final BlockPos STOVE = new BlockPos(3, 1, 3);

    private StoveTests() {}

    static void register() {
        test("stove_every_machine_with_a_fire_drawn_answers_it", StoveTests::allAnswer);
        test("stove_is_wanted_only_for_work_there_is", StoveTests::wantedForWork);
        test("stove_is_hot_for_the_work_and_no_longer", StoveTests::hotForTheWork);
        test("stove_spares_the_kilns_own_fuel", StoveTests::kilnsFuel);
        test("stove_tea_leaves_are_not_told_it_is_cold", StoveTests::teaLeaves);
        test("stove_brews_in_a_world_that_runs", 400, StoveTests::running);
    }

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    private static void fill(BlockEntity machine, int tank, Fluid fluid, int amount) {
        Tanks.set(((DrinkMachineBlockEntity) machine).tanks().get(tank).handler(), fluid, amount);
    }

    private static int held(BlockEntity machine, int tank, Fluid fluid) {
        DrinkMachineBlockEntity.Tank t = ((DrinkMachineBlockEntity) machine).tanks().get(tank);
        return t.fluid() == fluid ? t.amount() : 0;
    }

    private static void put(BlockEntity machine, int slot, ItemStack stack) {
        ((DrinkMachineBlockEntity) machine).setItem(slot, stack);
    }

    private static boolean has(BlockEntity machine, int slot, ItemStack stack) {
        return ItemStack.matches(((DrinkMachineBlockEntity) machine).getItem(slot), stack);
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents says ? says.getKey() : line.getString();
    }

    /**
     * A job for heat: what it is put in, when it is done, the ticks it is given, and what leaves no room for what it makes (null
     * where that cannot be).
     */
    private record Job(String name, Supplier<? extends Block> block, Consumer<BlockEntity> load, Predicate<BlockEntity> done, int ticks,
            Consumer<BlockEntity> full) {}

    private static List<Job> jobs() {
        return List.of(
                new Job("two mashes", DrinkMachines.BREW_KETTLE, kettle -> {
                    fill(kettle, 0, Fluids.WATER, 500);
                    put(kettle, BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 2));
                }, kettle -> held(kettle, 1, fluid(Liquid.WORT)) == 500, 240,
                        kettle -> fill(kettle, 1, fluid(Liquid.WORT), BrewKettleBlockEntity.CAPACITY)),
                new Job("hops put in late", DrinkMachines.BREW_KETTLE, kettle -> {
                    fill(kettle, 1, fluid(Liquid.WORT), 250);
                    put(kettle, BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
                }, kettle -> held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 250, 200, null),
                new Job("both runs of a still", DrinkMachines.POT_STILL, still -> fill(still, 0, fluid(Liquid.WASH), 1_500),
                        still -> held(still, 1, fluid(Liquid.NEW_MAKE)) == 500 && still(still), 1_200, still -> {
                    fill(still, 1, fluid(Liquid.NEW_MAKE), PotStillBlockEntity.SPIRIT);
                    fill(still, 2, fluid(Liquid.LOW_WINES), PotStillBlockEntity.LOW_WINES);
                }),
                new Job("two malts", DrinkMachines.MALT_KILN, kiln -> {
                    fill(kiln, 0, Fluids.WATER, 1_000);
                    put(kiln, MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), 2));
                }, kiln -> has(kiln, MaltKilnBlockEntity.OUTPUT, new ItemStack(DrinkMachines.MALT.get(), 2)), 200,
                        kiln -> put(kiln, MaltKilnBlockEntity.OUTPUT, new ItemStack(DrinkMachines.MALT.get(), 64))),
                new Job("two cups of cocoa", DrinkCafe.COCOA_POT, pot -> {
                    fill(pot, 0, NeoForgeMod.MILK.get(), 2 * CupStand.CUP);
                    put(pot, CocoaPotBlockEntity.COCOA, new ItemStack(DrinkCafe.COCOA_POWDER.get(), 2));
                    put(pot, CocoaPotBlockEntity.SUGAR, new ItemStack(Items.SUGAR, 2));
                }, pot -> held(pot, 1, fluid(Liquid.HOT_COCOA)) == 2 * CupStand.CUP, 2 * CocoaPotBlockEntity.WHISK,
                        pot -> fill(pot, 1, fluid(Liquid.HOT_COCOA), CocoaPotBlockEntity.TANK)),
                new Job("two beans, the crank turning", DrinkCafe.COFFEE_ROASTER,
                        roaster -> put(roaster, CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 2)),
                        roaster -> has(roaster, CoffeeRoasterBlockEntity.OUTPUT, new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get(), 2)), 60,
                        roaster -> put(roaster, CoffeeRoasterBlockEntity.OUTPUT, new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get(), 64))),
                new Job("a pot of tea", DrinkBar.TEAPOT, pot -> {
                    ((TeapotBlockEntity) pot).setContents(new FluidStack(Fluids.WATER, 1_000));
                    ((TeapotBlockEntity) pot).steep(2);
                }, pot -> ((TeapotBlockEntity) pot).contents().is(fluid(Liquid.BLACK_TEA)), TeapotBlockEntity.STEEP, null));
    }

    private static boolean still(BlockEntity still) {
        return held(still, 0, fluid(Liquid.WASH)) == 0 && held(still, 2, fluid(Liquid.LOW_WINES)) == 0;
    }

    private static BlockEntity set(GameTestHelper helper, BlockPos at, Block block) {
        helper.setBlock(at, Blocks.AIR);
        helper.setBlock(at, block);
        return helper.getLevel().getBlockEntity(helper.absolutePos(at));
    }

    /** As the stove asks: with no side, no matter which. */
    private static boolean answers(GameTestHelper helper, BlockPos at) {
        BooleanSupplier wants = helper.getLevel().getCapability(HeatUser.WANTS_HEAT, helper.absolutePos(at), null);
        check(helper, wants != null, helper.getBlockState(at) + " has no answer for a stove");
        return wants.getAsBoolean();
    }

    /** A tick of what stands on the stove; a roaster is turned in it. */
    private static void tick(ServerLevel level, BlockEntity on) {
        if (on instanceof TeapotBlockEntity pot) {
            TeapotBlockEntity.serverTick(level, pot.getBlockPos(), pot);
        } else if (on instanceof DrinkMachineBlockEntity machine) {
            DrinkMachineBlockEntity.serverTick(level, machine.getBlockPos(), machine.getBlockState(), machine);
            if (machine instanceof Crankable crankable) {
                crankable.turn(level);
            }
        }
    }

    /** What draws a fire on its screen works over heat, and so answers a stove: all but the Samovar, which has only its own. */
    private static void allAnswer(GameTestHelper helper) {
        BlockPos at = STOVE.above();
        List<String> over = new ArrayList<>();
        for (var type : Stream.concat(DrinkMachines.entities().stream(), DrinkCafe.entities().stream()).toList()) {
            Block block = type.get().getValidBlocks().iterator().next();
            DrinkMachineBlockEntity machine = (DrinkMachineBlockEntity) set(helper, at, block);
            boolean heated = machine.layout().fire().there() && machine.layout() != DrinkLayout.SAMOVAR;
            boolean answer = helper.getLevel().getCapability(HeatUser.WANTS_HEAT, helper.absolutePos(at), null) != null;
            check(helper, heated == answer, block + (heated ? " works over heat and has no answer for a stove" : " wants no heat, and answers a stove"));
            if (answer) {
                over.add(block.toString());
            }
        }
        check(helper, over.size() == 5, "five machines over heat: " + over);
        set(helper, at, DrinkBar.TEAPOT.get());
        check(helper, !answers(helper, at), "and the Teapot: an empty one wants none");
        helper.succeed();
    }

    /** Empty it wants no heat; with its work in it, it does; with no room for what it makes, or held by a signal, it does not. */
    private static void wantedForWork(GameTestHelper helper) {
        BlockPos at = STOVE.above();
        for (Job job : jobs()) {
            BlockEntity machine = set(helper, at, job.block().get());
            check(helper, !answers(helper, at), job.name() + ": wanted with nothing in it");
            job.load().accept(machine);
            check(helper, answers(helper, at), job.name() + ": not wanted with all there");
            boolean held = machine instanceof DrinkMachineBlockEntity drinks && drinks.hasRedstoneMode();
            helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
            check(helper, answers(helper, at) == !held, job.name() + ": beside a signal" + (held ? ", which holds it, still wanted" : ", which holds nothing, not wanted"));
            helper.setBlock(at.east(), Blocks.AIR);
            check(helper, answers(helper, at), job.name() + ": the signal gone, not wanted");
            if (job.full() != null) {
                job.full().accept(machine);
                check(helper, !answers(helper, at), job.name() + ": wanted with no room for it");
            }
        }
        helper.succeed();
    }

    /**
     * On a stove with power, or on a hopper on it: dark and free with nothing to do; on for the work, once - for both runs of a
     * still -, whichever of the two ticks first; dark again when it is done, and paid for by the tick. Out of power it stays dark,
     * and a machine on it says it is cold.
     */
    private static void hotForTheWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cost = MachineTuning.energy(ElectricStoveBlockEntity.FE_PER_TICK);
        for (Job job : jobs()) {
            for (int way = 0; way < 4; way++) {
                boolean stoveFirst = way % 2 == 0, hopper = way >= 2;
                String what = job.name() + (hopper ? ", a hopper between" : "") + (stoveFirst ? "" : ", ticked before the stove");
                BlockPos at = hopper ? STOVE.above(2) : STOVE.above();
                helper.setBlock(STOVE.above(2), Blocks.AIR);
                helper.setBlock(STOVE.above(), Blocks.AIR);
                var stove = (ElectricStoveBlockEntity) set(helper, STOVE, ModCooking.ELECTRIC_STOVE.get());
                if (hopper) {
                    helper.setBlock(STOVE.above(), Blocks.HOPPER);
                }
                BlockEntity machine = set(helper, at, job.block().get());
                int[] seen = {0, 0, 0, 0}; // ticks it was lit, times it went on or off, lit now, FE used
                int[] power = {ElectricStoveBlockEntity.CAPACITY}; // (on a cable: both runs of a still take more than it holds)
                Consumer<Integer> run = ticks -> {
                    for (int i = 0; i < ticks; i++) {
                        stove.energy().set(power[0]);
                        if (!stoveFirst) {
                            tick(level, machine);
                        }
                        ElectricStoveBlockEntity.serverTick(level, stove.getBlockPos(), stove.getBlockState(), stove);
                        if (stoveFirst) {
                            tick(level, machine);
                        }
                        int lit = stove.getBlockState().getValue(ElectricStoveBlock.LIT) ? 1 : 0;
                        seen[0] += lit;
                        seen[1] += lit == seen[2] ? 0 : 1;
                        seen[2] = lit;
                        seen[3] += power[0] - (int) stove.energy().getAmountAsLong();
                    }
                };
                run.accept(20);
                check(helper, seen[0] == 0 && seen[3] == 0, what + ": on, or paid for, with nothing to do");
                job.load().accept(machine);
                power[0] = 0;
                run.accept(3);
                check(helper, seen[0] == 0 && stove.alertStatus() == MachineStatus.NO_POWER, what + ": wanted, and on without power, or not said to lack it");
                check(helper, !(machine instanceof DrinkMachineBlockEntity drinks) || MachineAlerts.statusOf(drinks) == MachineStatus.NO_FUEL
                        && key(drinks.said()).endsWith("no_heat"), what + ": on a dark stove it does not say it is cold");
                power[0] = ElectricStoveBlockEntity.CAPACITY;
                run.accept(3);
                check(helper, seen[2] == 1 && stove.alertStatus() == MachineStatus.RUNNING, what + ": dark with work on it");
                check(helper, !(machine instanceof DrinkMachineBlockEntity drinks) || !key(drinks.said()).endsWith("no_heat"), what + ": on a hot stove it says it is cold");
                run.accept(job.ticks() + 5);
                check(helper, job.done().test(machine), what + ": not done in " + job.ticks() + " ticks on the stove");
                check(helper, seen[2] == 0 && seen[1] == 2, what + ": on once and off once, not " + seen[1] + " times" + (seen[2] == 1 ? ", and it is on still" : ""));
                check(helper, seen[3] == seen[0] * cost && seen[0] <= job.ticks() + 2, what + ": lit " + seen[0] + " ticks, " + seen[3] + " FE used");
                run.accept(40);
                check(helper, seen[1] == 2, what + ": on again with its work done");
            }
        }
        helper.succeed();
    }

    /** The Malt Kiln lights none of its own fuel on a stove with power; the power gone it does, and spares it again when that is back. */
    private static void kilnsFuel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (boolean stoveFirst : new boolean[] {true, false}) {
            var stove = (ElectricStoveBlockEntity) set(helper, STOVE, ModCooking.ELECTRIC_STOVE.get());
            stove.energy().set(ElectricStoveBlockEntity.CAPACITY);
            var kiln = (MaltKilnBlockEntity) set(helper, STOVE.above(), DrinkMachines.MALT_KILN.get());
            Consumer<Integer> run = ticks -> {
                for (int i = 0; i < ticks; i++) {
                    for (boolean first : new boolean[] {true, false}) {
                        if (first == stoveFirst) {
                            ElectricStoveBlockEntity.serverTick(level, stove.getBlockPos(), stove.getBlockState(), stove);
                        } else {
                            tick(level, kiln);
                        }
                    }
                }
            };
            fill(kiln, 0, Fluids.WATER, MaltKilnBlockEntity.WATER);
            put(kiln, MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), 20));
            put(kiln, MaltKilnBlockEntity.FUEL, new ItemStack(Items.STICK, 8)); // 100 ticks each, as long as a malt takes
            run.accept(202);
            int malt = kiln.getItem(MaltKilnBlockEntity.OUTPUT).getCount(), left = kiln.getItem(MaltKilnBlockEntity.FUEL).getCount();
            check(helper, malt == 2 && left == 8, "on the stove, none of its fuel: " + malt + " malt, " + left + " of 8 sticks left");
            stove.energy().set(0);
            run.accept(100);
            check(helper, kiln.getItem(MaltKilnBlockEntity.OUTPUT).getCount() == 3 && kiln.getItem(MaltKilnBlockEntity.FUEL).getCount() == 7,
                    "out of power, on with a stick of its own: " + kiln.getItem(MaltKilnBlockEntity.OUTPUT) + ", " + kiln.getItem(MaltKilnBlockEntity.FUEL));
            stove.energy().set(ElectricStoveBlockEntity.CAPACITY);
            run.accept(300);
            check(helper, kiln.getItem(MaltKilnBlockEntity.OUTPUT).getCount() == 6 && kiln.getItem(MaltKilnBlockEntity.FUEL).getCount() >= 6,
                    "and back on the stove: " + kiln.getItem(MaltKilnBlockEntity.OUTPUT) + ", " + kiln.getItem(MaltKilnBlockEntity.FUEL));
        }
        helper.succeed();
    }

    /** Leaves put in a Teapot on a stove with power: it is still dark at that click, and nothing is said; without power it is cold, and says so. */
    private static void teaLeaves(GameTestHelper helper) {
        var said = new ArrayList<Component>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        for (int power : new int[] {ElectricStoveBlockEntity.CAPACITY, 0}) {
            var stove = (ElectricStoveBlockEntity) set(helper, STOVE, ModCooking.ELECTRIC_STOVE.get());
            stove.energy().set(power);
            // set down on it by hand, sneaking, as on any block
            helper.setBlock(STOVE.above(), Blocks.AIR);
            BlockPos abs = helper.absolutePos(STOVE);
            ItemStack teapot = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, teapot);
            player.gameMode.useItemOn(player, helper.getLevel(), teapot, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5), Direction.UP, abs, false));
            player.setShiftKeyDown(false);
            check(helper, helper.getLevel().getBlockEntity(abs.above()) instanceof TeapotBlockEntity, "a Teapot stands on the stove: " + said);
            var pot = (TeapotBlockEntity) helper.getLevel().getBlockEntity(abs.above());
            pot.setContents(new FluidStack(Fluids.WATER, 1_000));
            said.clear();
            ItemStack leaves = new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, leaves);
            player.gameMode.useItemOn(player, helper.getLevel(), leaves, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1.25, abs.getZ() + 0.25), Direction.NORTH, abs.above(), false));
            check(helper, pot.leaves() == 2, "the leaves went in: " + pot.leaves());
            check(helper, power > 0 ? said.isEmpty() : said.size() == 1 && key(said.getFirst()).equals("nookcask.machine.no_heat"),
                    (power > 0 ? "a stove with power is no cold one: " : "without power it is cold: ") + said);
        }
        helper.succeed();
    }

    /** As a world runs it, nobody ticking anything by hand: a kettle on a stove brews, and the stove goes dark after it. */
    private static void running(GameTestHelper helper) {
        var stove = (ElectricStoveBlockEntity) set(helper, STOVE, ModCooking.ELECTRIC_STOVE.get());
        stove.energy().set(ElectricStoveBlockEntity.CAPACITY);
        Job job = jobs().getFirst();
        BlockEntity kettle = set(helper, STOVE.above(), job.block().get());
        job.load().accept(kettle);
        helper.runAfterDelay(job.ticks() + 40, () -> {
            check(helper, job.done().test(kettle), "brewed on the stove: " + held(kettle, 1, fluid(Liquid.WORT)));
            check(helper, !helper.getBlockState(STOVE).getValue(ElectricStoveBlock.LIT) && stove.energy().getAmountAsLong() < ElectricStoveBlockEntity.CAPACITY,
                    "dark again, and paid for: " + stove.energy().getAmountAsLong());
            helper.succeed();
        });
    }
}
