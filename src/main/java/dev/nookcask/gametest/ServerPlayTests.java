package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

import dev.nookcask.bar.BackBarShelfBlock;
import dev.nookcask.bar.BackBarShelfBlockEntity;
import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bar.StemwareRackBlockEntity;
import dev.nookcask.bar.WineRackBlockEntity;
import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.TeaTrayBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkMenu;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * What a player meets on a server (the review of 2026-12-24): a protection that refuses a placing after the fact makes and
 * loses nothing, and its no to a block's use stands; a use button held a moment too long is one press; a shield or a torch
 * in the other hand changes nothing about what a sneaking empty hand takes.
 */
final class ServerPlayTests {
    private ServerPlayTests() {}

    static void register() {
        test("server_held_a_bottle_stays_in_the_wine_rack", ServerPlayTests::heldAtTheWineRack);
        test("server_held_a_bottle_stays_on_the_back_bar_shelf", ServerPlayTests::heldAtTheShelf);
        test("server_held_a_glass_stays_in_the_stemware_rack", ServerPlayTests::heldAtTheStemwareRack);
        test("server_held_a_bottle_stays_among_the_standing_ones", ServerPlayTests::heldAtStandingBottles);
        test("server_held_a_bottle_drawn_out_stays_out", ServerPlayTests::heldDrawingOut);
        test("server_held_filling_a_machine_opens_no_screen", ServerPlayTests::heldFilling);
        test("server_held_sneaking_works_a_machine_once", ServerPlayTests::heldSneaking);
        test("server_held_taking_up_tea_opens_no_screen", ServerPlayTests::heldAtTheTeaTray);
        test("server_held_the_handle_still_turns", ServerPlayTests::heldAtTheHandle);
        test("server_held_a_bucket_poured_into_a_tank_stays_in", ServerPlayTests::heldAtTheTank);
        test("server_held_a_bucket_poured_into_a_keg_stays_in", ServerPlayTests::heldAtTheKeg);
        test("server_held_a_bucket_poured_into_a_teapot_stays_in", ServerPlayTests::heldAtTheTeapot);
        test("server_held_bottles_go_on_being_filled", ServerPlayTests::heldFillingBottles);
        test("server_held_the_wrong_bottles_given_back_stay_out", ServerPlayTests::heldWrongBottles);
        test("server_held_the_handle_past_the_last_turn_draws_nothing", 160, ServerPlayTests::heldPastTheLastTurn);
        test("server_a_full_other_hand_keeps_nothing_in", ServerPlayTests::otherHandFull);
        test("server_a_refused_use_stays_refused", ServerPlayTests::refusedUse);
    }

    /** As often as a held use button clicks again: every four ticks (Minecraft.rightClickDelay). */
    private static final int HELD = 4;
    /** Long enough for a click to be one made anew (Nookworks' HeldClick counts three to six ticks as the same press). */
    private static final int ANEW = 12;

    // ---- helpers ----

    /** A survival player with nothing in hand, standing clear of what is clicked. */
    private static DrinkGameTests.Guest visitor(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        player.getInventory().clearContent();
        Vec3 stand = helper.absoluteVec(new Vec3(5.5, 1, 5.5));
        player.snapTo(stand.x, stand.y, stand.z);
        return player;
    }

