package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookcask.registry.DrinkMilk;
import dev.nookworks.fluid.Bottles;
import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The machines in a line, left to run on their own (the Tec session's review, 2026-12-08): a byproduct comes only from
 * what gives one and none is lost; a fermenter works its whole charge; another liquid or item starts a batch over; a
 * kettle out of hops waits; a cask, an espresso machine and a filter keep their work in their item; the Bottler changes
 * drink without a hand; a tap draws a tank's drink, not its input; pipes carry milk; each machine says its state in
 * Nookworks' words; nothing is pushed back up the line that feeds it, a tank piped only above says where its way out is, and the café's machines push nothing out.
 */
final class LineTests {
    private LineTests() {}

    static void register() {
        test("lines_pomace_only_from_red_must_and_none_lost", LineTests::pomace);
        test("lines_tank_ferments_its_whole_charge", LineTests::wholeCharge);
        test("lines_another_input_starts_the_batch_over", LineTests::startsOver);
        test("lines_kettle_out_of_hops_waits", LineTests::hops);
        test("lines_cask_keeps_its_whisky_and_age", LineTests::cask);
        test("lines_espresso_and_filter_keep_their_work", LineTests::keptWork);
        test("lines_bottler_changes_drink_by_itself", LineTests::bottler);
        test("lines_tap_draws_the_tanks_drink", LineTests::tap);
        test("lines_pipes_and_tanks_carry_milk", LineTests::milk);
        test("lines_milk_is_bottled_poured_and_drunk_from_a_cup", LineTests::milkServed);
        test("lines_milk_has_a_cauldron_and_a_dispenser_pours_it", LineTests::milkCauldron);
        test("lines_copper_pipe_moves_wine_between_tanks", LineTests::pipedWine);
        test("lines_state_in_nookworks_words", LineTests::state);
        test("lines_nothing_pushed_back_up_the_feed", LineTests::feed);
        test("lines_a_feed_into_the_upper_half_leaves_the_lower_pushing", LineTests::feedAbove);
        test("lines_tank_piped_only_above_says_where_its_way_out_is", LineTests::wayOut);
        test("lines_a_pipe_set_to_pull_draws_from_the_upper_half", LineTests::pulledAbove);
        test("lines_cafe_machines_push_nothing", LineTests::cafePush);
        test("lines_low_wines_are_piped_to_another_still_alone", 200, LineTests::lowWines);
        test("lines_low_wines_run_off_into_no_tank", 200, LineTests::lowWinesStay);
        test("lines_wort_stays_until_its_late_hops_are_boiled_in", 260, LineTests::lateHops);
        test("lines_skins_counted_and_half_a_batch_move_with_their_must", LineTests::countedSkins);
        test("lines_every_machine_keeps_each_liquid_in_its_tank", LineTests::keptTanks);
        test("lines_spare_hops_taken_out_cost_nothing", LineTests::spareHops);
        test("lines_work_under_way_is_marked_for_saving", LineTests::workIsSaved);
        test("lines_a_feed_turns_with_its_structure", LineTests::feedTurned);
    }

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    private static <T extends DrinkMachineBlockEntity> T place(GameTestHelper helper, BlockPos at, Block block, Class<T> type) {
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(at, state);
        if (block instanceof TallMachineBlock) {
            helper.setBlock(at.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        }
        return type.cast(helper.getLevel().getBlockEntity(helper.absolutePos(at)));
    }

    /** Ticks the machine's work {@code n} times within this tick (what is pushed out goes by the clock: see the real-tick tests). */
    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int n) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < n; i++) {
            DrinkMachineBlockEntity.serverTick(level, machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    private static void fill(DrinkMachineBlockEntity machine, int tank, Fluid fluid, int amount) {
        Tanks.set(machine.tanks().get(tank).handler(), fluid, amount);
    }

    private static int held(DrinkMachineBlockEntity machine, int tank, Fluid fluid) {
        DrinkMachineBlockEntity.Tank t = machine.tanks().get(tank);
        return t.fluid() == fluid ? t.amount() : 0;
    }

    private static MachineStatus kind(DrinkMachineBlockEntity machine) {
        return MachineAlerts.statusOf(machine);
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : line.getString();
    }

    /** Wort's and wash's batches pay out no skins; red must's do, one per bucket, and a full slot waits rather than lose them. */
    private static void pomace(GameTestHelper helper) {
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(tank, 0, fluid(Liquid.WORT), 4_000);
        run(helper, tank, 1_600);
        check(helper, held(tank, 1, fluid(Liquid.WASH)) == 4_000, "four buckets of wort into wash: " + tank.tanks().get(1).amount());
        check(helper, tank.getItem(FermentationTankBlockEntity.POMACE).isEmpty(), "wort leaves no skins");
        fill(tank, 1, fluid(Liquid.WASH), 0);
        fill(tank, 0, fluid(Liquid.RED_MUST), 250);
        run(helper, tank, 600);
        check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 250 && tank.getItem(FermentationTankBlockEntity.POMACE).isEmpty(),
                "a quarter bucket of must after the wort: wine, and no skins yet (the wort before it counted for none)");
        fill(tank, 0, fluid(Liquid.RED_MUST), 750);
        run(helper, tank, 960);
        check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 1_000 && tank.getItem(FermentationTankBlockEntity.POMACE).getCount() == 1,
                "a bucket of must in all: one lot of skins: " + tank.getItem(FermentationTankBlockEntity.POMACE));
        // the skins' slot all but full: a full tank's four lots do not fit, so it waits, and loses none
        fill(tank, 1, fluid(Liquid.RED_WINE), 0);
        tank.setItem(FermentationTankBlockEntity.POMACE, new ItemStack(DrinkMachines.FERMENTED_POMACE.get(), 62));
        fill(tank, 0, fluid(Liquid.RED_MUST), 4_000);
        run(helper, tank, 3_000);
        check(helper, tank.tanks().get(1).amount() == 0 && tank.getItem(FermentationTankBlockEntity.POMACE).getCount() == 62,
                "no room for its skins: it waits");
        check(helper, kind(tank) == MachineStatus.OUTPUT_BLOCKED && key(tank.said()).equals("nookcask.machine.output_full"),
                "and says so: " + kind(tank) + " / " + key(tank.said()));
        tank.setItem(FermentationTankBlockEntity.POMACE, ItemStack.EMPTY);
        run(helper, tank, 2_400);
        check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 4_000 && tank.getItem(FermentationTankBlockEntity.POMACE).getCount() == 4,
                "the skins taken out, the tank ferments and leaves all four lots");
        helper.succeed();
    }

    /** A quarter bucket in a recipe's time, a full tank in four times that; the out-tank's room bounds the charge. */
    private static void wholeCharge(GameTestHelper helper) {
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(tank, 0, fluid(Liquid.GRAPE_JUICE), 4_000);
        run(helper, tank, 2_399);
        check(helper, tank.tanks().get(1).amount() == 0, "a full tank is not done in less than four batches' time");
        run(helper, tank, 1);
        check(helper, held(tank, 1, fluid(Liquid.WHITE_WINE)) == 4_000 && tank.tanks().get(0).amount() == 0,
                "a full tank of juice ferments at once into four buckets of white wine");
        FermentationTankBlockEntity small = place(helper, new BlockPos(6, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(small, 0, fluid(Liquid.GRAPE_JUICE), 250);
        run(helper, small, 600);
        check(helper, held(small, 1, fluid(Liquid.WHITE_WINE)) == 250, "a quarter bucket in one batch's time");
        // its out-tank nearly full: the charge is what fits
        fill(small, 1, fluid(Liquid.WHITE_WINE), 3_500);
        fill(small, 0, fluid(Liquid.GRAPE_JUICE), 4_000);
        run(helper, small, 3_000);
        check(helper, held(small, 1, fluid(Liquid.WHITE_WINE)) == 4_000 && held(small, 0, fluid(Liquid.GRAPE_JUICE)) == 3_500,
                "with room for half a bucket, half a bucket is fermented: " + small.tanks().get(1).amount());
        check(helper, kind(small) == MachineStatus.TANK_FULL, "then its tank is full: " + kind(small));
        helper.succeed();
    }

    /** Half a batch of one thing does not finish another put in its place. */
    private static void startsOver(GameTestHelper helper) {
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(tank, 0, fluid(Liquid.HOPPED_WORT), 250);
        run(helper, tank, 450);
        fill(tank, 0, fluid(Liquid.GRAPE_JUICE), 250); // the wort taken back, juice poured in
        run(helper, tank, 150);
        check(helper, tank.tanks().get(1).amount() == 0, "the juice does not finish on the wort's time");
        run(helper, tank, 450);
        check(helper, held(tank, 1, fluid(Liquid.WHITE_WINE)) == 250, "it takes its own whole time");
        // a press turned five times on fermented skins, then white grapes put in their place
        BasketPressBlockEntity press = place(helper, new BlockPos(6, 1, 3), DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get()));
        for (int i = 0; i < 5; i++) {
            ((Crankable) press).turn(helper.getLevel());
        }
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkCrops.CHARDONNAY.grapes().get()));
        ((Crankable) press).turn(helper.getLevel());
        check(helper, press.tanks().get(0).amount() == 0, "one turn does not press the grapes on the skins' turns");
        for (int i = 0; i < 5; i++) {
            ((Crankable) press).turn(helper.getLevel());
        }
        check(helper, held(press, 0, fluid(Liquid.GRAPE_JUICE)) == 250, "six of their own do");
        helper.succeed();
    }

    /** A hopped brew out of hops waits; a hand taking its malt out ends the brew, and the next is plain. */
    private static void hops(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        BrewKettleBlockEntity kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, net.minecraft.world.level.material.Fluids.WATER, 2_000);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 8));
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 1));
        run(helper, kettle, (120 + 80) * 4); // mashed, then boiled with the hops
        check(helper, held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 1_000, "a handful of hops seasons a bucket: "
                + kettle.tanks().get(1).amount());
        fill(kettle, 1, fluid(Liquid.HOPPED_WORT), 0); // drawn off down the line
        run(helper, kettle, 400);
        check(helper, kettle.tanks().get(1).amount() == 0, "out of hops, it brews no plain wort into the beer line");
        check(helper, kind(kettle) == MachineStatus.NO_REAGENT && key(kettle.said()).equals("nookcask.brew_kettle.no_hops"),
                "and says it waits for hops: " + kind(kettle) + " / " + key(kettle.said()));
        // a sneaking empty hand takes its malt out: the brew is over
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
        check(helper, kettle.getItem(BrewKettleBlockEntity.GRAIN).isEmpty() && count(player, DrinkMachines.MALT_GRIST.get()) == 4,
                "the grist taken out by hand");
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 4));
        run(helper, kettle, 120 * 4); // only mashed: plain wort is not boiled
        check(helper, held(kettle, 1, fluid(Liquid.WORT)) == 1_000, "put back with no hops, it brews plain wort: "
                + kettle.tanks().get(1).amount());
        helper.succeed();
    }

    /** Broken by a player and set down again: what was in the cask, and how long it had matured. */
    private static void cask(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        OakCaskBlockEntity whisky = place(helper, new BlockPos(2, 1, 2), DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        fill(whisky, 0, fluid(Liquid.WHISKY), 2_000);
        check(helper, whisky.signal() == 15, "a cask of matured whisky reads 15");
        OakCaskBlockEntity moved = (OakCaskBlockEntity) breakAndPlace(helper, player, new BlockPos(2, 1, 2), new BlockPos(2, 1, 5));
        check(helper, held(moved, 0, fluid(Liquid.WHISKY)) == 2_000, "whisky kept through being moved: " + moved.tanks().get(0).amount());

        OakCaskBlockEntity young = place(helper, new BlockPos(6, 1, 2), DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        check(helper, young.signal() == 0, "an empty cask reads 0");
        fill(young, 0, fluid(Liquid.NEW_MAKE), 4_000);
        run(helper, young, 36_000);
        check(helper, young.signal() == 8, "half matured reads half way: " + young.signal());
        OakCaskBlockEntity half = (OakCaskBlockEntity) breakAndPlace(helper, player, new BlockPos(6, 1, 2), new BlockPos(6, 1, 5));
        check(helper, held(half, 0, fluid(Liquid.NEW_MAKE)) == 4_000 && half.maturing(), "the new make kept, still maturing");
        run(helper, half, 35_999);
        check(helper, half.maturing(), "not done a tick early");
        run(helper, half, 1);
        check(helper, held(half, 0, fluid(Liquid.WHISKY)) == 3_500,
                "its days kept: three days after it was filled, four buckets of new make are whisky, the angels' share gone");
        helper.succeed();
    }

    /** An espresso machine broken mid-brew, and a filter with half its bed left, go on where they were. */
    private static void keptWork(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        CoffeeMachineBlockEntity espresso = place(helper, new BlockPos(2, 1, 2), DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        espresso.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        fill(espresso, 0, net.minecraft.world.level.material.Fluids.WATER, 1_000);
        espresso.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get()));
        check(helper, espresso.brew(helper.getLevel()) == null && espresso.brewing(), "a brew started");
        run(helper, espresso, 20);
        CoffeeMachineBlockEntity moved = (CoffeeMachineBlockEntity) breakAndPlace(helper, player, new BlockPos(2, 1, 2), new BlockPos(2, 1, 5));
        check(helper, moved.brewing(), "set down again, it is still brewing the coffee it took");
        run(helper, moved, 60);
        check(helper, held(moved, 1, fluid(Liquid.COFFEE)) == 250, "and the cup is made: " + moved.tanks().get(1).amount());

        CharcoalFilterBlockEntity filter = place(helper, new BlockPos(6, 1, 2), DrinkMachines.CHARCOAL_FILTER.get(), CharcoalFilterBlockEntity.class);
        filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL));
        fill(filter, 0, fluid(Liquid.NEW_MAKE), 500);
        run(helper, filter, 400);
        check(helper, held(filter, 1, fluid(Liquid.VODKA)) == 500 && filter.getItem(CharcoalFilterBlockEntity.CHARCOAL).isEmpty(),
                "half a bucket filtered on a piece of charcoal");
        fill(filter, 1, fluid(Liquid.VODKA), 0);
        CharcoalFilterBlockEntity again = (CharcoalFilterBlockEntity) breakAndPlace(helper, player, new BlockPos(6, 1, 2),
                new BlockPos(6, 1, 5));
        fill(again, 0, fluid(Liquid.NEW_MAKE), 500);
        run(helper, again, 400);
        check(helper, held(again, 1, fluid(Liquid.VODKA)) == 500, "moved, its bed filters the other half bucket with no more charcoal: "
                + again.tanks().get(1).amount());
        helper.succeed();
    }

    /**
     * A player breaks the machine at {@code from} and sets the one item it dropped down at {@code to} (on the floor), as
     * in play: what its loot copies into the item is what comes back.
     */
    private static DrinkMachineBlockEntity breakAndPlace(GameTestHelper helper, ServerPlayer player, BlockPos from, BlockPos to) {
        BlockPos abs = helper.absolutePos(from);
        BlockState state = helper.getLevel().getBlockState(abs);
        Item item = state.getBlock().asItem();
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE) ? Items.IRON_PICKAXE : Items.IRON_AXE));
        player.gameMode.destroyBlock(abs);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2), e -> e.getItem().is(item));
        check(helper, drops.size() == 1, "it drops itself once: " + drops.size());
        ItemStack stack = drops.get(0).getItem().copy();
        drops.get(0).discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(to.below());
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
        check(helper, helper.getLevel().getBlockEntity(helper.absolutePos(to)) instanceof DrinkMachineBlockEntity, "set down again");
        return (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(to));
    }

    /**
     * Two cold stills with low wines and new make in them, a pipe from each: to another still go the low wines (not back
     * out of the pipe into the pot they came from, as they did) and no new make, to a cask the new make and no low wines - so neither line is stopped by what its end does not take. Real ticks.
     */
    private static void lowWines(GameTestHelper helper) {
        PotStillBlockEntity first = place(helper, new BlockPos(1, 1, 1), DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        PotStillBlockEntity second = place(helper, new BlockPos(3, 1, 1), DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        PotStillBlockEntity alone = place(helper, new BlockPos(1, 1, 5), DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        OakCaskBlockEntity cask = place(helper, new BlockPos(3, 1, 5), DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        for (PotStillBlockEntity still : new PotStillBlockEntity[] {first, alone}) {
            fill(still, 1, fluid(Liquid.NEW_MAKE), 500);
            fill(still, 2, fluid(Liquid.LOW_WINES), 750);
        }
        FluidPipeBlockEntity toStill = pipe(helper, new BlockPos(2, 1, 1));
        FluidPipeBlockEntity toCask = pipe(helper, new BlockPos(2, 1, 5));
        helper.runAfterDelay(120, () -> {
            check(helper, held(second, 0, fluid(Liquid.LOW_WINES)) + toStill.stored() + held(first, 2, fluid(Liquid.LOW_WINES)) == 750
                    && held(second, 0, fluid(Liquid.LOW_WINES)) >= 700, "the low wines go on to the next still: " + second.tanks().get(0).amount());
            check(helper, held(first, 1, fluid(Liquid.NEW_MAKE)) == 500, "the new make stays: " + first.tanks().get(1).amount());
            check(helper, held(cask, 0, fluid(Liquid.NEW_MAKE)) >= 450 && held(alone, 2, fluid(Liquid.LOW_WINES)) == 750,
                    "to the cask goes the new make alone: " + cask.tanks().get(0).amount() + ", low wines left " + alone.tanks().get(2).amount());
            check(helper, held(cask, 0, fluid(Liquid.NEW_MAKE)) + toCask.stored() + alone.tanks().get(1).amount() == 500, "and none is lost");
            helper.succeed();
        });
    }

    /**
     * A still over a fire with a Copper Tank to take its spirit - at the end of a pipe, set against it, or at the end of a pipe
     * that draws (the Wrench) - runs its low wines again itself: the tank gets new make and nothing else. A tank takes any
     * liquid, and got the low wines, and the still never made a drop of new make (seen in the game, 2026-12-22). Real ticks.
     */
    private static void lowWinesStay(GameTestHelper helper) {
        PotStillBlockEntity[] stills = new PotStillBlockEntity[3];
        BlockPos[] tanks = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            BlockPos at = new BlockPos(1, 2, 1 + 2 * i);
            helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
            stills[i] = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
            fill(stills[i], 0, fluid(Liquid.WASH), 250);
            fill(stills[i], 2, fluid(Liquid.LOW_WINES), 375);
            tanks[i] = at.east(i == 1 ? 1 : 2);
            helper.setBlock(tanks[i], ModBlocks.COPPER_TANK.get());
            if (i != 1) {
                FluidPipeBlockEntity pipe = pipe(helper, at.east());
                if (i == 2) {
                    check(helper, pipe.cycle(helper.getLevel(), Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING, "the pipe is set to pull");
                }
            }
        }
        helper.runAfterDelay(100, () -> {
            for (int i = 0; i < 3; i++) {
                CopperTankBlockEntity tank = (CopperTankBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(tanks[i]));
                check(helper, tank.amount() == 0 && held(stills[i], 2, fluid(Liquid.LOW_WINES)) == 375,
                        "the low wines wait in the still for their second run (" + i + "): " + tank.amount() + " in the tank, " + stills[i].tanks().get(2).amount());
                run(helper, stills[i], 200); // the rest of it
            }
        });
        helper.runAfterDelay(170, () -> {
            for (int i = 0; i < 3; i++) {
                CopperTankBlockEntity tank = (CopperTankBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(tanks[i]));
                check(helper, tank.resource().getFluid() == fluid(Liquid.NEW_MAKE) && tank.amount() >= 200 && stills[i].tanks().get(2).amount() == 0,
                        "and then the tank gets the new make (" + i + "): " + tank.amount() + " " + tank.resource());
            }
            helper.succeed();
        });
    }

    /**
     * Hops put in late, with a Copper Tank there for the wort - at the end of a pipe, set against the kettle, at the end of a pipe that
     * draws (the Wrench): the plain wort waits for them, short of a handful or without a fire too, and runs off hopped. It ran off
     * plain while they boiled (a review, 2026-12-26). With no hops in, it runs off as ever, and a hand may always have it. Real ticks.
     */
    private static void lateHops(GameTestHelper helper) {
        BrewKettleBlockEntity[] kettles = new BrewKettleBlockEntity[6];
        CopperTankBlockEntity[] tanks = new CopperTankBlockEntity[6];
        int pulled = 2, noFire = 4, few = 3, plain = 5;
        for (int i = 0; i < 6; i++) {
            boolean piped = i % 2 == 0;
            BlockPos at = new BlockPos(piped ? 1 : 6, 2, 1 + i / 2 * 2);
            helper.setBlock(at.below(), i == noFire ? Blocks.STONE : Blocks.MAGMA_BLOCK);
            kettles[i] = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
            fill(kettles[i], 1, fluid(Liquid.WORT), i == few ? 1_250 : 1_000);
            if (i != plain) {
                kettles[i].setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
            }
            BlockPos tank = piped ? at.east(2) : at.west();
            helper.setBlock(tank, ModBlocks.COPPER_TANK.get());
            tanks[i] = (CopperTankBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(tank));
            if (piped) {
                FluidPipeBlockEntity pipe = pipe(helper, at.east());
                check(helper, i != pulled || pipe.cycle(helper.getLevel(), Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING, "the pipe is set to pull");
            }
        }
        helper.runAfterDelay(100, () -> {
            check(helper, tanks[plain].resource().getFluid() == fluid(Liquid.WORT) && tanks[plain].amount() == 1_000, "with no hops the wort runs off: " + tanks[plain].amount());
            for (int i = 0; i < plain; i++) {
                int all = i == few ? 1_250 : 1_000;
                check(helper, tanks[i].amount() == 0 && held(kettles[i], 1, fluid(Liquid.WORT)) == all, "the wort waits for its hops (" + i + "): "
                        + tanks[i].amount() + " in the tank, " + kettles[i].tanks().get(1).amount() + " in the kettle; it says " + kettles[i].said().getString());
                for (Direction side : new Direction[] {null, Direction.DOWN, Direction.NORTH}) {
                    check(helper, Move.extract(kettles[i].fluids(side), FluidResource.of(fluid(Liquid.WORT)), 250) == 0, "nobody draws it there (" + i + ", " + side + ")");
                }
            }
            ServerPlayer player = DrinkGameTests.serverPlayer(helper);
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            BlockPos abs = kettles[few].getBlockPos();
            player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
            check(helper, player.getMainHandItem().is(DrinkLiquids.of(Liquid.WORT).bucket().get()) && held(kettles[few], 1, fluid(Liquid.WORT)) == 250,
                    "a hand has a bucket of it back: " + player.getMainHandItem());
            helper.setBlock(new BlockPos(1, 1, 5), Blocks.MAGMA_BLOCK);
            for (int i = 0; i < plain; i++) {
                run(helper, kettles[i], 320); // the rest of the boil
            }
        });
        helper.runAfterDelay(200, () -> {
            for (int i = 0; i < plain; i++) {
                check(helper, tanks[i].resource().getFluid() == fluid(Liquid.HOPPED_WORT) && tanks[i].amount() >= 200 && held(kettles[i], 1, fluid(Liquid.WORT)) == 0,
                        "boiled, it runs off hopped (" + i + "): " + tanks[i].amount() + " " + tanks[i].resource());
            }
            helper.succeed();
        });
    }

    /**
     * Three quarters of a bucket of red must worked, the tank emptied, broken and set down: with the last quarter its skins come out, as
     * they would have had it stood where it was (a review, 2026-12-26: they were forgotten). Another liquid starts the count over as
     * ever; and half a batch, taken back and poured in again, goes on.
     */
    private static void countedSkins(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (boolean moved : new boolean[] {false, true}) {
            for (boolean between : new boolean[] {false, true}) {
                BlockPos at = new BlockPos(moved ? 5 : 1, 1, between ? 5 : 1);
                FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
                fill(tank, 0, fluid(Liquid.RED_MUST), 750);
                run(helper, tank, 2_400);
                check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 750 && tank.getItem(FermentationTankBlockEntity.POMACE).isEmpty(), "too little for a lot of skins yet");
                fill(tank, 1, fluid(Liquid.RED_WINE), 0);
                tank = moved ? (FermentationTankBlockEntity) breakAndPlace(helper, player, at, at) : tank;
                if (between) {
                    fill(tank, 0, fluid(Liquid.GRAPE_JUICE), 250);
                    run(helper, tank, 600);
                    check(helper, held(tank, 1, fluid(Liquid.WHITE_WINE)) == 250, "a glass of white between");
                    fill(tank, 1, fluid(Liquid.WHITE_WINE), 0);
                }
                fill(tank, 0, fluid(Liquid.RED_MUST), 250);
                run(helper, tank, 600);
                check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 250 && tank.getItem(FermentationTankBlockEntity.POMACE).getCount() == (between ? 0 : 1),
                        (moved ? "moved, " : "") + (between ? "with white wine between: " : "the bucket is full: ") + tank.getItem(FermentationTankBlockEntity.POMACE));
                fill(tank, 1, fluid(Liquid.RED_WINE), 0);
                fill(tank, 0, fluid(Liquid.RED_MUST), 250);
                run(helper, tank, 300);
                fill(tank, 0, fluid(Liquid.RED_MUST), 0);
                tank = moved ? (FermentationTankBlockEntity) breakAndPlace(helper, player, at, at) : tank;
                fill(tank, 0, fluid(between ? Liquid.GRAPE_JUICE : Liquid.RED_MUST), 250);
                run(helper, tank, 300);
                check(helper, tank.tanks().get(1).amount() == (between ? 0 : 250), (moved ? "moved, " : "") + "half a batch poured in again is done in half the time, "
                        + "and nothing else is: " + tank.tanks().get(1).amount());
            }
        }
        helper.succeed();
    }

    /**
     * Every machine broken and set down again with something in each of its tanks, and in each alone: what was in a tank is
     * in that tank. (Low wines a still had made came back in its pot, to be run again: a reviewer, 2026-12-21.)
     */
    private static void keptTanks(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        for (DrinkMachineBlock block : ScreenTests.machines()) {
            DrinkMachineBlockEntity first = place(helper, at, block, DrinkMachineBlockEntity.class);
            int tanks = first.tanks().size();
            boolean wash = tanks > 0 && first.tanks().getFirst().handler().isValid(0, net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid(Liquid.WASH)));
            for (int only = tanks > 1 ? -1 : 0; only < tanks; only++) {
                DrinkMachineBlockEntity machine = place(helper, at, block, DrinkMachineBlockEntity.class);
                String was = "";
                for (int i = 0; i < tanks; i++) {
                    // low wines in one, wash in another: what more than one tank of a still would take
                    Fluid fluid = tanks == 1 && !wash ? machine instanceof OakCaskBlockEntity ? fluid(Liquid.NEW_MAKE)
                            : machine instanceof BottlerBlockEntity ? fluid(Liquid.RED_WINE) : net.minecraft.world.level.material.Fluids.WATER
                            : fluid(i == 0 ? Liquid.WASH : i == 1 ? Liquid.LOW_WINES : Liquid.NEW_MAKE);
                    fill(machine, i, fluid, only < 0 || only == i ? 300 + 50 * i : 0);
                    was += machine.tanks().get(i).amount() + " " + machine.tanks().get(i).fluid() + "; ";
                }
                DrinkMachineBlockEntity again = breakAndPlace(helper, player, at, at);
                String is = "";
                for (DrinkMachineBlockEntity.Tank tank : again.tanks()) {
                    is += tank.amount() + " " + tank.fluid() + "; ";
                }
                check(helper, is.equals(was), block + ": " + was + " set down again as " + is);
            }
            helper.setBlock(at.above(), Blocks.AIR);
            helper.setBlock(at, Blocks.AIR);
        }
        helper.succeed();
    }

    /** Three handfuls of hops put in, a cup brewed: the two not yet used taken back, the first seasons the whole bucket. */
    private static void spareHops(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        BrewKettleBlockEntity kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, net.minecraft.world.level.material.Fluids.WATER, 2_000);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 8));
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 3));
        run(helper, kettle, 200 + 50); // a cup brewed, the next begun
        int begun = kettle.done();
        kettle.getItem(BrewKettleBlockEntity.HOPS).shrink(1);
        kettle.takenByHand(BrewKettleBlockEntity.HOPS);
        kettle.getItem(BrewKettleBlockEntity.GRAIN).shrink(1);
        kettle.takenByHand(BrewKettleBlockEntity.GRAIN);
        kettle.setItem(BrewKettleBlockEntity.HOPS, ItemStack.EMPTY);
        kettle.takenByHand(BrewKettleBlockEntity.HOPS);
        check(helper, begun == 50 && kettle.done() == begun, "the brew under way goes on: " + kettle.done() + " of " + begun);
        run(helper, kettle, 150 + 200 * 2);
        check(helper, held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 1_000, "the hops in the boil season their bucket: " + kettle.tanks().get(1).amount());
        // no hops, none wanted: the rest of the grist is plain wort, once the hopped is drawn off
        fill(kettle, 1, fluid(Liquid.HOPPED_WORT), 0);
        run(helper, kettle, 120);
        check(helper, held(kettle, 1, fluid(Liquid.WORT)) == 250, "then it brews plain wort: " + kettle.tanks().get(1).amount());
        // emptied of its grain, the brew is over, the hops in the boil with it
        fill(kettle, 1, fluid(Liquid.WORT), 0);
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
        run(helper, kettle, 200);
        check(helper, held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 250, "hopped again");
        fill(kettle, 1, fluid(Liquid.HOPPED_WORT), 0);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, ItemStack.EMPTY);
        kettle.takenByHand(BrewKettleBlockEntity.GRAIN);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get()));
        run(helper, kettle, 120);
        check(helper, held(kettle, 1, fluid(Liquid.WORT)) == 250, "new grist in an emptied kettle is plain: " + kettle.tanks().get(1).amount());
        helper.succeed();
    }

    /** Bottles and closures not for the drink in it come out below; a remnant with no bottles for it can be piped off. */
    private static void bottler(GameTestHelper helper) {
        BottlerBlockEntity bottler = place(helper, new BlockPos(3, 1, 3), DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        fill(bottler, 0, fluid(Liquid.RED_WINE), 500);
        ItemStack beerBottles = new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get(), 4);
        ItemStack caps = new ItemStack(DrinkBottling.CROWN_CAP.get(), 4);
        bottler.setItem(BottlerBlockEntity.BOTTLES, beerBottles);
        bottler.setItem(BottlerBlockEntity.CLOSURES, caps);
        int[] below = bottler.getSlotsForFace(Direction.DOWN);
        check(helper, contains(below, BottlerBlockEntity.BOTTLES) && contains(below, BottlerBlockEntity.CLOSURES), "below, a hopper sees its bottles and closures");
        check(helper, bottler.canTakeItemThroughFace(BottlerBlockEntity.BOTTLES, beerBottles, Direction.DOWN)
                && bottler.canTakeItemThroughFace(BottlerBlockEntity.CLOSURES, caps, Direction.DOWN),
                "beer bottles and crown caps by a reservoir of wine are let out below");
        check(helper, !bottler.canTakeItemThroughFace(BottlerBlockEntity.BOTTLES, beerBottles, Direction.NORTH),
                "only below");
        ResourceHandler<FluidResource> pipe = bottler.fluids(Direction.DOWN);
        check(helper, Move.extract(pipe, FluidResource.of(fluid(Liquid.RED_WINE)), 500) == 500 && bottler.tanks().get(0).amount() == 0,
                "less wine than a bottle, with no wine bottles for it: a pipe draws it off");
        // with its own bottles there, what is in waits for more to bottle
        fill(bottler, 0, fluid(Liquid.RED_WINE), 500);
        ItemStack wineBottles = new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 4);
        bottler.setItem(BottlerBlockEntity.BOTTLES, wineBottles);
        bottler.setItem(BottlerBlockEntity.CLOSURES, new ItemStack(DrinkBottling.CORK.get(), 4));
        check(helper, Move.extract(pipe, FluidResource.of(fluid(Liquid.RED_WINE)), 500) == 0, "with wine bottles in, it keeps its wine");
        check(helper, !bottler.canTakeItemThroughFace(BottlerBlockEntity.BOTTLES, wineBottles, Direction.DOWN),
                "and its wine bottles");
        fill(bottler, 0, fluid(Liquid.RED_WINE), 1_500);
        Move.extract(pipe, FluidResource.of(fluid(Liquid.RED_WINE)), 500);
        check(helper, bottler.tanks().get(0).amount() == 1_500, "a reservoir of a bottle or more is never piped off");
        for (int i = 0; i < 6; i++) {
            ((Crankable) bottler).turn(helper.getLevel());
        }
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).getCount() == 2, "it bottles its wine");
        // a hand at the filler takes the bottle drawn there: the finished one, then, once the next is under way, that one
        int[] at = {BottlerBlockEntity.OUTPUT, BottlerBlockEntity.BOTTLES};
        check(helper, bottler.takeFrom(at)[0] == BottlerBlockEntity.OUTPUT && bottler.shownBottle() == bottler.getItem(BottlerBlockEntity.OUTPUT),
                "a finished bottle stands there and comes out first");
        fill(bottler, 0, fluid(Liquid.RED_WINE), 1_500);
        ((Crankable) bottler).turn(helper.getLevel());
        check(helper, bottler.takeFrom(at)[0] == BottlerBlockEntity.BOTTLES && bottler.shownBottle() == bottler.getItem(BottlerBlockEntity.BOTTLES),
                "the next one under way stands there, and comes out first");
        helper.succeed();
    }

    private static int count(ServerPlayer player, Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static boolean contains(int[] slots, int slot) {
        for (int s : slots) {
            if (s == slot) {
                return true;
            }
        }
        return false;
    }

    /** A tap over a fermentation tank draws the beer it made, not the wort it only takes in. */
    private static void tap(GameTestHelper helper) {
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(tank, 0, fluid(Liquid.HOPPED_WORT), 1_000);
        fill(tank, 1, fluid(Liquid.BEER), 1_000);
        BlockPos top = helper.absolutePos(new BlockPos(3, 2, 3));
        ResourceHandler<FluidResource> source = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, top, Direction.UP);
        check(helper, source != null, "the tank shows a tap above it its liquids");
        check(helper, BeerTapBlockEntity.firstIn(source).getFluid() == fluid(Liquid.BEER), "the tap draws its beer, not its wort: "
                + BeerTapBlockEntity.firstIn(source).getFluid());
        check(helper, tank.tanks().get(1).amount() == 1_000, "asking takes nothing");
        // a last drop of one drink before a full tank of another: a pour asks for a glass's worth, and finds the other
        var dregs = dev.nookworks.fluid.Tanks.tank(1_000, f -> true, false, true, () -> {});
        var full = dev.nookworks.fluid.Tanks.tank(1_000, f -> true, false, true, () -> {});
        dev.nookworks.fluid.Tanks.set(dregs, fluid(Liquid.RED_WINE), 100);
        dev.nookworks.fluid.Tanks.set(full, fluid(Liquid.BEER), 1_000);
        var both = new net.neoforged.neoforge.transfer.CombinedResourceHandler<>(java.util.List.of(dregs, full));
        check(helper, BeerTapBlockEntity.firstIn(both, BeerTapBlock.GLASS).getFluid() == fluid(Liquid.BEER),
                "a glass is poured from the beer, not the last of the wine: " + BeerTapBlockEntity.firstIn(both, BeerTapBlock.GLASS).getFluid());
        // and that is what the tap shows (a review, 2026-12-26: it showed the wine); with no glass of anything, what there is
        for (int[] wineBeerShown : new int[][] {{100, 1_000, 1}, {249, 250, 1}, {250, 250, 0}, {251, 1_000, 0}, {249, 249, 0}, {0, 249, 1}, {0, 0, 2}}) {
            dev.nookworks.fluid.Tanks.set(dregs, fluid(Liquid.RED_WINE), wineBeerShown[0]);
            dev.nookworks.fluid.Tanks.set(full, fluid(Liquid.BEER), wineBeerShown[1]);
            Fluid shown = BeerTapBlockEntity.shown(both).getFluid();
            check(helper, shown == List.of(fluid(Liquid.RED_WINE), fluid(Liquid.BEER), Fluids.EMPTY).get(wineBeerShown[2]),
                    wineBeerShown[0] + " mB of wine and " + wineBeerShown[1] + " mB of beer: the tap shows " + shown);
        }
        helper.succeed();
    }

    /** Milk as any drink: a glass bottle of it from a Copper Tank, poured into a mug, drunk from the hand - and it clears effects. */
    private static void milkServed(GameTestHelper helper) {
        Fluid milk = NeoForgeMod.MILK.get();
        check(helper, Bottles.fluidOf(new ItemStack(DrinkMilk.BOTTLE.get())) == milk && Bottles.filled(milk).is(DrinkMilk.BOTTLE.get()),
                "the Milk Bottle is in Nookworks' bottle table, both ways");
        check(helper, TablewareDrinks.servable(milk) && TablewareDrinks.color(milk) == (DrinkMilk.COLOR | 0xFF000000),
                "served, in its own colour: " + Integer.toHexString(TablewareDrinks.color(milk)));
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        ItemStack mug = dev.nookcask.drink.HandDrinks.filled(new ItemStack(ModBlocks.MUG.get()), milk);
        for (ItemStack drunk : List.of(mug, new ItemStack(DrinkMilk.BOTTLE.get()))) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
            player.setItemInHand(InteractionHand.MAIN_HAND, drunk);
            player.gameMode.useItem(player, helper.getLevel(), drunk, InteractionHand.MAIN_HAND);
            check(helper, player.isUsingItem(), drunk + " is drunk from the hand");
            for (int i = 0; i < 60 && player.isUsingItem(); i++) {
                player.doTick();
            }
            check(helper, player.getActiveEffects().isEmpty(), drunk + " drunk, the poison is gone");
            check(helper, player.getMainHandItem().is(drunk == mug ? ModBlocks.MUG.get().asItem() : Items.GLASS_BOTTLE)
                    && dev.nookcask.drink.HandDrinks.in(player.getMainHandItem()) == null, "the empty one is left: " + player.getMainHandItem());
        }
        helper.succeed();
    }

    /** A milk bucket fills a cauldron and an empty one takes it back; a dispenser pours one into a Cocoa Pot and a cauldron. */
    private static void milkCauldron(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, Blocks.CAULDRON);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MILK_BUCKET));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(at)), Direction.UP, helper.absolutePos(at), false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(helper, helper.getBlockState(at).is(DrinkMilk.CAULDRON.get()) && player.getMainHandItem().is(Items.BUCKET),
                "a cauldron of milk: " + helper.getBlockState(at));
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(helper, helper.getBlockState(at).is(Blocks.CAULDRON) && player.getMainHandItem().is(Items.MILK_BUCKET), "and the bucket of it back");
        for (Block into : List.of(Blocks.CAULDRON, DrinkCafe.COCOA_POT.get())) {
            helper.setBlock(at, into);
            BlockPos dispenser = at.west();
            helper.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.EAST));
            var held = helper.getBlockEntity(dispenser, net.minecraft.world.level.block.entity.DispenserBlockEntity.class);
            held.setItem(0, new ItemStack(Items.MILK_BUCKET));
            helper.getLevel().scheduleTick(helper.absolutePos(dispenser), Blocks.DISPENSER, 0);
            helper.getBlockState(dispenser).tick(helper.getLevel(), helper.absolutePos(dispenser), helper.getLevel().getRandom());
            check(helper, held.getItem(0).is(Items.BUCKET), "a dispenser pours it into " + into + ": " + held.getItem(0));
            check(helper, into == Blocks.CAULDRON ? helper.getBlockState(at).is(DrinkMilk.CAULDRON.get())
                    : helper.getBlockEntity(at, dev.nookcask.cafe.CocoaPotBlockEntity.class).tanks().get(0).amount() == 1_000, "and it is in it");
            helper.setBlock(dispenser, Blocks.AIR);
        }
        helper.succeed();
    }

    /** Milk goes by Nookworks' Copper Pipe and in its Copper Tank, to a Cocoa Pot. */
    private static void milk(GameTestHelper helper) {
        Fluid milk = NeoForgeMod.MILK.get();
        check(helper, CocoaPotBlockEntity.milk(milk) && CopperTankBlockEntity.holds(milk), "a Copper Tank holds milk");
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, ModBlocks.COPPER_PIPE.get().defaultBlockState());
        ResourceHandler<FluidResource> pipe = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(at), Direction.UP);
        check(helper, pipe != null && Move.insert(pipe, FluidResource.of(milk), 100) > 0, "a Copper Pipe takes milk in");
        check(helper, Move.insert(pipe, FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA), 100) == 0,
                "and still not lava (the control)");
        helper.succeed();
    }

    /**
     * Wine drawn by a Copper Pipe from one Copper Tank and carried into another, as a winery's line does (the Nookworks
     * session's review, A-7: the mixins were seen to apply, but no pipe was seen to carry a drink). Real ticks.
     */
    private static void pipedWine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 3), ModBlocks.COPPER_TANK.get());
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.COPPER_TANK.get());
        CopperTankBlockEntity near = (CopperTankBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(1, 1, 3)));
        CopperTankBlockEntity far = (CopperTankBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(4, 1, 3)));
        Tanks.set(near.fluidHandler(), fluid(Liquid.RED_WINE), 4_000);
        List<FluidPipeBlockEntity> pipes = new java.util.ArrayList<>();
        for (int x = 2; x <= 3; x++) {
            BlockPos at = new BlockPos(x, 1, 3);
            helper.setBlock(at, Block.updateFromNeighbourShapes(ModBlocks.COPPER_PIPE.get().defaultBlockState(), level, helper.absolutePos(at)));
            pipes.add((FluidPipeBlockEntity) level.getBlockEntity(helper.absolutePos(at)));
        }
        check(helper, pipes.getFirst().cycle(level, Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING,
                "the pipe beside the full tank is set to pull from it");
        helper.runAfterDelay(80, () -> {
            check(helper, far.amount() > 0 && far.fluidHandler().getResource(0).getFluid() == fluid(Liquid.RED_WINE),
                    "the far tank fills with red wine: " + far.amount());
            int inPipes = pipes.stream().mapToInt(FluidPipeBlockEntity::stored).sum();
            check(helper, near.amount() + far.amount() + inPipes == 4_000, "none made or lost: " + near.amount() + " + " + far.amount()
                    + " + " + inPipes);
            helper.succeed();
        });
    }

    private static FluidPipeBlockEntity pipe(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(at, Block.updateFromNeighbourShapes(ModBlocks.COPPER_PIPE.get().defaultBlockState(), level, helper.absolutePos(at)));
        return (FluidPipeBlockEntity) level.getBlockEntity(helper.absolutePos(at));
    }

    /**
     * A tank with wine in it (or a still with spirit) and pipes only at its upper half, which join it and carry nothing
     * out, says where its way out is (the user, 2026-12-20) - not while it works, nor with no pipe at all, nor once one is at its lower half; a full
     * slot of skins is said first.
     */
    private static void wayOut(GameTestHelper helper) {
        String idle = "nookcask.fermentation_tank.idle";
        String wayOut = "nookcask.machine.way_out";
        for (BlockPos above : new BlockPos[] {new BlockPos(3, 3, 3), new BlockPos(4, 2, 3)}) { // on its top; at its upper half's side
            BlockPos at = new BlockPos(3, 1, 3);
            FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
            check(helper, key(tank.said()).equals(idle), "empty: " + key(tank.said()));
            fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
            check(helper, key(tank.said()).equals("nookcask.machine.ready.glass"), "wine in it and no pipe, to be drawn by hand: " + key(tank.said()));
            pipe(helper, above);
            check(helper, key(tank.said()).equals(wayOut), "a pipe only at " + above + ": " + key(tank.said()));
            fill(tank, 0, fluid(Liquid.RED_MUST), 1_000);
            run(helper, tank, 1);
            check(helper, key(tank.said()).equals("nookcask.fermentation_tank.working"), "at work, it says how far it is: " + key(tank.said()));
            tank.setItem(FermentationTankBlockEntity.POMACE, new ItemStack(DrinkMachines.FERMENTED_POMACE.get(), 64));
            check(helper, key(tank.said()).equals("nookcask.machine.output_full"), "its skins in the way: " + key(tank.said()));
            fill(tank, 1, fluid(Liquid.RED_WINE), FermentationTankBlockEntity.CAPACITY);
            check(helper, key(tank.said()).equals(wayOut), "full of wine that cannot leave: " + key(tank.said()));
            pipe(helper, at.west());
            check(helper, key(tank.said()).equals("nookcask.machine.tank_full"), "a pipe at its lower half: " + key(tank.said()));
            for (BlockPos gone : new BlockPos[] {above, at.west(), at.above(), at}) {
                helper.setBlock(gone, Blocks.AIR);
            }
        }
        // the Pot Still, the other tall one: with its spirit in it, piped only above, then at its lower half too
        BlockPos at = new BlockPos(3, 1, 3);
        PotStillBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        fill(still, 1, fluid(Liquid.NEW_MAKE), PotStillBlockEntity.SPIRIT);
        check(helper, key(still.said()).equals("nookcask.machine.ready.bucket"), "a still with no pipe: " + key(still.said()));
        pipe(helper, at.above(2));
        check(helper, key(still.said()).equals(wayOut), "a still piped only on top: " + key(still.said()));
        fill(still, 0, fluid(Liquid.WASH), 1_500);
        fill(still, 2, fluid(Liquid.LOW_WINES), 100);
        check(helper, key(still.said()).equals("nookcask.machine.no_heat"), "wash to work and no fire: " + key(still.said()));
        fill(still, 2, fluid(Liquid.LOW_WINES), PotStillBlockEntity.LOW_WINES);
        pipe(helper, at.west());
        check(helper, key(still.said()).equals("nookcask.machine.tank_full"), "a pipe at its lower half: " + key(still.said()));
        helper.succeed();
    }

    /** A pipe set to pull with the Wrench draws the wine out of the upper half, so nothing is said of a way out. Real ticks. */
    private static void pulledAbove(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
        helper.setBlock(new BlockPos(5, 2, 3), ModBlocks.COPPER_TANK.get());
        FluidPipeBlockEntity pipe = pipe(helper, new BlockPos(4, 2, 3));
        check(helper, key(tank.said()).equals("nookcask.machine.way_out"), "joined only, the pipe draws nothing: " + key(tank.said()));
        check(helper, pipe.cycle(helper.getLevel(), Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING, "the pipe is set to pull");
        check(helper, key(tank.said()).equals("nookcask.machine.ready.glass"), "set to pull: " + key(tank.said()));
        helper.runAfterDelay(80, () -> {
            CopperTankBlockEntity far = (CopperTankBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(5, 2, 3)));
            check(helper, far.amount() > 0 && held(tank, 1, fluid(Liquid.RED_WINE)) < 1_000, "the wine drawn out above: " + far.amount());
            helper.succeed();
        });
    }

    /** Stopped for want of heat, held by redstone, its tank full, working: each said as Nookworks' machines say it. */
    private static void state(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        PotStillBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        fill(still, 0, fluid(Liquid.WASH), 1_500);
        run(helper, still, 1);
        check(helper, kind(still) == MachineStatus.NO_FUEL, "cold, it waits for heat: " + kind(still));
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, still, 1);
        check(helper, kind(still) == MachineStatus.RUNNING, "over heat it runs: " + kind(still));
        helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
        run(helper, still, 1);
        check(helper, kind(still) == MachineStatus.REDSTONE && key(still.said()).equals("gui.nookworks.machine.status.redstone"),
                "a signal stops it, and it says so rather than 'distilling': " + key(still.said()));
        helper.setBlock(at.east(), Blocks.AIR);
        fill(still, 1, fluid(Liquid.NEW_MAKE), PotStillBlockEntity.SPIRIT);
        fill(still, 2, fluid(Liquid.LOW_WINES), PotStillBlockEntity.LOW_WINES);
        run(helper, still, 1);
        check(helper, kind(still) == MachineStatus.TANK_FULL && key(still.said()).equals("nookcask.machine.tank_full"),
                "both its receivers full: " + kind(still));
        fill(still, 2, fluid(Liquid.WASH), 500);
        check(helper, key(still.said()).equals("nookcask.machine.tank_holds"), "another liquid in its tank is named, to be drawn off");
        // a cranked machine, as Nookworks' Oil Press, is not stopped by redstone; its tank full is said
        BasketPressBlockEntity press = place(helper, new BlockPos(6, 1, 3), DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get()));
        fill(press, 0, fluid(Liquid.RED_WINE), BasketPressBlockEntity.CAPACITY);
        run(helper, press, 1);
        check(helper, kind(press) == MachineStatus.TANK_FULL, "a press with its tank full: " + kind(press));
        helper.succeed();
    }

    /** What a tank makes goes out beside it, never back up the pipe or tank its must came in by. Real ticks: pushing goes by the clock. */
    private static void feed(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        helper.setBlock(at.north(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        helper.setBlock(at.south(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        ResourceHandler<FluidResource> fromNorth = tank.fluids(Direction.NORTH);
        check(helper, Move.insert(fromNorth, FluidResource.of(fluid(Liquid.RED_MUST)), 250) == 250 && tank.fedAt(Direction.NORTH)
                && !tank.fedAt(Direction.SOUTH), "must comes in from the north tank's side, and the side is marked");
        fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
        helper.runAfterDelay(25, () -> {
            ServerLevel level = helper.getLevel();
            ResourceHandler<FluidResource> north = level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(at.north()), Direction.SOUTH);
            ResourceHandler<FluidResource> south = level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(at.south()), Direction.NORTH);
            check(helper, north != null && south != null, "both copper tanks there");
            check(helper, north.getAmountAsLong(0) == 0, "no wine pushed back into the tank that feeds it");
            check(helper, south.getAmountAsLong(0) > 0, "the wine let out into the other: " + south.getAmountAsLong(0));
            helper.succeed();
        });
    }

    /**
     * A tall machine fed from its upper half on one side still pushes out of its lower half on that side: only the side
     * a line comes in at, at the lower half, is kept clear (the upper's feed once marked the lower's side, and the wine
     * stayed in). Real ticks.
     */
    private static void feedAbove(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        helper.setBlock(at.above().north(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        helper.setBlock(at.north(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        ResourceHandler<FluidResource> upper = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK,
                helper.absolutePos(at.above()), Direction.NORTH);
        check(helper, upper != null && Move.insert(upper, FluidResource.of(fluid(Liquid.RED_MUST)), 250) == 250,
                "must comes in at the upper half's north side");
        check(helper, !tank.fedAt(Direction.NORTH), "the lower half's north side is not marked as fed");
        fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
        helper.runAfterDelay(25, () -> {
            ResourceHandler<FluidResource> below = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK,
                    helper.absolutePos(at.north()), Direction.SOUTH);
            check(helper, below != null && below.getAmountAsLong(0) > 0, "the wine let out of the lower half's north side: "
                    + (below == null ? "no tank" : below.getAmountAsLong(0)));
            helper.succeed();
        });
    }

    /** A samovar standing on a keg keeps its tea for its tap; pipes may draw it. Real ticks. */
    private static void cafePush(GameTestHelper helper) {
        BlockPos keg = new BlockPos(3, 1, 3);
        helper.setBlock(keg, DrinkBar.KEG.get().defaultBlockState());
        SamovarBlockEntity samovar = place(helper, keg.above(), DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        fill(samovar, 1, fluid(Liquid.BLACK_TEA), 1_000);
        helper.runAfterDelay(25, () -> {
            check(helper, held(samovar, 1, fluid(Liquid.BLACK_TEA)) == 1_000, "the samovar keeps its tea: "
                    + samovar.tanks().get(1).amount());
            ResourceHandler<FluidResource> kegTank = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(keg), Direction.UP);
            check(helper, kegTank != null && kegTank.getAmountAsLong(0) == 0, "nothing poured into the keg under it");
            check(helper, Move.extract(samovar.fluids(Direction.DOWN), FluidResource.of(fluid(Liquid.BLACK_TEA)), 250) == 250,
                    "a pipe still draws its tea");
            helper.succeed();
        });
    }

    /**
     * What a kettle or a kiln has done of a batch is marked for saving as it goes on, not only once the batch is done: a chunk
     * that is not marked is not written, neither when it is unloaded nor when the world is closed, and the brew began over.
     */
    private static void workIsSaved(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        List<String> unmarked = new ArrayList<>();

        BrewKettleBlockEntity kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, Fluids.WATER, 2_000);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 4));
        if (!markedAsItWorks(helper, kettle)) {
            unmarked.add("a kettle's brew");
        }

        helper.setBlock(at, Blocks.AIR);
        kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 1, fluid(Liquid.WORT), 1_000);
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 1));
        if (!markedAsItWorks(helper, kettle)) {
            unmarked.add("hops boiled into a kettle's plain wort");
        }

        helper.setBlock(at, Blocks.AIR);
        MaltKilnBlockEntity kiln = place(helper, at, DrinkMachines.MALT_KILN.get(), MaltKilnBlockEntity.class);
        fill(kiln, 0, Fluids.WATER, 1_000);
        kiln.setItem(MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), 4));
        if (!markedAsItWorks(helper, kiln)) {
            unmarked.add("a kiln's malting");
        }

        check(helper, unmarked.isEmpty(), "two seconds of work that would not be saved: " + unmarked);
        helper.succeed();
    }

    /**
     * Whether two seconds more of {@code machine}'s work mark its chunk, counted as saved once the work is begun and the lamp lit
     * (a new block state marks it too). All within one tick, so nothing else marks it meanwhile.
     */
    private static boolean markedAsItWorks(GameTestHelper helper, DrinkMachineBlockEntity machine) {
        run(helper, machine, 1);
        LevelChunk chunk = helper.getLevel().getChunkAt(machine.getBlockPos());
        chunk.tryMarkSaved();
        int begun = machine.done();
        run(helper, machine, 40);
        check(helper, begun == 1 && machine.done() == 41, machine.getBlockState().getBlock() + " works: " + begun + ", then " + machine.done());
        return chunk.isUnsaved();
    }

    /**
     * A fermenter fed from the west, with its way out to the east, copied turned half round as a structure block or /place template
     * sets it down: the copy is fed from the east, and lets its wine out to the west. The side kept as the world's own, the wine went
     * back into the tank that feeds it. Real ticks.
     */
    private static void feedTurned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 1, 1);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        helper.setBlock(at.west(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        helper.setBlock(at.east(), ModBlocks.COPPER_TANK.get().defaultBlockState());
        check(helper, Move.insert(tank.fluids(Direction.WEST), FluidResource.of(fluid(Liquid.RED_MUST)), 250) == 250
                && tank.fedAt(Direction.WEST) && !tank.fedAt(Direction.EAST), "must comes in from the west tank's side, and the side is marked");

        StructureTemplate template = StructureTemplate.createFromWorld(level, helper.absolutePos(at.west()), new Vec3i(3, 2, 1), "?", false, List.of());
        // turned half round it runs from here to the west: the tank that feeds, the fermenter, the tank beyond it
        BlockPos feeding = new BlockPos(5, 1, 5);
        BlockPos corner = helper.absolutePos(feeding);
        template.placeInWorld(level, corner, corner, new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_180), level.getRandom(), Block.UPDATE_CLIENTS);
        FermentationTankBlockEntity copy = helper.getBlockEntity(feeding.west(), FermentationTankBlockEntity.class);
        check(helper, held(copy, 0, fluid(Liquid.RED_MUST)) == 250, "copied with the must in it");
        fill(copy, 1, fluid(Liquid.RED_WINE), 1_000);
        helper.runAfterDelay(25, () -> {
            ResourceHandler<FluidResource> feeds = level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(feeding), Direction.WEST);
            ResourceHandler<FluidResource> takes = level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(feeding.west(2)), Direction.EAST);
            check(helper, feeds != null && takes != null, "both copper tanks copied");
            check(helper, feeds.getAmountAsLong(0) == 0, "no wine pushed back into the tank that feeds it: " + feeds.getAmountAsLong(0));
            check(helper, takes.getAmountAsLong(0) > 0, "the wine let out into the other: " + takes.getAmountAsLong(0));
            check(helper, copy.fedAt(Direction.EAST) && !copy.fedAt(Direction.WEST), "the side it is fed at turned with it");
            helper.succeed();
        });
    }
}
