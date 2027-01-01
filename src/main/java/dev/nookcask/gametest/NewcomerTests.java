package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.compat.jei.InfoPages;
import dev.nookcask.drink.Drinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CrankedMachineBlockEntity;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkVessels;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Drive;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Where somebody new to it got stuck in the game, nothing being at fault (the night of 2026-12-22; mended on the user's word):
 * hops put in late, machines that asked for more with their work done, handles and power nobody pointed at, no first step.
 */
final class NewcomerTests {
    private static final BlockPos AT = new BlockPos(3, 2, 3);

    private NewcomerTests() {}

    static void register() {
        test("newcomer_hops_put_in_late_boil_in_the_wort_there", NewcomerTests::lateHops);
        test("newcomer_a_machine_says_what_is_ready_and_what_takes_it", NewcomerTests::ready);
        test("newcomer_what_is_in_already_is_not_asked_for", NewcomerTests::halfFilled);
        test("newcomer_a_handle_is_pointed_at_until_it_turns", NewcomerTests::handles);
        test("newcomer_a_handle_is_found_where_it_is_seen", NewcomerTests::handleAimed);
        test("newcomer_the_bucket_just_emptied_turns_the_handle", NewcomerTests::handleByBucket);
        test("newcomer_the_espresso_machine_says_the_next_thing_to_do", NewcomerTests::espresso);
        test("newcomer_the_first_steps_are_advancements", NewcomerTests::firstSteps);
        test("newcomer_a_bottled_drink_has_its_uses_in_jei", NewcomerTests::bottled);
        test("newcomer_milk_is_named_as_vanilla_names_it", NewcomerTests::milk);
        test("newcomer_nobody_is_sent_to_a_handle_that_is_not_drawn", NewcomerTests::handleNotDrawn);
        test("newcomer_the_bottler_counts_what_it_can_fill", NewcomerTests::bottlesCounted);
        test("newcomer_whatever_the_sifter_gives_to_plant_is_the_first_step", NewcomerTests::anythingToPlant);
        test("newcomer_no_campfire_smoke_comes_up_through_a_machine", NewcomerTests::noSmoke);
        test("newcomer_a_hopper_under_a_kiln_lets_the_heat_up_and_takes_the_malt", NewcomerTests::hopperBetween);
    }

    /** "The fire is there, so nothing can stand under it": a hopper can, over a campfire as over a furnace (the flame's tooltip says so). */
    private static void hopperBetween(GameTestHelper helper) {
        for (Block fire : List.of(Blocks.CAMPFIRE, Blocks.FURNACE)) {
            for (boolean lit : new boolean[] {false, true}) {
                helper.setBlock(AT.below(2), fire.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, lit));
                helper.setBlock(AT.below(), Blocks.AIR);
                helper.setBlock(AT.below(), Blocks.HOPPER);
                MaltKilnBlockEntity kiln = place(helper, DrinkMachines.MALT_KILN.get(), MaltKilnBlockEntity.class);
                kiln.setItem(MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get()));
                fill(kiln, 0, Fluids.WATER, 1_000);
                run(helper, kiln, 200);
                var hopper = helper.getBlockEntity(AT.below(), net.minecraft.world.level.block.entity.HopperBlockEntity.class);
                boolean drew = net.minecraft.world.level.block.entity.HopperBlockEntity.suckInItems(helper.getLevel(), hopper);
                check(helper, drew == lit && hopper.getItem(0).is(DrinkMachines.MALT.get()) == lit, fire + (lit ? " lit" : " out") + ": the hopper holds " + hopper.getItem(0) + ", the kiln says " + kiln.said());
            }
        }
        helper.succeed();
    }

    /** A bucket and a quarter of plain wort: a handful of hops is too little, two boil it all, as long as its brews would have. */
    private static void lateHops(GameTestHelper helper) {
        BrewKettleBlockEntity kettle = place(helper, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, Fluids.WATER, 1_500);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 6));
        helper.setBlock(AT.below(), Blocks.MAGMA_BLOCK);
        run(helper, kettle, 120 * 5 + 30);
        check(helper, held(kettle, 1, Liquid.WORT) == 1_250 && kettle.done() == 30, "plain wort first: " + kettle.tanks().get(1).amount());
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
        run(helper, kettle, 10);
        check(helper, key(kettle).equals("nookcask.brew_kettle.more_hops") && args(kettle.said()).equals(List.of(1))
                && dev.nookworks.machine.MachineAlerts.statusOf(kettle) == MachineStatus.NO_REAGENT, "a handful is a bucket's: " + kettle.said());
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 3));
        run(helper, kettle, 80 * 5 - 1);
        check(helper, key(kettle).equals("nookcask.brew_kettle.boiling") && held(kettle, 1, Liquid.WORT) == 1_250 && kettle.all() == 400
                && dev.nookworks.machine.MachineAlerts.statusOf(kettle) == MachineStatus.RUNNING, "they boil in it: " + kettle.said());
        run(helper, kettle, 1);
        check(helper, held(kettle, 1, Liquid.HOPPED_WORT) == 1_250 && kettle.getItem(BrewKettleBlockEntity.HOPS).getCount() == 1,
                "all of it hopped, for two handfuls: " + kettle.tanks().get(1).amount() + ", " + kettle.getItem(BrewKettleBlockEntity.HOPS));
        check(helper, kettle.done() == 30 && kettle.getItem(BrewKettleBlockEntity.GRAIN).getCount() == 1, "the mash under way stands where it was");
        // the three quarters of a bucket those hops still season take the last brew
        run(helper, kettle, 120 + 80 - 30);
        check(helper, held(kettle, 1, Liquid.HOPPED_WORT) == 1_500 && kettle.getItem(BrewKettleBlockEntity.HOPS).getCount() == 1, "and it goes on hopped");
        // taken out again before the boil is done: plain wort still, and no hops lost; and nothing without a fire
        BrewKettleBlockEntity again = place(helper, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(again, 1, fluid(Liquid.WORT), 500);
        again.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
        run(helper, again, 100);
        again.setItem(BrewKettleBlockEntity.HOPS, ItemStack.EMPTY);
        again.takenByHand(BrewKettleBlockEntity.HOPS);
        run(helper, again, 200);
        check(helper, held(again, 1, Liquid.WORT) == 500 && again.done() == 0, "taken out, the wort is plain: " + again.tanks().get(1).fluid());
        again.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
        helper.setBlock(AT.below(), Blocks.STONE);
        run(helper, again, 200);
        check(helper, held(again, 1, Liquid.WORT) == 500 && key(again).equals("nookcask.machine.no_heat"), "no fire, no boil: " + again.said());
        helper.succeed();
    }

    /** Each machine with its work done and something of a glass, a bottle or a bucket made; with less than that, it asks for more as before. */
    private static void ready(GameTestHelper helper) {
        says(helper, DrinkMachines.FERMENTATION_TANK.get(), 1, Liquid.RED_WINE, 250, "nookcask.machine.ready.glass");
        says(helper, DrinkMachines.FERMENTATION_TANK.get(), 1, Liquid.WASH, 1_000, "nookcask.machine.ready.bucket");
        says(helper, DrinkMachines.FERMENTATION_TANK.get(), 1, Liquid.WASH, 999, "nookcask.fermentation_tank.idle");
        says(helper, DrinkMachines.POT_STILL.get(), 1, Liquid.NEW_MAKE, 1_000, "nookcask.machine.ready.bucket");
        says(helper, DrinkMachines.CHARCOAL_FILTER.get(), 1, Liquid.VODKA, 250, "nookcask.machine.ready.bottle");
        says(helper, DrinkMachines.OAK_CASK.get(), 0, Liquid.WHISKY, 750, "nookcask.machine.ready.bottle");
        says(helper, DrinkMachines.OAK_CASK.get(), 0, Liquid.WHISKY, 100, "nookcask.oak_cask.ready");
        says(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), 0, Liquid.RED_MUST, 1_000, "nookcask.machine.ready.bucket");
        says(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), 0, Liquid.RED_MUST, 750, "nookcask.crusher_destemmer.idle");
        says(helper, DrinkMachines.BASKET_PRESS.get(), 0, Liquid.RED_WINE, 250, "nookcask.machine.ready.bottle");
        says(helper, DrinkMachines.BASKET_PRESS.get(), 0, Liquid.GRAPE_JUICE, 1_000, "nookcask.machine.ready.bucket");
        says(helper, DrinkMachines.BREW_KETTLE.get(), 1, Liquid.WORT, 1_000, "nookcask.machine.ready.bucket");
        // a cupful of wash left over in the still is no work: what it has made is said
        DrinkMachineBlockEntity still = place(helper, DrinkMachines.POT_STILL.get(), DrinkMachineBlockEntity.class);
        fill(still, 0, fluid(Liquid.WASH), 250);
        fill(still, 1, fluid(Liquid.NEW_MAKE), 1_000);
        check(helper, key(still).equals("nookcask.machine.ready.bucket") && args(still.said()).get(1).equals(Decimals.grouped(1_000)), "with a remnant in: " + still.said());
        // things
        holds(helper, DrinkMachines.MALT_KILN.get(), MaltKilnBlockEntity.OUTPUT, DrinkMachines.MALT.get());
        holds(helper, DrinkCafe.TEA_ROLLER.get(), TeaRollerBlockEntity.OUTPUT, DrinkCafe.ROLLED_TEA_LEAVES.get());
        holds(helper, DrinkCafe.COFFEE_ROASTER.get(), CoffeeRoasterBlockEntity.OUTPUT, DrinkCafe.ROASTED_COFFEE_BEANS.get());
        holds(helper, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.OUTPUT, DrinkBottling.BOTTLED_BEER.get());
        holds(helper, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.POMACE, DrinkMachines.FERMENTED_POMACE.get());
        helper.succeed();
    }

    private static void says(GameTestHelper helper, DrinkMachineBlock block, int tank, Liquid liquid, int amount, String key) {
        DrinkMachineBlockEntity machine = place(helper, block, DrinkMachineBlockEntity.class);
        fill(machine, tank, fluid(liquid), amount);
        check(helper, key(machine).equals(key), block + " with " + amount + " of " + liquid + ": " + key(machine) + ", not " + key);
    }

    private static void holds(GameTestHelper helper, DrinkMachineBlock block, int slot, Item made) {
        DrinkMachineBlockEntity machine = place(helper, block, DrinkMachineBlockEntity.class);
        machine.setItem(slot, new ItemStack(made, 3));
        check(helper, key(machine).equals("nookcask.machine.ready.items") && args(machine.said()).get(1).equals(3), block + ": " + machine.said());
    }

    private static void halfFilled(GameTestHelper helper) {
        for (boolean water : new boolean[] {false, true}) {
            DrinkMachineBlockEntity samovar = place(helper, DrinkCafe.SAMOVAR.get(), DrinkMachineBlockEntity.class);
            DrinkMachineBlockEntity[] all = {samovar, null, null};
            fill(samovar, 0, Fluids.WATER, water ? 1_000 : 0);
            check(helper, key(samovar).equals(water ? "nookcask.samovar.no_leaves" : "nookcask.samovar.idle"), "the Samovar: " + samovar.said());
            all[1] = place(helper, DrinkMachines.MALT_KILN.get(), DrinkMachineBlockEntity.class);
            fill(all[1], 0, Fluids.WATER, water ? 1_000 : 0);
            check(helper, key(all[1]).equals(water ? "nookcask.malt_kiln.no_barley" : "nookcask.malt_kiln.idle"), "the kiln: " + all[1].said());
            all[2] = place(helper, DrinkMachines.BREW_KETTLE.get(), DrinkMachineBlockEntity.class);
            fill(all[2], 0, Fluids.WATER, water ? 1_000 : 0);
            check(helper, key(all[2]).equals(water ? "nookcask.brew_kettle.no_grist" : "nookcask.brew_kettle.idle"), "the kettle: " + all[2].said());
        }
        DrinkMachineBlockEntity samovar = place(helper, DrinkCafe.SAMOVAR.get(), DrinkMachineBlockEntity.class);
        samovar.setItem(SamovarBlockEntity.FUEL, new ItemStack(net.minecraft.world.item.Items.CHARCOAL));
        check(helper, key(samovar).equals("nookcask.samovar.no_leaves"), "with fuel in it: " + samovar.said());
        helper.succeed();
    }

    /** Where the handle is, until somebody turns it; then the turns; and nothing of it with a drive there. */
    private static void handles(GameTestHelper helper) {
        CrankedMachineBlockEntity crusher = place(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), CrankedMachineBlockEntity.class);
        crusher.setItem(0, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 4));
        check(helper, key(crusher).equals("nookcask.machine.turn_side"), "nobody has turned it: " + crusher.said());
        for (int turn = 0; turn < 4; turn++) { // the last one ends a bunch: it is not told all over again
            crusher.turn(helper.getLevel());
            check(helper, key(crusher).equals("nookcask.machine.turns"), "turned, its turns: " + crusher.said());
        }
        check(helper, crusher.getItem(0).getCount() == 3, "a bunch crushed");
        BasketPressBlockEntity press = place(helper, DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkCrops.CHARDONNAY.grapes().get(), 4));
        check(helper, key(press).equals("nookcask.machine.turn_top"), "the press has its bar on top: " + press.said());
        crusher = place(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), CrankedMachineBlockEntity.class);
        crusher.setItem(0, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 4));
        BlockPos abs = helper.absolutePos(AT);
        helper.getLevel().setBlock(abs, crusher.getBlockState().setValue(Drive.PROPERTY, Drive.EAST), Block.UPDATE_CLIENTS);
        check(helper, key((DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(abs)).equals("nookcask.machine.turns"), "with a drive there, no word of a hand");
        helper.succeed();
    }

    /**
     * Looked at from the front, over its middle and from a step to either side, a hand-turned machine's handle is clicked where it is
     * drawn, whichever way the machine faces; nobody walks into it, and with a drive in its place there is none.
     */
    /**
     * A bucket of wine poured into the Bottler, and the empty bucket still in the hand that goes to its handle: it took the wine out
     * again (2026-12-25). The handle turns; from anywhere else the bucket has the wine back. What a machine has made is drawn at its
     * handle too, its work done or not, and a full bucket with nowhere to go turns it as well.
     */
    private static void handleByBucket(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        helper.setBlock(AT, DrinkBottling.BOTTLER.get());
        BottlerBlockEntity bottler = helper.getBlockEntity(AT, BottlerBlockEntity.class);
        bottler.setItem(BottlerBlockEntity.BOTTLES, new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 4));
        bottler.setItem(BottlerBlockEntity.CLOSURES, new ItemStack(DrinkBottling.CORK.get(), 4));
        Item wine = DrinkLiquids.of(Liquid.WHITE_WINE).bucket().get();
        var reservoir = bottler.tanks().getFirst();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wine));
        atHandle(helper, player);
        check(helper, reservoir.amount() == 1_000 && bottler.done() == 0 && player.getMainHandItem().is(Items.BUCKET), "nothing to turn it for: the wine goes in");
        atHandle(helper, player);
        check(helper, reservoir.amount() == 1_000 && bottler.done() == 1 && player.getMainHandItem().is(Items.BUCKET),
                "the bucket in hand, the handle turns: " + bottler.done() + ", " + reservoir.amount() + " mB, " + player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkLiquids.of(Liquid.BEER).bucket().get()));
        atHandle(helper, player);
        check(helper, bottler.done() == 2 && !player.getMainHandItem().is(Items.BUCKET), "beer, which does not go in with the wine: it turns: " + bottler.done());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        BlockPos abs = helper.absolutePos(AT);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.4, 1, 0.5), Direction.UP, abs, false));
        check(helper, reservoir.amount() == 0 && player.getMainHandItem().is(wine), "from its top, the bucket has the wine back: " + reservoir.amount());

        helper.setBlock(AT, DrinkMachines.CRUSHER_DESTEMMER.get());
        DrinkMachineBlockEntity crusher = helper.getBlockEntity(AT, DrinkMachineBlockEntity.class);
        crusher.giveIn(new ItemStack(DrinkCrops.MERLOT.grapes().get(), 8));
        var must = crusher.tanks().getFirst();
        Tanks.set(must.handler(), DrinkLiquids.fluid(Liquid.RED_MUST), 750);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        atHandle(helper, player);
        check(helper, crusher.done() == 1 && must.amount() == 750, "too little must for a bucket, and grapes to crush: it turns: " + crusher.done());
        Tanks.set(must.handler(), DrinkLiquids.fluid(Liquid.RED_MUST), 1_250);
        atHandle(helper, player);
        check(helper, must.amount() == 250 && crusher.done() == 1, "a bucket's worth made is drawn at the handle too: " + must.amount());
        helper.succeed();
    }

    /** A click with whatever is in hand on the handle of the machine at {@link #AT}, facing north: on its east side. */
    private static void atHandle(GameTestHelper helper, ServerPlayer player) {
        BlockPos abs = helper.absolutePos(AT);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(abs).add(15.5 / 16, 0.5, 0.5), Direction.EAST, abs, false));
    }

    private static void handleAimed(GameTestHelper helper) {
        for (DrinkMachineBlock block : List.of(DrinkMachines.CRUSHER_DESTEMMER.get(), DrinkMachines.BASKET_PRESS.get(), DrinkCafe.TEA_ROLLER.get(),
                DrinkCafe.COFFEE_ROASTER.get(), DrinkBottling.BOTTLER.get())) {
            boolean top = block == DrinkMachines.BASKET_PRESS.get();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                place(helper, block, DrinkMachineBlockEntity.class);
                BlockPos abs = helper.absolutePos(AT);
                BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, facing);
                helper.getLevel().setBlockAndUpdate(abs, state);
                for (double x : new double[] {0.5, 1.5, -0.5}) {
                    // facing north: eyes two blocks before it, the handle at its side (east) or the end of the bar on top
                    Vec3 eye = at(abs, facing, x, 1.62, -1.8);
                    Vec3 handle = top ? at(abs, facing, 0.94, 0.9, 0.5) : at(abs, facing, 1.02, 0.5, 0.3);
                    BlockHitResult hit = helper.getLevel().clip(new ClipContext(eye, eye.add(handle.subtract(eye).scale(1.3)), ClipContext.Block.OUTLINE,
                            ClipContext.Fluid.NONE, CollisionContext.empty()));
                    var part = DrinkGameTests.on(hit, abs) ? block.partAt(abs, state, hit.getLocation()) : null;
                    check(helper, part != null && part.use() == DrinkMachineBlock.Use.HANDLE, block + " facing " + facing + ", seen from " + x + ": "
                            + hit.getBlockPos().subtract(abs) + " " + part);
                }
                var walked = state.getCollisionShape(helper.getLevel(), abs).bounds();
                check(helper, walked.minX >= 0 && walked.maxX <= 1 && walked.minZ >= 0 && walked.maxZ <= 1, block + " is walked into beyond its block: " + walked);
            }
            BlockState driven = block.defaultBlockState().setValue(Drive.PROPERTY, top ? Drive.UP : Drive.EAST);
            check(helper, driven.getShape(helper.getLevel(), helper.absolutePos(AT)).bounds().equals(block.body(driven).bounds()), block + " driven has no handle for a hand");
        }
        helper.succeed();
    }

    /** The place {@code x}, {@code y}, {@code z} of a block facing north, in one that faces {@code facing}. */
    private static Vec3 at(BlockPos pos, Direction facing, double x, double y, double z) {
        double[] turned = dev.nookcask.machine.Shapes.point(facing, x, z);
        return new Vec3(pos.getX() + turned[0], pos.getY() + y, pos.getZ() + turned[1]);
    }

    /** No power and no cable, a cable with none in it, a cup to set, then the button. */
    private static void espresso(GameTestHelper helper) {
        CoffeeMachineBlockEntity machine = place(helper, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 2));
        fill(machine, 0, Fluids.WATER, 1_000);
        List<String> said = new ArrayList<>();
        said.add(key(machine));
        helper.setBlock(AT.east(), ModBlocks.ENERGY_CABLE.get());
        said.add(key(machine));
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        said.add(key(machine));
        machine.setItem(CoffeeMachineBlockEntity.CUP, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()));
        run(helper, machine, 12);
        said.add(key(machine));
        machine.setItem(CoffeeMachineBlockEntity.CUP, ItemStack.EMPTY);
        fill(machine, 1, fluid(Liquid.COFFEE), 500);
        said.add(key(machine));
        check(helper, said.equals(List.of("nookcask.cafe.no_cable", "nookcask.cafe.no_power", "nookcask.cafe.no_cup", "nookcask.coffee_machine.ready",
                "nookcask.coffee_machine.has_coffee")), "one thing after another: " + said);
        helper.succeed();
    }

    /** The tab is there, each of its five after the one before it; a cutting, a bunch of grapes, a glass drunk and two clinked give theirs. */
    private static void firstSteps(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        String before = null;
        for (String step : List.of("root", "seedling", "harvest", "first_drink", "cheers")) {
            var advancement = advancement(helper, step);
            String parent = advancement.value().parent().map(id -> id.getPath()).orElse(null);
            check(helper, java.util.Objects.equals(parent, before) && advancement.value().display().isPresent(), step + " comes after " + parent);
            check(helper, !player.getAdvancements().getOrStartProgress(advancement).isDone(), step + " is not done to begin with");
            before = step;
        }
        gets(player, new ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE));
        check(helper, done(helper, player, "root") && !done(helper, player, "seedling"), "the tab opens with a crafting table");
        gets(player, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.cutting().get()));
        check(helper, done(helper, player, "seedling") && !done(helper, player, "harvest"), "a cutting is the first step");
        gets(player, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get()));
        check(helper, done(helper, player, "harvest") && !done(helper, player, "first_drink"), "then a bunch of grapes");
        Drinks.sip(player, Liquid.RED_WINE);
        check(helper, done(helper, player, "first_drink") && !done(helper, player, "cheers"), "then a glass of it");
        CheersTests.clinked(helper, player);
        check(helper, done(helper, player, "cheers"), "then one clinked with somebody's");
        helper.succeed();
    }

    private static void gets(ServerPlayer player, ItemStack stack) {
        player.getInventory().setItem(player.getInventory().getFreeSlot(), stack);
        net.minecraft.advancements.triggers.CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
    }

    private static net.minecraft.advancements.AdvancementHolder advancement(GameTestHelper helper, String step) {
        var advancement = helper.getLevel().getServer().getAdvancements().get(NookCask.id(step));
        check(helper, advancement != null, "no advancement " + step);
        return advancement;
    }

    private static boolean done(GameTestHelper helper, ServerPlayer player, String step) {
        return player.getAdvancements().getOrStartProgress(advancement(helper, step)).isDone();
    }

    private static void bottled(GameTestHelper helper) {
        Set<Item> told = new HashSet<>();
        InfoPages.each((item, text) -> {
            if (key(text).equals("jei.nookcask.info.bottled")) {
                told.add(item.asItem());
            }
        });
        DrinkBottling.bottled().forEach(bottle -> check(helper, told.contains(bottle.get()), "no page on " + bottle));
        check(helper, told.contains(DrinkLiquids.of(Liquid.RED_WINE).bottle().get()) && told.size() == 13, "the five bottled and the eight glass bottles: " + told);
        helper.succeed();
    }

    /** ミルク as vanilla's ミルク入りバケツ, 鮮奶 as its 鮮奶桶: no other word for it in either. */
    private static void milk(GameTestHelper helper) {
        check(helper, !lang("ja_jp").contains("牛乳") && lang("ja_jp").contains("ミルク入りガラス瓶"), "milk is ミルク in Japanese");
        check(helper, !lang("zh_tw").contains("牛奶") && lang("zh_tw").contains("鮮奶"), "milk is 鮮奶 in Traditional Chinese");
        helper.succeed();
    }

    private static String lang(String code) {
        try (var in = new InputStreamReader(NewcomerTests.class.getResourceAsStream("/assets/nookcask/lang/" + code + ".json"), StandardCharsets.UTF_8)) {
            StringBuilder all = new StringBuilder();
            in.transferTo(new java.io.StringWriter() {
                @Override
                public void write(char[] from, int off, int len) {
                    all.append(from, off, len);
                }
            });
            return all.toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- helpers ----

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    private static <T extends DrinkMachineBlockEntity> T place(GameTestHelper helper, Block block, Class<T> type) {
        helper.setBlock(AT.above(), Blocks.AIR);
        helper.setBlock(AT, Blocks.AIR);
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(AT, state);
        if (block instanceof TallMachineBlock) {
            helper.setBlock(AT.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        }
        return type.cast(helper.getLevel().getBlockEntity(helper.absolutePos(AT)));
    }

    private static void fill(DrinkMachineBlockEntity machine, int tank, Fluid fluid, int amount) {
        Tanks.set(machine.tanks().get(tank).handler(), fluid, amount);
    }

    private static int held(DrinkMachineBlockEntity machine, int tank, Liquid liquid) {
        return machine.tanks().get(tank).fluid() == fluid(liquid) ? machine.tanks().get(tank).amount() : 0;
    }

    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    private static String key(DrinkMachineBlockEntity machine) {
        return key(machine.said());
    }

    private static String key(Component said) {
        return said.getContents() instanceof TranslatableContents text ? text.getKey() : said.getString();
    }

    private static List<Object> args(Component said) {
        return said.getContents() instanceof TranslatableContents text ? List.of(text.getArgs()) : List.of();
    }

    /** Of two litres of beer, three bottles and four caps a Bottler makes three bottles, and says so, not the eight the beer would fill. */
    private static void bottlesCounted(GameTestHelper helper) {
        var bottler = place(helper, dev.nookcask.registry.DrinkBottling.BOTTLER.get(), dev.nookcask.bottling.BottlerBlockEntity.class);
        dev.nookworks.fluid.Tanks.set(bottler.tanks().getFirst().handler(), dev.nookcask.registry.DrinkLiquids.fluid(Liquid.BEER), 2_000);
        bottler.setItem(dev.nookcask.bottling.BottlerBlockEntity.BOTTLES, new ItemStack(dev.nookcask.registry.DrinkBottling.EMPTY_BEER_BOTTLE.get(), 3));
        bottler.setItem(dev.nookcask.bottling.BottlerBlockEntity.CLOSURES, new ItemStack(dev.nookcask.registry.DrinkBottling.CROWN_CAP.get(), 4));
        bottler.turn(helper.getLevel());
        for (int left : new int[] {3, 2, 1}) {
            check(helper, key(bottler).equals("nookcask.machine.turns") && args(bottler.said()).get(1).equals(left), left + " to come: " + bottler.said());
            bottler.turn(helper.getLevel());
            bottler.turn(helper.getLevel());
            if (left > 1) {
                bottler.turn(helper.getLevel());
            }
        }
        check(helper, bottler.getItem(dev.nookcask.bottling.BottlerBlockEntity.OUTPUT).getCount() == 3 && !key(bottler).equals("nookcask.machine.turns"),
                "three bottles made, and no more to come: " + bottler.said());
        helper.succeed();
    }

    /** A pipe stands where its handle goes round: none is drawn, nobody is sent to look for it, and the pipe is named. */
    private static void handleNotDrawn(GameTestHelper helper) {
        CrankedMachineBlockEntity crusher = place(helper, DrinkMachines.CRUSHER_DESTEMMER.get(), CrankedMachineBlockEntity.class);
        crusher.setItem(0, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 4));
        BlockPos abs = helper.absolutePos(AT);
        helper.getLevel().setBlock(abs, crusher.getBlockState().setValue(dev.nookworks.fluid.PipePorts.PORTS.get(Direction.EAST), true),
                Block.UPDATE_CLIENTS);
        DrinkMachineBlockEntity piped = (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(abs);
        check(helper, DrinkMachines.CRUSHER_DESTEMMER.get().handlePiped(piped.getBlockState()), "a pipe at its handle's side: " + piped.getBlockState());
        check(helper, key(piped).equals("nookcask.machine.handle_piped"), "its handle is not drawn, and it says: " + piped.said());
        helper.succeed();
    }

    /**
     * A campfire's column of smoke came up through the machine on it and hid the front, and the cup there: under every machine of ours it is
     * still, as under Nookworks' pots on their Grill, and under a Teapot; under a counter, or nothing, it smokes. Seen from the dice the smoke is
     * thrown with.
     */
    private static void noSmoke(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos fire = helper.absolutePos(AT.below());
        helper.setBlock(AT.below(), Blocks.CAMPFIRE);
        List<String> wrong = new ArrayList<>();
        for (var entry : dev.nookcask.registry.DrinkRegistries.BLOCKS.getEntries()) {
            boolean machine = entry.get() instanceof DrinkMachineBlock || entry.get() == dev.nookcask.registry.DrinkBar.TEAPOT.get();
            if (!machine && entry.get() != dev.nookcask.registry.DrinkBar.COUNTERS.get("oak").get()) {
                continue;
            }
            level.setBlock(fire.above(), entry.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (smokes(level, fire) == machine) {
                wrong.add(entry.getId().getPath());
            }
        }
        level.setBlock(fire.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        check(helper, smokes(level, fire), "a bare campfire smokes");
        check(helper, wrong.isEmpty(), "smoke where there should be none, or none where there should be: " + wrong);
        helper.succeed();
    }

    /** Whether the campfire at {@code fire} throws any smoke: the level's dice are thrown for it, or they are not. */
    private static boolean smokes(ServerLevel level, BlockPos fire) {
        level.getRandom().setSeed(7);
        long still = level.getRandom().nextLong();
        level.getRandom().setSeed(7);
        CampfireBlock.makeParticles(level, fire, false, false);
        return level.getRandom().nextLong() != still;
    }

    /** Each of the eight plants a Sifter finds, in a new player's inventory, gives "It Starts in the Sifter". */
    private static void anythingToPlant(GameTestHelper helper) {
        List<String> passed = new ArrayList<>();
        for (Item found : List.<Item>of(DrinkCrops.MERLOT.cutting().get(), DrinkCrops.CABERNET_SAUVIGNON.cutting().get(),
                DrinkCrops.CHARDONNAY.cutting().get(), DrinkCrops.BARLEY_SEEDS.get(), DrinkCrops.HOP_RHIZOME.get(), DrinkCrops.TEA_SEEDS.get(),
                DrinkCrops.COFFEE_SEEDLING.get(), DrinkCrops.CORK_OAK_SAPLING_ITEM.get())) {
            ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
            gets(player, new ItemStack(found));
            if (!done(helper, player, "seedling")) {
                passed.add(found.toString());
            }
        }
        check(helper, passed.isEmpty(), "found in the Sifter, planted, and not counted: " + passed);
        helper.succeed();
    }
}
