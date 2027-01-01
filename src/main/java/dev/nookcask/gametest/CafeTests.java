package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.DrinkRecipes.Turning;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.cooking.HandWork;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import dev.nookworks.rope.Drying;
import dev.nookworks.rope.HungItemEntity;
import dev.nookworks.rope.RopeHanging;
import dev.nookworks.rope.RopeKnotEntity;
import dev.nookworks.rope.RopeSpans;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * The café's machines (the user, 2026-12-08: 紅茶、コーヒー、ココアのお店と機材): the roaster roasts only over heat and by
 * turns of its crank; the Espresso Machine brews only with power, water and coffee, into the cup set under its spout, by
 * its button, or by a redstone pulse, with no cup there into its tank; the Samovar brews only while its fire burns, and
 * fills the cup set under its tap; the Cocoa Pot needs milk, cocoa, sugar and heat, and a milk bucket pours into it; the Hand
 * Quern's and the drying lines' new entries are read; each machine drops itself, keeping its liquids.
 * The coffee cherries and tea leaves are the plants' part's (their tags), so the machines here are worked from the next
 * step on.
 */
final class CafeTests {
    private CafeTests() {}

    static void register() {
        test("cafe_a_hopper_lays_no_more_on_a_tea_tray_than_it_holds", CafeTests::trayFedByHopper);
        test("cafe_roaster_roasts_over_heat_by_turns", CafeTests::roaster);
        test("cafe_espresso_serves_the_cup_set_in_it_by_its_button", CafeTests::espresso);
        test("cafe_espresso_by_redstone_brews_into_its_tank", CafeTests::espressoPulse);
        test("cafe_a_stack_of_cups_is_served_one_after_another", CafeTests::cupAfterCup);
        test("cafe_black_tea_is_rolled_oxidized_and_fired", CafeTests::blackTea);
        test("cafe_leaves_added_to_a_tray_take_it_back_by_their_share", CafeTests::trayShares);
        test("cafe_a_teapot_over_heat_steeps_tea", CafeTests::teapotSteeps);
        test("cafe_hoppers_set_cups_in_and_take_full_ones_out", CafeTests::cupsByHopper);
        test("cafe_espresso_holding_a_cup_changes_nothing_while_it_waits", CafeTests::espressoWaits);
        test("cafe_samovar_brews_while_it_burns_and_pours", CafeTests::samovar);
        test("cafe_a_teapot_is_filled_at_the_samovar", CafeTests::teapot);
        test("cafe_cocoa_pot_needs_milk_cocoa_sugar_and_heat", CafeTests::cocoa);
        test("cafe_milk_bucket_pours_into_the_cocoa_pot", CafeTests::milkBucket);
        test("cafe_a_fish_in_its_bucket_is_not_poured_in_as_water", CafeTests::fishBucket);
        test("cafe_quern_and_drying_lines_know_the_new_goods", CafeTests::nookworksTables);
        test("cafe_cherries_and_tea_leaves_hang_on_a_rope_and_dry", CafeTests::dryOnRope);
        test("cafe_machines_drop_themselves_with_what_they_hold", CafeTests::drops);
        test("cafe_a_full_cup_stays_when_the_body_over_it_is_clicked", CafeTests::bodyOverCup);
        test("cafe_an_empty_bucket_takes_what_was_made_or_nothing", CafeTests::bucketTakesMade);
        test("cafe_what_pours_says_the_cup_first_then_what_it_has", CafeTests::saysCupFirst);
    }

    /**
     * A full cup in the Espresso Machine, its body clicked over the spout, where one opens a screen: the screen opens, the
     * cup stays. Clicked on the cup, it comes up into the hand.
     */
    private static void bodyOverCup(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        ServerPlayer player = barista(helper);
        CoffeeMachineBlockEntity machine = place(helper, at, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        machine.setItem(CoffeeMachineBlockEntity.CUP, HandDrinks.filled(new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()), fluid(Liquid.COFFEE)));
        run(helper, machine, SET);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(helper, player, at, 8, 11, 7, Direction.NORTH);
        check(helper, machine.cups().full() && player.getMainHandItem().isEmpty() && player.containerMenu instanceof dev.nookcask.machine.DrinkMenu,
                "the body over the spout opens the screen and leaves the cup");
        player.containerMenu = player.inventoryMenu;
        click(helper, player, at, 8, 4, 3, Direction.NORTH);
        check(helper, HandDrinks.in(player.getMainHandItem()) == fluid(Liquid.COFFEE), "the cup itself comes up into the hand");
        helper.succeed();
    }