    /** {@code player} clicks with whatever the main hand holds by now, as a held button does, at a pixel of the block at {@code at}. */
    private static void click(GameTestHelper helper, DrinkGameTests.Guest player, BlockPos at, double x, double y, double z, Direction face) {
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + x / 16, abs.getY() + y / 16, abs.getZ() + z / 16), face, abs, false));
    }

    private static DrinkMachineBlockEntity machine(GameTestHelper helper, BlockPos at, DrinkMachineBlock block) {
        helper.setBlock(at, block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(at, DrinkMachineBlockEntity.class);
    }

    /**
     * The last {@code thing} in hand put in by {@code click}; the button held on, the empty hand of the same press takes
     * nothing back; pressed anew, it does. {@code there} counts what is in the block.
     */
    private static void staysPut(GameTestHelper helper, DrinkGameTests.Guest player, Item thing, Runnable click, IntSupplier there) {
        int before = there.getAsInt();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(thing));
        click.run();
        check(helper, there.getAsInt() == before + 1 && player.getInventory().isEmpty(), "the last one in hand goes in: " + there.getAsInt());
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, there.getAsInt() == before + 1 && player.getInventory().isEmpty(),
                    "the button held, it stays there: " + there.getAsInt() + " there, in hand " + player.getMainHandItem());
            helper.runAfterDelay(HELD, () -> {
                click.run();
                check(helper, there.getAsInt() == before + 1 && player.getInventory().isEmpty(), "held on, too: " + there.getAsInt());
                helper.runAfterDelay(ANEW, () -> {
                    click.run();
                    check(helper, there.getAsInt() == before && player.getInventory().countItem(thing) == 1,
                            "pressed anew, it comes back: " + there.getAsInt());
                    helper.succeed();
                });
            });
        });
    }

    // ---- D1: a placing refused after the fact ----

    // ---- D2: one press is one thing ----

    /** D2. The last bottle put in a Wine Rack slid out again, the button held 0.2 seconds. */
    private static void heldAtTheWineRack(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, DrinkBar.WINE_RACKS.get("spruce").get().defaultBlockState());
        WineRackBlockEntity rack = helper.getBlockEntity(at, WineRackBlockEntity.class);
        staysPut(helper, player, DrinkBottling.BOTTLED_RED_WINE.get(), () -> click(helper, player, at, 8, 12, 0, Direction.NORTH), rack::count);
    }

    /** D2. So did one put on a Back Bar Shelf. */
    private static void heldAtTheShelf(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.BACK_BAR_SHELVES.get("dark_oak").get().defaultBlockState().setValue(BackBarShelfBlock.FACING, Direction.NORTH));
        BackBarShelfBlockEntity shelf = helper.getBlockEntity(at, BackBarShelfBlockEntity.class);
        staysPut(helper, player, DrinkBottling.BOTTLED_RED_WINE.get(), () -> click(helper, player, at, 2.7, 12, 11.5, Direction.NORTH), shelf::count);
    }

    /** D2. And a glass hung in a Stemware Rack. */
    private static void heldAtTheStemwareRack(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 3, 3);
        helper.setBlock(at.above(), Blocks.STONE);
        helper.setBlock(at, DrinkBar.STEMWARE_RACKS.get("dark_oak").get().defaultBlockState());
        StemwareRackBlockEntity rack = helper.getBlockEntity(at, StemwareRackBlockEntity.class);
        staysPut(helper, player, ModBlocks.WINE_GLASS.get().asItem(), () -> click(helper, player, at, 12, 10, 8, Direction.DOWN), rack::count);
    }

    /** D2. And a bottle set down beside another. */
    private static void heldAtStandingBottles(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos table = new BlockPos(2, 1, 2);
        BlockPos at = table.above();
        helper.setBlock(table, Blocks.OAK_PLANKS);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()));
        player.setShiftKeyDown(true);
        click(helper, player, table, 8, 16, 8, Direction.UP);
        player.setShiftKeyDown(false);
        check(helper, helper.getBlockState(at).is(DrinkBottling.STANDING_BOTTLES.get()), "a first bottle stands there: " + helper.getBlockState(at));
        staysPut(helper, player, DrinkBottling.BOTTLED_RED_WINE.get(), () -> {
            double[][] spots = StandingBottlesBlock.spots(helper.getBlockState(at)); // the last one set down is aimed at
            click(helper, player, at, spots[spots.length - 1][0], 5, spots[spots.length - 1][1], Direction.NORTH);
        }, () -> helper.getBlockState(at).getValue(StandingBottlesBlock.COUNT));
    }

    /**
     * D2, the other way round: a bottle drawn out by an empty hand went into the hand's own slot, the first free one, and
     * the held button put it back, and drew it out again, for as long as it was down.
     */
    private static void heldDrawingOut(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, DrinkBar.WINE_RACKS.get("spruce").get().defaultBlockState());
        WineRackBlockEntity rack = helper.getBlockEntity(at, WineRackBlockEntity.class);
        Item wine = DrinkBottling.BOTTLED_RED_WINE.get();
        rack.put(4, new ItemStack(wine));
        Runnable drawn = () -> {
            click(helper, player, at, 8, 12, 0, Direction.NORTH);
            check(helper, rack.count() == 0 && player.getInventory().countItem(wine) == 1,
                    "drawn out, and out it stays while the button is held: " + rack.count() + " in the rack");
        };
        drawn.run();
        helper.runAfterDelay(HELD, () -> {
            drawn.run();
            helper.runAfterDelay(HELD, () -> {
                drawn.run();
                helper.succeed();
            });
        });
    }

    /** D2. The last grapes put in a Crusher, the button held: its screen opened over it. Pressed anew, it opens. */
    private static void heldFilling(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity crusher = machine(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get());
        Runnable click = () -> click(helper, player, at, 8, 7, 2, Direction.NORTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 3));
        click.run();
        check(helper, crusher.getItem(CrusherDestemmerBlockEntity.INPUT).getCount() == 3 && player.getMainHandItem().isEmpty(), "the grapes go in");
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, player.containerMenu == player.inventoryMenu, "the button held, no screen opens over the machine just filled");
            helper.runAfterDelay(ANEW, () -> {
                click.run();
                check(helper, player.containerMenu instanceof DrinkMenu, "pressed anew, its screen opens");
                player.closeContainer();
                helper.succeed();
            });
        });
    }

    /**
     * D2. Sneaking, the last bean put in a Coffee Roaster: held on, all the beans in it came out into the hand - and those,
     * held on, went back in one by one.
     */
    private static void heldSneaking(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity roaster = machine(helper, at, DrinkCafe.COFFEE_ROASTER.get());
        Item beans = DrinkCafe.GREEN_COFFEE_BEANS.get();
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(beans, 4));
        IntSupplier inside = () -> roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount();
        IntSupplier held = () -> player.getInventory().countItem(beans);
        Runnable click = () -> {
            player.setShiftKeyDown(true);
            click(helper, player, at, 7, 16, 8, Direction.UP); // its hopper
            player.setShiftKeyDown(false);
        };
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(beans));
        click.run();
        check(helper, inside.getAsInt() == 5 && held.getAsInt() == 0, "sneaking, the last bean goes in: " + inside.getAsInt());
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, inside.getAsInt() == 5 && held.getAsInt() == 0, "the button held, nothing comes out again: " + held.getAsInt() + " in hand");
            helper.runAfterDelay(ANEW, () -> {
                click.run();
                check(helper, inside.getAsInt() == 0 && held.getAsInt() == 5, "pressed anew, what is in it comes out: " + held.getAsInt());
                helper.runAfterDelay(HELD, () -> {
                    click.run();
                    check(helper, inside.getAsInt() == 0 && held.getAsInt() == 5, "and held on, none goes back in: " + inside.getAsInt() + " inside");
                    helper.succeed();
                });
            });
        });
    }

    /** D2. The leaves done on a Tea Tray taken up, the button held: the empty tray's screen opened. */
    private static void heldAtTheTeaTray(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity tray = machine(helper, at, DrinkCafe.TEA_TRAY.get());
        Item leaves = DrinkCafe.OXIDIZED_TEA_LEAVES.get();
        tray.setItem(TeaTrayBlockEntity.OUTPUT, new ItemStack(leaves, 4));
        Runnable click = () -> click(helper, player, at, 8, 2, 8, Direction.UP);
        click.run();
        check(helper, player.getInventory().countItem(leaves) == 4 && tray.getItem(TeaTrayBlockEntity.OUTPUT).isEmpty(), "the leaves come up");
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, player.containerMenu == player.inventoryMenu, "the button held, no screen opens");
            check(helper, player.getInventory().countItem(leaves) == 4, "and the leaves stay with the player");
            helper.succeed();
        });
    }

    /**
     * D2, what is to stay (it passes today): the last grapes put in with a click on the Crusher's handle, and held on, the
     * handle turns - "Machines worked by holding the button are left out" (Nookworks' decisions, One press is one thing).
     */
    private static void heldAtTheHandle(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity crusher = machine(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get());
        Runnable click = () -> click(helper, player, at, 15, 8, 8, Direction.EAST);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.grapes().get(), 8));
        click.run();
        check(helper, crusher.done() == 0 && player.getMainHandItem().isEmpty(), "the grapes go in");
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, crusher.done() == 1, "the button held, the handle turns: " + crusher.done());
            helper.succeed();
        });
    }

    /**
     * A bucket poured in, and the button held a moment: the same press drew it out again, and poured it in (2026-12-25). It stays in
     * as long as the button is held; pressed anew, it comes out, and stays out.
     */
    private static void pouredStaysIn(GameTestHelper helper, DrinkGameTests.Guest player, Item full, Runnable click, IntSupplier amount) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(full));
        click.run();
        check(helper, amount.getAsInt() == 1_000 && player.getMainHandItem().is(Items.BUCKET), "poured in: " + amount.getAsInt() + ", " + player.getMainHandItem());
        helper.runAfterDelay(HELD, () -> {
            click.run();
            check(helper, amount.getAsInt() == 1_000 && player.getMainHandItem().is(Items.BUCKET), "the button held, it stays in: " + amount.getAsInt());
            helper.runAfterDelay(HELD, () -> {
                click.run();
                check(helper, amount.getAsInt() == 1_000, "held on, too: " + amount.getAsInt());
                helper.runAfterDelay(ANEW, () -> {
                    click.run();
                    check(helper, amount.getAsInt() == 0 && player.getMainHandItem().is(full), "pressed anew, it comes out: " + amount.getAsInt());
                    helper.runAfterDelay(HELD, () -> {
                        click.run();
                        check(helper, amount.getAsInt() == 0 && player.getMainHandItem().is(full), "and held, stays in the hand: " + amount.getAsInt());
                        // another slot's bucket, as quickly, is another press
                        player.getInventory().setSelectedSlot(player.getInventory().getSelectedSlot() + 1);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(full));
                        helper.runAfterDelay(HELD, () -> {
                            click.run();
                            check(helper, amount.getAsInt() == 1_000, "the next slot's goes in at once: " + amount.getAsInt());
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    private static void heldAtTheTank(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity still = machine(helper, at, DrinkMachines.POT_STILL.get()); // cold: it makes nothing meanwhile
        pouredStaysIn(helper, player, DrinkLiquids.of(Liquid.WASH).bucket().get(), () -> click(helper, player, at, 8, 8, 1, Direction.NORTH),
                () -> still.tanks().getFirst().amount());
    }

    private static void heldAtTheKeg(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.KEG.get());
        var keg = helper.getBlockEntity(at, dev.nookcask.bar.KegBlockEntity.class);
        pouredStaysIn(helper, player, DrinkLiquids.of(Liquid.BEER).bucket().get(), () -> click(helper, player, at, 8, 8, 1, Direction.NORTH), keg::amount);
    }

    private static void heldAtTheTeapot(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.TEAPOT.get());
        var pot = helper.getBlockEntity(at, dev.nookcask.bar.TeapotBlockEntity.class);
        pouredStaysIn(helper, player, Items.WATER_BUCKET, () -> click(helper, player, at, 8, 4, 8, Direction.UP), () -> pot.contents().getAmount());
    }

    /**
     * A bag full to the last slot, the right bottles used on a Bottler with the wrong ones in it: those come into the hand they left (they
     * had been dropped at the player's feet), and the press held on does not put them back.
     */
    private static void heldWrongBottles(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        var bottler = (dev.nookcask.bottling.BottlerBlockEntity) machine(helper, at, DrinkBottling.BOTTLER.get());
        Item wine = DrinkBottling.EMPTY_WINE_BOTTLE.get(), spirits = DrinkBottling.EMPTY_SPIRITS_BOTTLE.get();
        Tanks.set(bottler.tanks().getFirst().handler(), DrinkLiquids.fluid(Liquid.VODKA), 1_000);
        bottler.setItem(dev.nookcask.bottling.BottlerBlockEntity.BOTTLES, new ItemStack(wine, 3));
        for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT));
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(spirits, 2));
        for (int i = 0; i < 4; i++) {
            helper.runAfterDelay(1 + i * HELD, () -> click(helper, player, at, 8, 8, 1, Direction.NORTH));
        }
        helper.runAfterDelay(2 + 4 * HELD, () -> {
            ItemStack in = bottler.getItem(dev.nookcask.bottling.BottlerBlockEntity.BOTTLES);
            check(helper, in.is(spirits) && in.getCount() == 2, "the right bottles are in it, and stay: " + in);
            check(helper, player.getMainHandItem().is(wine) && player.getMainHandItem().getCount() == 3, "the wrong ones are in the hand: " + player.getMainHandItem());
            helper.assertItemEntityNotPresent(wine);
            helper.succeed();
        });
    }

    /** What is to stay: with a stack of empty bottles in hand a held button fills one after another - and does not pour the last back. */
    private static void heldFillingBottles(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.KEG.get());
        var keg = helper.getBlockEntity(at, dev.nookcask.bar.KegBlockEntity.class);
        dev.nookworks.experience.Move.insertExactly(keg.tank(), net.neoforged.neoforge.transfer.fluid.FluidResource.of(DrinkLiquids.fluid(Liquid.BEER)), 2_000);
        Item beer = DrinkLiquids.of(Liquid.BEER).bottle().get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 3));
        for (int i = 0; i < 5; i++) { // (a lambda each: the game keeps one time for each Runnable)
            helper.runAfterDelay(1 + i * HELD, () -> click(helper, player, at, 8, 8, 1, Direction.NORTH));
        }
        helper.runAfterDelay(2 + 5 * HELD, () -> {
            check(helper, player.getInventory().countItem(beer) == 3 && keg.amount() == 1_250, "three bottles filled, five clicks of one press: "
                    + player.getInventory().countItem(beer) + " bottles, " + keg.amount() + " mB, " + player.getMainHandItem() + " in the hand; " + player.said);
            helper.succeed();
        });
    }

    /**
     * The handle turned with the empty bucket still in hand, the button held: past the last turn there is work for the bucket again,
     * and it had the rest of the wine out. Nor does it stop to draw what is made by the way: a press at the handle turns it.
     */
    private static void heldPastTheLastTurn(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        var bottler = (dev.nookcask.bottling.BottlerBlockEntity) machine(helper, at, DrinkBottling.BOTTLER.get());
        bottler.setItem(dev.nookcask.bottling.BottlerBlockEntity.BOTTLES, new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        bottler.setItem(dev.nookcask.bottling.BottlerBlockEntity.CLOSURES, new ItemStack(DrinkBottling.CORK.get()));
        var wine = bottler.tanks().getFirst();
        Tanks.set(wine.handler(), DrinkLiquids.fluid(Liquid.WHITE_WINE), 2_000);
        BlockPos beside = new BlockPos(3, 1, 5);
        DrinkMachineBlockEntity crusher = machine(helper, beside, DrinkMachines.CRUSHER_DESTEMMER.get());
        crusher.giveIn(new ItemStack(DrinkCrops.MERLOT.grapes().get(), 32));
        var must = crusher.tanks().getFirst();
        Tanks.set(must.handler(), DrinkLiquids.fluid(Liquid.RED_MUST), 900);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        int clicks = 12;
        for (int i = 0; i < clicks; i++) {
            helper.runAfterDelay(1 + i * HELD, () -> click(helper, player, at, 15.5, 8, 8, Direction.EAST));
            helper.runAfterDelay(1 + (clicks + 3 + i) * HELD, () -> click(helper, player, beside, 15.5, 8, 8, Direction.EAST));
        }
        helper.runAfterDelay(2 + clicks * HELD, () -> check(helper, wine.amount() == 1_250 && player.getMainHandItem().is(Items.BUCKET),
                "its one bottle filled, the rest stays in: " + wine.amount() + " mB, " + player.getMainHandItem()));
        helper.runAfterDelay(2 + (2 * clicks + 3) * HELD, () -> {
            check(helper, must.amount() > 1_000 && player.getMainHandItem().is(Items.BUCKET),
                    "a bucket's worth made by the way, the handle goes on turning: " + must.amount() + " mB, " + player.getMainHandItem());
            helper.succeed();
        });
    }

    // ---- D3, D4: sneaking, whose word counts ----

    /**
     * D3. Sneaking with an empty hand takes out what a machine holds and the empty glass off a Beer Tap - with a shield or a
     * torch in the other hand too, where the game does not ask the block (Nookworks' SneakEmptyHand is for its own blocks).
     */
    private static void otherHandFull(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(2, 1, 3);
        DrinkMachineBlockEntity roaster = machine(helper, at, DrinkCafe.COFFEE_ROASTER.get());
        BlockPos tapAt = new BlockPos(5, 2, 3);
        helper.setBlock(tapAt.below(), Blocks.STONE);
        helper.setBlock(tapAt, DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.FACING, Direction.EAST));
        BeerTapBlockEntity tap = helper.getBlockEntity(tapAt, BeerTapBlockEntity.class);
        for (Item other : List.of(Items.SHIELD, Items.TORCH)) {
            player.getInventory().clearContent();
            roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get(), 5));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.WINE_GLASS.get()));
            click(helper, player, tapAt, 13, 1, 8, Direction.UP);
            check(helper, CupStand.vessel(tap.glass().cup()) && player.getMainHandItem().isEmpty(), "a glass stands under the tap");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(other));
            player.setShiftKeyDown(true);
            click(helper, player, at, 7, 16, 8, Direction.UP); // the roaster's hopper
            check(helper, player.getMainHandItem().getCount() == 5 && roaster.getItem(CoffeeRoasterBlockEntity.INPUT).isEmpty(),
                    "with " + other + " in the other hand, the beans come out: " + player.getMainHandItem());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(helper, player, tapAt, 13, 1, 8, Direction.UP);
            check(helper, tap.glass().isEmpty() && CupStand.vessel(player.getMainHandItem()),
                    "with " + other + " in the other hand, the glass comes off the tap: " + player.getMainHandItem());
            player.setShiftKeyDown(false);
            check(helper, player.getOffhandItem().is(other), "the other hand keeps what it held");
        }
        helper.succeed();
    }

    /**
     * D4. A protection that says no to the block's use by setting it to FALSE, rather than cancelling the click: sneaking, a
     * stranger's bean went into the machine all the same (OneAtATime set it to TRUE again). The second half holds today, and
     * keeps D3's mend from letting that stranger take things out. As Nookworks' R7WandItemsTests.sneakLeavesARefusalStanding.
     */
    private static void refusedUse(GameTestHelper helper) {
        var player = visitor(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        DrinkMachineBlockEntity roaster = machine(helper, at, DrinkCafe.COFFEE_ROASTER.get());
        Item beans = DrinkCafe.GREEN_COFFEE_BEANS.get();
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getEntity() == player) {
                event.setUseBlock(TriState.FALSE);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickBlock.class, claim);
        DrinkGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(beans, 4));
        click(helper, player, at, 7, 16, 8, Direction.UP);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.INPUT).isEmpty() && player.getMainHandItem().getCount() == 4,
                "refused, nothing goes in: " + roaster.getItem(CoffeeRoasterBlockEntity.INPUT));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(beans, 5));
        click(helper, player, at, 7, 16, 8, Direction.UP);
        check(helper, roaster.getItem(CoffeeRoasterBlockEntity.INPUT).getCount() == 5 && player.getMainHandItem().isEmpty(),
                "refused, nothing comes out: " + player.getMainHandItem());
        player.setShiftKeyDown(false);
        helper.succeed();
    }
}