    /**
     * A cup of coffee made and a bucket of water given: an empty bucket takes neither - too little coffee, and the water
     * not while coffee is there; with the coffee drawn into a cup, the water can be taken back.
     */
    private static void bucketTakesMade(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        ServerPlayer player = barista(helper);
        CoffeeMachineBlockEntity machine = place(helper, at, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        Tanks.set(machine.tanks().get(0).handler(), Fluids.WATER, 1_500);
        Tanks.set(machine.tanks().get(1).handler(), fluid(Liquid.COFFEE), CupStand.CUP);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        click(helper, player, at, 8, 11, 7, Direction.NORTH);
        check(helper, player.getMainHandItem().is(Items.BUCKET) && machine.tanks().get(0).amount() == 1_500,
                "too little coffee: the bucket stays empty, the water in: " + player.getMainHandItem());
        Tanks.set(machine.tanks().get(1).handler(), Fluids.EMPTY, 0);
        click(helper, player, at, 8, 11, 7, Direction.NORTH);
        check(helper, player.getMainHandItem().is(Items.WATER_BUCKET) && machine.tanks().get(0).amount() == 500,
                "nothing made, the water given is taken back: " + player.getMainHandItem());
        helper.succeed();
    }

    /** A Samovar with leaves to brew and no water, a full cup in it: it says the cup is full, then that it has tea. */
    private static void saysCupFirst(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        samovar.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get()));
        Tanks.set(samovar.tanks().get(1).handler(), fluid(Liquid.BLACK_TEA), 500);
        samovar.setItem(SamovarBlockEntity.CUP, HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), fluid(Liquid.BLACK_TEA)));
        run(helper, samovar, SET);
        check(helper, key(samovar.said()).equals("nookcask.cafe.cup_full"), "a full cup first: " + samovar.said());
        samovar.setItem(SamovarBlockEntity.CUP, ItemStack.EMPTY);
        run(helper, samovar, 1);
        check(helper, key(samovar.said()).equals("nookcask.samovar.has_tea"), "then the tea it has: " + samovar.said());
        samovar.setItem(SamovarBlockEntity.LEAVES, ItemStack.EMPTY);
        Tanks.set(samovar.tanks().get(1).handler(), Fluids.EMPTY, 0);
        check(helper, key(samovar.said()).equals("nookcask.samovar.idle"), "with nothing, what it wants: " + samovar.said());
        helper.succeed();
    }

    private static String key(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words ? words.getKey() : said.getString();
    }

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    private static <T extends DrinkMachineBlockEntity> T place(GameTestHelper helper, BlockPos at, Block block, Class<T> type) {
        helper.setBlock(at, block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        return type.cast(helper.getLevel().getBlockEntity(helper.absolutePos(at)));
    }

    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int n) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < n; i++) {
            DrinkMachineBlockEntity.serverTick(level, machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    private static int held(DrinkMachineBlockEntity machine, int tank, Fluid fluid) {
        DrinkMachineBlockEntity.Tank t = machine.tanks().get(tank);
        return t.fluid() == fluid ? t.amount() : 0;
    }

    private static void turn(GameTestHelper helper, DrinkMachineBlockEntity machine, int n) {
        for (int i = 0; i < n; i++) {
            ((Crankable) machine).turn(helper.getLevel());
        }
    }

    private static void roaster(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        CoffeeRoasterBlockEntity roaster = place(helper, at, DrinkCafe.COFFEE_ROASTER.get(), CoffeeRoasterBlockEntity.class);
        check(helper, !roaster.wantsTurn(), "an empty roaster wants no turn");
        ItemStack green = new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 2);
        check(helper, roaster.takes(green) && !roaster.takes(new ItemStack(Items.WHEAT)), "green beans go in, wheat does not");
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, green);
        check(helper, !roaster.wantsTurn(), "cold, it wants no turn");
        turn(helper, roaster, 30);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.OUTPUT).isEmpty(), "with no heat under it, turning roasts nothing");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        check(helper, roaster.wantsTurn(), "over heat, with beans in it, it wants turning");
        Turning coffee = DrinkRecipes.of(DrinkRecipes.ROASTING, green);
        check(helper, coffee != null && coffee.turns() > 1, "green beans roast by the roasting table");
        turn(helper, roaster, coffee.turns() - 1);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.OUTPUT).isEmpty(), "a bean takes its turns: " + coffee.turns());
        turn(helper, roaster, 1);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.OUTPUT).is(DrinkCafe.ROASTED_COFFEE_BEANS.get()), "the first bean is roasted");
        turn(helper, roaster, coffee.turns());
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.OUTPUT).getCount() == 2 && roaster.getItem(CoffeeRoasterBlockEntity.INPUT).isEmpty()
                && !roaster.wantsTurn(), "both roasted, it wants no more turns");
        // cocoa beans roast in it too, for cocoa
        roaster.setItem(CoffeeRoasterBlockEntity.OUTPUT, ItemStack.EMPTY);
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(Items.COCOA_BEANS));
        Turning cocoa = DrinkRecipes.of(DrinkRecipes.ROASTING, new ItemStack(Items.COCOA_BEANS));
        check(helper, cocoa != null, "cocoa beans roast too");
        turn(helper, roaster, cocoa.turns());
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.OUTPUT).is(DrinkCafe.ROASTED_COCOA_BEANS.get()), "roasted cocoa beans");
        // beans already roasted are refused with a word, not taken
        check(helper, roaster.refuses(new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get())) != null
                && !roaster.takes(new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get())), "roasted beans are refused");
        helper.succeed();
    }

    /** A player to play it as one does: with empty hands, in survival, out of the machine's way. */
    static ServerPlayer barista(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        Vec3 stand = helper.absoluteVec(new Vec3(3.5, 1, 0.5));
        player.snapTo(stand.x, stand.y, stand.z);
        return player;
    }

    /** A click on a machine facing north, at a point given in its own pixels. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos at, double x, double y, double z, Direction face) {
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + x / 16, abs.getY() + y / 16, abs.getZ() + z / 16), face, abs, false));
    }

    /** The Espresso Machine's button, under its gauge beside the cup. */
    private static void pressButton(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        click(helper, player, at, 12.5, 6.5, 6, Direction.NORTH);
    }

    /** On the drip tray, where anyone would set a cup down. */
    static void clickTray(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        click(helper, player, at, 8, 1, 3, Direction.UP);
    }

    private static CoffeeMachineBlockEntity espressoReady(GameTestHelper helper, BlockPos at, int coffee) {
        CoffeeMachineBlockEntity machine = place(helper, at, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), coffee));
        Tanks.set(machine.tanks().get(0).handler(), Fluids.WATER, 1_000);
        machine.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        return machine;
    }

    /** Ticks for a cup set in to slide under the spout, and for one to be poured. */
    private static final int SET = CupStand.SLIDE + 1;

    /**
     * As a guest is served: the cup set on the drip tray, the button pressed, the coffee brewed into that cup - and no
     * sooner in the hand than it is poured -, the cup taken up and drunk from, its empty cup left in the hand.
     */
    private static void espresso(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        ServerPlayer player = barista(helper);
        CoffeeMachineBlockEntity machine = place(helper, at, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        Fluid coffee = fluid(Liquid.COFFEE);
        check(helper, level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, helper.absolutePos(at), Direction.UP) != null,
                "cables reach its power");
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 4));
        Tanks.set(machine.tanks().get(0).handler(), Fluids.WATER, 1_000);
        machine.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        // the button with no cup under the spout brews nothing
        pressButton(helper, player, at);
        check(helper, !machine.brewing() && machine.getItem(CoffeeMachineBlockEntity.COFFEE).getCount() == 4, "with no cup set, it brews nothing");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()));
        clickTray(helper, player, at);
        check(helper, player.getMainHandItem().isEmpty() && machine.getItem(CoffeeMachineBlockEntity.CUP).is(DrinkVessels.COFFEE_CUP_ITEM.get()),
                "the cup stands in the machine, not in the hand");
        run(helper, machine, SET);
        check(helper, !machine.brewing() && machine.getItem(CoffeeMachineBlockEntity.COFFEE).getCount() == 4, "it waits for its button");
        // the button needs all of it: power, water, coffee
        machine.energy().set(0);
        pressButton(helper, player, at);
        check(helper, !machine.brewing(), "with no power, it brews nothing");
        machine.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        pressButton(helper, player, at);
        check(helper, machine.brewing() && machine.getItem(CoffeeMachineBlockEntity.COFFEE).getCount() == 3 && machine.tanks().get(0).amount() == 750,
                "pressed, it brews: a ground coffee and a cup of water");
        run(helper, machine, CoffeeMachineBlockEntity.BREW_TICKS - 1);
        check(helper, machine.brewing() && CupStand.vessel(machine.getItem(CoffeeMachineBlockEntity.CUP)), "a brew takes its time");
        run(helper, machine, 1);
        check(helper, !machine.brewing() && machine.cups().pouring() && machine.tanks().get(1).amount() == 0, "then runs into the cup");
        clickTray(helper, player, at);
        check(helper, player.getMainHandItem().isEmpty(), "not to be taken from under the stream");
        run(helper, machine, CupStand.POUR);
        check(helper, machine.cups().full() && machine.energy().getAmountAsLong() < CoffeeMachineBlockEntity.CAPACITY, "the cup is full");
        check(helper, machine.said().equals(net.minecraft.network.chat.Component.translatable("nookcask.cafe.cup_full",
                machine.getItem(CoffeeMachineBlockEntity.CUP).getHoverName())), "and it says so: " + machine.said());
        clickTray(helper, player, at);
        check(helper, HandDrinks.in(player.getMainHandItem()) == coffee && machine.getItem(CoffeeMachineBlockEntity.CUP).isEmpty(),
                "the full cup comes up into the hand: " + player.getMainHandItem());
        // in the hand it is drunk, aimed at the machine as it is
        clickTray(helper, player, at);
        check(helper, HandDrinks.in(player.getMainHandItem()) == coffee && machine.getItem(CoffeeMachineBlockEntity.CUP).isEmpty(),
                "a full cup is not set back");
        // coffee standing in the tank is poured first, with no grounds in it
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, ItemStack.EMPTY);
        Tanks.set(machine.tanks().get(1).handler(), coffee, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.nookworks.registry.ModBlocks.MUG.get()));
        clickTray(helper, player, at);
        run(helper, machine, SET);
        pressButton(helper, player, at);
        check(helper, !machine.brewing(), "nothing is brewed while there is coffee in it");
        run(helper, machine, CupStand.POUR + 1);
        check(helper, machine.cups().full() && machine.tanks().get(1).amount() == 250, "a Nookworks Mug is filled from the tank: "
                + machine.tanks().get(1).amount());
        // sneaking takes an empty one back too
        machine.setItem(CoffeeMachineBlockEntity.CUP, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()));
        run(helper, machine, SET);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        clickTray(helper, player, at);
        player.setShiftKeyDown(false);
        check(helper, CupStand.vessel(player.getMainHandItem()) && machine.getItem(CoffeeMachineBlockEntity.CUP).isEmpty(), "an empty cup taken back");
        helper.succeed();
    }

    /** A redstone pulse presses its button: into the cup there, and with none into its own tank, for pipes. */
    private static void espressoPulse(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        CoffeeMachineBlockEntity machine = espressoReady(helper, at, 2);
        Fluid coffee = fluid(Liquid.COFFEE);
        helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
        check(helper, machine.brewing() && helper.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED),
                "a redstone signal coming on starts a brew");
        run(helper, machine, CoffeeMachineBlockEntity.BREW_TICKS);
        check(helper, !machine.brewing() && held(machine, 1, coffee) == CupStand.CUP, "with no cup there, into its tank");
        helper.setBlock(at.east(), Blocks.AIR);
        machine.setItem(CoffeeMachineBlockEntity.CUP, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()));
        run(helper, machine, SET);
        helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
        run(helper, machine, CupStand.POUR + 1);
        check(helper, machine.cups().full() && machine.tanks().get(1).amount() == 0 && machine.getItem(CoffeeMachineBlockEntity.COFFEE).getCount() == 1,
                "with a cup there, what stands in the tank goes into it");
        helper.setBlock(at.east(), Blocks.AIR);
        helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
        run(helper, machine, CoffeeMachineBlockEntity.BREW_TICKS);
        check(helper, held(machine, 1, coffee) == CupStand.CUP && machine.getItem(CoffeeMachineBlockEntity.COFFEE).isEmpty(),
                "the cup full, the next goes into the tank");
        helper.succeed();
    }

    /** With a stack of cups in hand, clicking on: each is set, served, and comes back full as the next goes in. */
    private static void cupAfterCup(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        ServerPlayer player = barista(helper);
        CoffeeMachineBlockEntity machine = espressoReady(helper, at, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get(), 3));
        for (int cup = 1; cup <= 3; cup++) {
            clickTray(helper, player, at);
            run(helper, machine, SET);
            if (cup < 3) {
                clickTray(helper, player, at);
            } else {
                check(helper, player.getMainHandItem().isEmpty(), "three cups gone into it one by one");
                clickTray(helper, player, at); // the last cup in, the hand is empty: its button all the same
            }
            run(helper, machine, CoffeeMachineBlockEntity.BREW_TICKS + CupStand.POUR);
            check(helper, machine.cups().full(), "cup " + cup + " is full");
        }
        int full = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            full += HandDrinks.in(player.getInventory().getItem(i)) == fluid(Liquid.COFFEE) ? player.getInventory().getItem(i).getCount() : 0;
        }
        check(helper, full == 2 && machine.tanks().get(0).amount() == 250, "two full ones in the inventory, the third in the machine: " + full);
        helper.succeed();
    }

    /**
     * Black tea from the withered leaf on, as a player makes it: rolled by turns of the Tea Roller's handle, spread on a Tea
     * Tray and left until it has turned, taken up with an empty hand, fired in a furnace. No machine takes a leaf out of turn.
     */
    private static void blackTea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = barista(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        TeaRollerBlockEntity roller = place(helper, at, DrinkCafe.TEA_ROLLER.get(), TeaRollerBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCrops.TEA_LEAVES.get(), 2));
        click(helper, player, at, 8, 9, 4, Direction.UP);
        check(helper, roller.getItem(TeaRollerBlockEntity.INPUT).isEmpty(), "fresh leaves are not rolled");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.WITHERED_TEA_LEAVES.get(), 2));
        click(helper, player, at, 8, 9, 4, Direction.UP);
        check(helper, roller.getItem(TeaRollerBlockEntity.INPUT).getCount() == 2 && player.getMainHandItem().isEmpty(), "withered ones go on the table");
        int turns = roller.all();
        for (int i = 0; i < 2 * turns; i++) {
            click(helper, player, at, 15, 8, 8, Direction.EAST);
        }
        check(helper, roller.getItem(TeaRollerBlockEntity.OUTPUT).is(DrinkCafe.ROLLED_TEA_LEAVES.get())
                && roller.getItem(TeaRollerBlockEntity.OUTPUT).getCount() == 2, turns + " turns a leaf: " + roller.getItem(TeaRollerBlockEntity.OUTPUT));
        BlockPos trayAt = new BlockPos(5, 1, 3);
        TeaTrayBlockEntity tray = place(helper, trayAt, DrinkCafe.TEA_TRAY.get(), TeaTrayBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.WITHERED_TEA_LEAVES.get()));
        click(helper, player, trayAt, 8, 1, 8, Direction.UP);
        check(helper, tray.getItem(TeaTrayBlockEntity.INPUT).isEmpty(), "leaves not rolled do not turn");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get(), 20));
        click(helper, player, trayAt, 8, 1, 8, Direction.UP);
        check(helper, tray.getItem(TeaTrayBlockEntity.INPUT).getCount() == TeaTrayBlockEntity.HOLDS && player.getMainHandItem().getCount() == 4,
                "a tray holds " + TeaTrayBlockEntity.HOLDS + " spread out");
        check(helper, tray.seenLook() == 1, "they lie there green");
        int ticks = tray.all();
        run(helper, tray, ticks / 2);
        check(helper, tray.seenLook() > 1 && tray.getItem(TeaTrayBlockEntity.OUTPUT).isEmpty(), "half way they are turning, and not done");
        run(helper, tray, ticks - ticks / 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(helper, player, trayAt, 8, 1, 8, Direction.UP);
        check(helper, player.getMainHandItem().is(DrinkCafe.OXIDIZED_TEA_LEAVES.get()) && player.getMainHandItem().getCount() == TeaTrayBlockEntity.HOLDS
                && tray.seenLook() == 0, "done, they come up into the hand: " + player.getMainHandItem());
        for (var type : List.of(net.minecraft.world.item.crafting.RecipeType.SMELTING, net.minecraft.world.item.crafting.RecipeType.SMOKING,
                net.minecraft.world.item.crafting.RecipeType.CAMPFIRE_COOKING)) {
            var in = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(DrinkCafe.OXIDIZED_TEA_LEAVES.get()));
            check(helper, level.recipeAccess().getRecipeFor(type, in, level).map(r -> r.value().assemble(in).is(DrinkCafe.BLACK_TEA_LEAVES.get())).orElse(false),
                    "fired in a " + type + " into black tea");
        }
        helper.succeed();
    }

    /** Eight leaves half turned and eight fresh ones beside them are a quarter turned together. */
    private static void trayShares(GameTestHelper helper) {
        TeaTrayBlockEntity tray = place(helper, new BlockPos(3, 1, 3), DrinkCafe.TEA_TRAY.get(), TeaTrayBlockEntity.class);
        tray.setItem(TeaTrayBlockEntity.INPUT, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get(), 8));
        int all = tray.all();
        run(helper, tray, all / 2);
        tray.setItem(TeaTrayBlockEntity.INPUT, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get(), 16));
        run(helper, tray, 1);
        check(helper, Math.abs(tray.done() - all / 4) <= 1, "a quarter of the way: " + tray.done() + " of " + all);
        run(helper, tray, all - tray.done());
        check(helper, tray.getItem(TeaTrayBlockEntity.OUTPUT).getCount() == 16 && !tray.canPlaceItem(TeaTrayBlockEntity.INPUT,
                new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get())), "all sixteen done together, and no fresh ones on top of them");
        helper.succeed();
    }

    /** The first cup, with no Samovar: water in a Teapot over a fire, black tea leaves in it, and a cup filled from it. */
    private static void teapotSteeps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = barista(helper);
        BlockPos fire = new BlockPos(3, 1, 3), at = fire.above();
        helper.setBlock(fire, Blocks.OAK_PLANKS);
        helper.setBlock(at, dev.nookcask.registry.DrinkBar.TEAPOT.get());
        var pot = helper.getBlockEntity(at, dev.nookcask.bar.TeapotBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 3));
        click(helper, player, at, 8, 4, 4, Direction.NORTH);
        check(helper, pot.leaves() == 0 && player.getMainHandItem().getCount() == 3, "no leaves in a pot with no water");
        pot.setContents(new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER, 1_000));
        click(helper, player, at, 8, 4, 4, Direction.NORTH);
        check(helper, pot.leaves() == 2 && player.getMainHandItem().getCount() == 1, "two spoons to a full pot");
        for (int i = 0; i < dev.nookcask.bar.TeapotBlockEntity.STEEP; i++) {
            dev.nookcask.bar.TeapotBlockEntity.serverTick(level, helper.absolutePos(at), pot);
        }
        check(helper, pot.contents().is(Fluids.WATER), "cold, it stays water");
        helper.setBlock(fire, Blocks.MAGMA_BLOCK);
        if (!dev.nookcask.machine.Heat.under(level, helper.absolutePos(at))) {
            helper.setBlock(fire, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true));
        }
        pot = helper.getBlockEntity(at, dev.nookcask.bar.TeapotBlockEntity.class);
        for (int i = 0; i < dev.nookcask.bar.TeapotBlockEntity.STEEP; i++) {
            dev.nookcask.bar.TeapotBlockEntity.serverTick(level, helper.absolutePos(at), pot);
        }
        check(helper, pot.contents().is(fluid(Liquid.BLACK_TEA)) && pot.contents().getAmount() == 1_000, "over heat it is tea: " + pot.contents());
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()));
        click(helper, player, at, 8, 4, 4, Direction.NORTH);
        boolean poured = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            poured |= HandDrinks.in(player.getInventory().getItem(i)) == fluid(Liquid.BLACK_TEA);
        }
        check(helper, poured && pot.contents().getAmount() == 750, "a cup filled from it: " + pot.contents().getAmount());
        helper.succeed();
    }

    /** A hopper's way in and out: one empty cup goes in, and it comes out only full. */
    private static void cupsByHopper(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        var slots = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, helper.absolutePos(at), Direction.UP);
        var cup = net.neoforged.neoforge.transfer.item.ItemResource.of(DrinkVessels.TEA_CUP_ITEM.get());
        int in;
        try (var transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            in = slots.insert(cup, 5, transaction);
            transaction.commit();
        }
        check(helper, in == 1 && samovar.getItem(SamovarBlockEntity.CUP).getCount() == 1, "one cup at a time goes in: " + in);
        run(helper, samovar, SET);
        check(helper, !samovar.canTakeItemThroughFace(SamovarBlockEntity.CUP, samovar.getItem(SamovarBlockEntity.CUP), Direction.DOWN),
                "empty, it waits there");
        Tanks.set(samovar.tanks().get(1).handler(), fluid(Liquid.BLACK_TEA), 250);
        run(helper, samovar, 1);
        check(helper, samovar.cups().pouring() && !samovar.canTakeItemThroughFace(SamovarBlockEntity.CUP, samovar.getItem(SamovarBlockEntity.CUP),
                Direction.DOWN), "nor out from under the stream");
        run(helper, samovar, CupStand.POUR);
        check(helper, samovar.canTakeItemThroughFace(SamovarBlockEntity.CUP, samovar.getItem(SamovarBlockEntity.CUP), Direction.DOWN)
                && HandDrinks.in(samovar.getItem(SamovarBlockEntity.CUP)) == fluid(Liquid.BLACK_TEA), "full, it may go on");
        helper.succeed();
    }

    /**
     * A brewed cup with nowhere to go (no empty cup in front, its tank full) is held without the machine marking itself
     * changed every tick (it once did, saving it with its chunk over and over); room made, the cup goes. Counted on a
     * machine of its own, ticked as the game ticks one.
     */
    private static void espressoWaits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockState state = DrinkCafe.COFFEE_MACHINE.get().defaultBlockState();
        helper.setBlock(new BlockPos(3, 1, 3), state); // the block its lamp is shown on; nothing stands in front
        int[] marks = {0};
        CoffeeMachineBlockEntity machine = new CoffeeMachineBlockEntity(abs, state) {
            @Override
            public void setChanged() {
                marks[0]++;
            }
        };
        machine.setLevel(level);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 2));
        Tanks.set(machine.tanks().get(0).handler(), Fluids.WATER, 1_000);
        machine.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        check(helper, machine.brew(level) == null, "it brews");
        Tanks.set(machine.tanks().get(1).handler(), fluid(Liquid.COFFEE), machine.tanks().get(1).capacity());
        for (int i = 0; i < CoffeeMachineBlockEntity.BREW_TICKS; i++) {
            DrinkMachineBlockEntity.serverTick(level, abs, state, machine);
        }
        check(helper, machine.brewing(), "brewed, with nowhere to go, it holds the cup");
        marks[0] = 0;
        // ticked once a game tick, as the game ticks it
        Runnable tick = () -> DrinkMachineBlockEntity.serverTick(level, abs, state, machine);
        helper.startSequence()
                .thenExecuteFor(40, tick)
                .thenExecute(() -> {
                    check(helper, marks[0] == 0, "waiting, it marks itself changed no more: " + marks[0]);
                    Tanks.set(machine.tanks().get(1).handler(), fluid(Liquid.COFFEE), 0);
                })
                .thenExecuteFor(12, tick)
                .thenExecute(() -> check(helper, !machine.brewing() && held(machine, 1, fluid(Liquid.COFFEE)) == CupStand.CUP,
                        "room made, the cup goes into its tank: " + machine.tanks().get(1).amount()))
                .thenSucceed();
    }

    private static void samovar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        Fluid tea = fluid(Liquid.BLACK_TEA);
        Tanks.set(samovar.tanks().get(0).handler(), Fluids.WATER, 1_000);
        samovar.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 2));
        run(helper, samovar, 400);
        check(helper, samovar.tanks().get(1).amount() == 0 && !samovar.lit(), "with no fuel, no fire and no tea");
        check(helper, samovar.takes(new ItemStack(Items.CHARCOAL)) && samovar.takes(new ItemStack(Items.COAL))
                && !samovar.takes(new ItemStack(Items.IRON_INGOT)), "charcoal and coal go in as fuel, iron does not");
        samovar.setItem(SamovarBlockEntity.FUEL, new ItemStack(Items.CHARCOAL));
        run(helper, samovar, SamovarBlockEntity.BOIL + SamovarBlockEntity.BREW - 2);
        check(helper, samovar.lit() && samovar.boiling() && samovar.tanks().get(1).amount() == 0, "lit, it comes to the boil, then brews");
        check(helper, helper.getBlockState(at).getValue(DrinkMachineBlock.RUNNING) && helper.getBlockState(at).getLightEmission() > 0,
                "its fire shows and gives light");
        run(helper, samovar, 1);
        check(helper, held(samovar, 1, tea) == SamovarBlockEntity.PER_LEAVES && samovar.tanks().get(0).amount() == 500
                && samovar.getItem(SamovarBlockEntity.LEAVES).getCount() == 1, "a spoonful of leaves and water brew a pot of tea");
        check(helper, samovar.getItem(SamovarBlockEntity.FUEL).isEmpty(), "the charcoal burning");
        // a cup set under its tap slides in and is poured full, and is taken up into the hand
        ServerPlayer player = barista(helper);
        check(helper, samovar.tanks().get(1).amount() == SamovarBlockEntity.PER_LEAVES, "with no cup set, nothing is poured");
        helper.setBlock(at.north(), DrinkVessels.TEA_CUP.get().defaultBlockState());
        run(helper, samovar, 40);
        check(helper, samovar.tanks().get(1).amount() == SamovarBlockEntity.PER_LEAVES
                && TablewareBlock.liquid(level, helper.absolutePos(at.north()), 0) == null, "a cup standing in front of it is nobody's");
        helper.setBlock(at.north(), Blocks.AIR);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.TEA_CUP_ITEM.get(), 2));
        clickTray(helper, player, at);
        check(helper, player.getMainHandItem().getCount() == 1 && samovar.getItem(SamovarBlockEntity.CUP).getCount() == 1, "one cup set under the tap");
        run(helper, samovar, 2);
        check(helper, samovar.tanks().get(1).amount() == SamovarBlockEntity.PER_LEAVES, "not poured before it stands there");
        run(helper, samovar, SET);
        check(helper, samovar.cups().pouring() && samovar.tanks().get(1).amount() == SamovarBlockEntity.PER_LEAVES - CupStand.CUP,
                "a cup poured from its tank");
        run(helper, samovar, CupStand.POUR);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        clickTray(helper, player, at);
        check(helper, HandDrinks.in(player.getMainHandItem()) == tea && samovar.getItem(SamovarBlockEntity.CUP).isEmpty(), "the tea in the hand");
        // the fire burns out and is not lit again with nothing to brew
        samovar.setItem(SamovarBlockEntity.LEAVES, ItemStack.EMPTY);
        samovar.setItem(SamovarBlockEntity.FUEL, new ItemStack(Items.COAL, 4));
        check(helper, samovar.lit() && samovar.steams(), "it burns on, and steams with what is in it");
        samovar.tanks().forEach(tank -> Tanks.set(tank.handler(), Fluids.EMPTY, 0));
        check(helper, samovar.lit() && !samovar.steams(), "but not empty");
        run(helper, samovar, 1_700);
        check(helper, !samovar.lit() && samovar.getItem(SamovarBlockEntity.FUEL).getCount() == 4, "with no leaves, its fire goes out and stays out");
        helper.succeed();
    }

    private static void cocoa(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        CocoaPotBlockEntity pot = place(helper, at, DrinkCafe.COCOA_POT.get(), CocoaPotBlockEntity.class);
        Fluid milk = NeoForgeMod.MILK.get();
        Fluid cocoa = fluid(Liquid.HOT_COCOA);
        check(helper, CocoaPotBlockEntity.milk(milk), "NeoForge's milk is milk");
        Tanks.set(pot.tanks().get(0).handler(), milk, 500);
        pot.setItem(CocoaPotBlockEntity.COCOA, new ItemStack(DrinkCafe.COCOA_POWDER.get(), 3));
        run(helper, pot, CocoaPotBlockEntity.WHISK * 2);
        check(helper, pot.tanks().get(1).amount() == 0, "with no sugar, no cocoa");
        pot.setItem(CocoaPotBlockEntity.SUGAR, new ItemStack(Items.SUGAR, 3));
        run(helper, pot, CocoaPotBlockEntity.WHISK * 2);
        check(helper, pot.tanks().get(1).amount() == 0, "with no heat under it, no cocoa");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, pot, CocoaPotBlockEntity.WHISK - 1);
        check(helper, pot.tanks().get(1).amount() == 0, "it takes its time");
        run(helper, pot, 1);
        check(helper, held(pot, 1, cocoa) == CupStand.CUP && pot.tanks().get(0).amount() == 250
                && pot.getItem(CocoaPotBlockEntity.COCOA).getCount() == 2 && pot.getItem(CocoaPotBlockEntity.SUGAR).getCount() == 2,
                "cocoa, sugar and a cup of milk make a cup of hot cocoa");
        run(helper, pot, CocoaPotBlockEntity.WHISK * 3);
        check(helper, held(pot, 1, cocoa) == 2 * CupStand.CUP && pot.tanks().get(0).amount() == 0, "the milk used up, it stops");
        check(helper, !pot.tanks().get(0).handler().isValid(0, net.neoforged.neoforge.transfer.fluid.FluidResource.of(Fluids.WATER)),
                "it takes no water");
        check(helper, pot.refuses(new ItemStack(Items.COCOA_BEANS)) != null, "cocoa beans are refused with a word");
        helper.succeed();
    }

    /**
     * A Teapot used on the Samovar takes the tea it has made, not its water; one with water in it is emptied into the
     * Samovar's, and one with tea in it, the Samovar having none, stays as it is.
     */
    private static void teapot(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        Fluid tea = fluid(Liquid.BLACK_TEA);
        Tanks.set(samovar.tanks().get(0).handler(), Fluids.WATER, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.nookcask.registry.DrinkBar.TEAPOT_ITEM.get()));
        use(helper, player, at);
        check(helper, dev.nookcask.bar.TeapotItem.contents(player.getMainHandItem()).isEmpty() && samovar.tanks().get(0).amount() == 500,
                "with no tea made, the teapot stays empty and the water where it is");
        Tanks.set(samovar.tanks().get(1).handler(), tea, 750);
        use(helper, player, at);
        var held = dev.nookcask.bar.TeapotItem.contents(player.getMainHandItem());
        check(helper, held.getFluid() == tea && held.getAmount() == 750 && samovar.tanks().get(1).amount() == 0
                && samovar.tanks().get(0).amount() == 500, "the tea goes into the teapot: " + held);
        use(helper, player, at);
        held = dev.nookcask.bar.TeapotItem.contents(player.getMainHandItem());
        check(helper, held.getFluid() == tea && held.getAmount() == 750 && samovar.tanks().get(1).amount() == 0, "and is not poured back: " + held);
        ItemStack water = new ItemStack(dev.nookcask.registry.DrinkBar.TEAPOT_ITEM.get());
        water.set(dev.nookworks.registry.ModDataComponents.FLUID_CONTENTS.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(
                new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER, 500)));
        player.setItemInHand(InteractionHand.MAIN_HAND, water);
        use(helper, player, at);
        check(helper, samovar.tanks().get(0).amount() == 1_000
                && dev.nookcask.bar.TeapotItem.contents(player.getMainHandItem()).isEmpty(), "a teapot of water fills it up");
        helper.succeed();
    }

    private static void milkBucket(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        CocoaPotBlockEntity pot = place(helper, at, DrinkCafe.COCOA_POT.get(), CocoaPotBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MILK_BUCKET));
        use(helper, player, at);
        check(helper, held(pot, 0, NeoForgeMod.MILK.get()) == 1_000 && player.getMainHandItem().is(Items.BUCKET),
                "the milk bucket poured in, the empty bucket in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        use(helper, player, at);
        check(helper, player.getMainHandItem().is(Items.MILK_BUCKET) && pot.tanks().get(0).amount() == 0,
                "with nothing made, an empty bucket takes the milk back");
        helper.succeed();
    }

    /**
     * A bucket with a fish, an axolotl or a tadpole in it is no bucket of water to a machine (the creature would be lost
     * in it, as a cauldron does not take one either); a water bucket, the control, goes in.
     */
    private static void fishBucket(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        for (net.minecraft.world.item.Item bucket : new net.minecraft.world.item.Item[] {Items.COD_BUCKET, Items.AXOLOTL_BUCKET, Items.TADPOLE_BUCKET}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket));
            use(helper, player, at);
            check(helper, samovar.tanks().get(0).amount() == 0, bucket + ": not poured into the Samovar as water");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        use(helper, player, at);
        check(helper, samovar.tanks().get(0).amount() == 1_000, "a water bucket goes in: " + samovar.tanks().get(0).amount());
        helper.succeed();
    }

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        BlockPos abs = helper.absolutePos(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void nookworksTables(GameTestHelper helper) {
        HandWork coffee = HandWork.of(HandWork.MILLING, new ItemStack(DrinkCafe.ROASTED_COFFEE_BEANS.get()));
        check(helper, coffee != null && coffee.output().is(DrinkCafe.GROUND_COFFEE.get()), "the Hand Quern grinds roasted coffee");
        HandWork cocoa = HandWork.of(HandWork.MILLING, new ItemStack(DrinkCafe.ROASTED_COCOA_BEANS.get()));
        check(helper, cocoa != null && cocoa.output().is(DrinkCafe.COCOA_POWDER.get()), "and roasted cocoa into cocoa powder");
        check(helper, HandWork.of(HandWork.MILLING, new ItemStack(Items.WHEAT)) != null, "its own entries are kept beside ours");
        // the drying lines: whatever the plants' part puts in the two tags dries into ours (none yet, before it is in)
        check(helper, dryingEntry("#nookcask:coffee_cherries", "nookcask:green_coffee_beans")
                && dryingEntry("#nookcask:tea_leaves", "nookcask:withered_tea_leaves"), "our drying entries are in the drying table");
        for (var tag : List.of(DrinkCafe.COFFEE_CHERRIES, DrinkCafe.TEA_LEAVES)) {
            Item into = tag == DrinkCafe.COFFEE_CHERRIES ? DrinkCafe.GREEN_COFFEE_BEANS.get() : DrinkCafe.WITHERED_TEA_LEAVES.get();
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                Drying drying = holder.getData(Drying.MAP);
                check(helper, drying != null && drying.result().value() == into, holder.getRegisteredName() + " dries into " + into);
            }
        }
        check(helper, new ItemStack(Items.KELP).typeHolder().getData(Drying.MAP) != null, "the drying lines' own entries are kept");
        helper.succeed();
    }

    /**
     * Nookworks dries only what hangs on a Thin Rope (#nookworks:hangs_from_rope): a coffee cherry and a tea leaf are
     * hung on a span by a player's click, as any of its own things are, and in the sun (not in the shade) dry into
     * green coffee beans and withered tea leaves - the café's first step, with no other way to it.
     */
    private static void dryOnRope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        BlockPos[] posts = {new BlockPos(1, 2, 3), new BlockPos(5, 2, 3)};
        for (BlockPos post : posts) {
            helper.setBlock(post, Blocks.OAK_FENCE);
        }
        BlockPos a = helper.absolutePos(posts[0]);
        BlockPos b = helper.absolutePos(posts[1]);
        ItemStack rope = new ItemStack(ModItems.THIN_ROPE.get(), 64);
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 1.5))); // by the posts, as a player tying them is
        player.setItemInHand(InteractionHand.MAIN_HAND, rope);
        RopeSpans.tie(level, player, a, rope);
        RopeSpans.tie(level, player, b, rope);
        RopeKnotEntity knot = RopeKnotEntity.at(level, a);
        check(helper, knot != null && knot.ties(b), "a Thin Rope strung post to post");
        HungItemEntity cherry = hang(helper, player, a, b, 0.3, DrinkCafe.COFFEE_CHERRIES);
        HungItemEntity leaf = hang(helper, player, a, b, 0.7, DrinkCafe.TEA_LEAVES);
        cherry.dry(level, 24_000, false);
        check(helper, cherry.item().is(DrinkCafe.COFFEE_CHERRIES), "in the shade a cherry does not dry");
        cherry.dry(level, 11_980, true);
        check(helper, cherry.item().is(DrinkCafe.COFFEE_CHERRIES), "not before its time in the sun");
        cherry.dry(level, 20, true);
        check(helper, cherry.item().is(DrinkCafe.GREEN_COFFEE_BEANS.get()), "half a day of sun: green coffee beans, " + cherry.item());
        leaf.dry(level, 2_400, true);
        check(helper, leaf.item().is(DrinkCafe.WITHERED_TEA_LEAVES.get()), "two minutes: withered tea leaves, " + leaf.item());
        helper.succeed();
    }

    /** One of the first item in {@code tag}, hung by {@code player}'s click where it looks at the rope, {@code t} along. */
    private static HungItemEntity hang(GameTestHelper helper, ServerPlayer player, BlockPos a, BlockPos b, double t, TagKey<Item> tag) {
        ServerLevel level = helper.getLevel();
        var items = BuiltInRegistries.ITEM.getTagOrEmpty(tag).iterator();
        check(helper, items.hasNext(), tag.location() + " holds something");
        Item item = items.next().value();
        Vec3 point = RopeSpans.at(a, b, t);
        player.snapTo(point.x, point.y - 1.62, point.z - 2.0, 0.0F, 0.0F); // looking south at the rope, level with it
        player.setYHeadRot(0.0F); // the view follows the head, which snapTo leaves where it was
        player.yHeadRotO = 0.0F;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        check(helper, HungItemEntity.hangs(player.getMainHandItem()), BuiltInRegistries.ITEM.getKey(item) + " is a thing that hangs on a rope");
        InteractionResult result = RopeHanging.onSpan(level, player, player.getMainHandItem());
        check(helper, result == InteractionResult.SUCCESS && player.getMainHandItem().isEmpty(), BuiltInRegistries.ITEM.getKey(item)
                + " hangs on the rope where it is looked at: " + result + ", the rope seen " + RopeSpans.pick(level, player));
        List<HungItemEntity> hung = level.getEntitiesOfClass(HungItemEntity.class, new AABB(BlockPos.containing(point)).inflate(1.0),
                e -> e.item().is(item));
        check(helper, hung.size() == 1, "one " + BuiltInRegistries.ITEM.getKey(item) + " on the rope: " + hung.size());
        return hung.getFirst();
    }

    /** Whether our file of the drying table gives {@code key} the result {@code result}. */
    private static boolean dryingEntry(String key, String result) {
        try (InputStream in = CafeTests.class.getResourceAsStream("/data/nookworks/data_maps/item/drying.json")) {
            if (in == null) {
                return false;
            }
            JsonObject values = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("values");
            return values.has(key) && values.getAsJsonObject(key).get("result").getAsString().equals(result)
                    && Drying.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, values.get(key)).isSuccess();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void drops(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        BlockPos abs = helper.absolutePos(at);
        for (var block : DrinkCafe.blocks()) {
            DrinkMachineBlockEntity machine = place(helper, at, block.get(), DrinkMachineBlockEntity.class);
            DrinkMachineBlockEntity.Tank first = machine.tanks().isEmpty() ? null : machine.tanks().get(0);
            if (first != null) {
                Tanks.set(first.handler(), block == DrinkCafe.COCOA_POT ? NeoForgeMod.MILK.get() : Fluids.WATER, 500);
            }
            if (machine instanceof CoffeeMachineBlockEntity espresso) {
                espresso.energy().set(1_000);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            player.gameMode.destroyBlock(abs);
            check(helper, helper.getLevel().getBlockState(abs).isAir(), block.getId() + " broken");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2),
                    e -> e.getItem().is(block.get().asItem()));
            check(helper, drops.size() == 1 && drops.get(0).getItem().getCount() == 1, block.getId() + " drops itself once: " + drops.size());
            ItemStack dropped = drops.get(0).getItem();
            if (first != null) {
                check(helper, dropped.get(ModDataComponents.HELD_FLUIDS.get()) != null, block.getId() + " keeps its liquid");
            }
            if (block == DrinkCafe.COFFEE_MACHINE) {
                check(helper, dropped.get(ModDataComponents.HELD_ENERGY.get()) != null, "the Espresso Machine keeps its power");
            }
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** B7 (S3): leaves laid on the tray as a hopper lays them, one at a time: sixteen, and no more. */
    private static void trayFedByHopper(GameTestHelper helper) {
        TeaTrayBlockEntity tray = place(helper, new BlockPos(3, 1, 3), DrinkCafe.TEA_TRAY.get(), TeaTrayBlockEntity.class);
        int laid = 0;
        while (laid < 20 && HopperBlockEntity.addItem(null, tray, new ItemStack(DrinkCafe.ROLLED_TEA_LEAVES.get()), Direction.UP).isEmpty()) {
            laid++;
        }
        int lying = tray.getItem(TeaTrayBlockEntity.INPUT).getCount();
        check(helper, laid == TeaTrayBlockEntity.HOLDS && lying == laid, "a tray holds " + TeaTrayBlockEntity.HOLDS + ": " + laid + " laid on it, "
                + lying + " there");
        helper.succeed();
    }
}
