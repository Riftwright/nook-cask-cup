package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.cafe.TeaRollerBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkVessels;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.Decimals;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Places a player got stuck, or was told the wrong cause (a review of every machine by hand, 2026-12-14): a plain pipe
 * that carried nothing out, a tank that took nothing more for a cupful left in it, a bottle lost over a belt, machines that
 * said "nothing to pour" or "already brewing" with the fuel or the power gone.
 */
final class SnagTests {
    private SnagTests() {}

    static void register() {
        test("snags_a_plain_pipe_carries_the_wine_out", 200, SnagTests::plainPipe);
        test("snags_a_cupful_left_in_a_tank_is_washed_out", SnagTests::dregs);
        test("snags_wine_a_bottle_could_take_is_not_washed_out", SnagTests::remnant);
        test("snags_a_cask_of_whisky_says_what_it_holds", SnagTests::cask);
        test("snags_a_named_bottle_rides_past_the_bottler", SnagTests::namedBottle);
        test("snags_the_samovar_says_what_it_wants", SnagTests::samovar);
        test("snags_the_espresso_machine_says_the_power_is_gone", SnagTests::espresso);
        test("snags_a_full_press_under_a_signal_says_so", SnagTests::heldPress);
        test("snags_a_comparator_at_the_upper_half_keeps_up", SnagTests::comparator);
        test("snags_a_beer_tap_set_down_pouring_stops", SnagTests::tap);
        test("snags_a_redstone_choice_only_where_it_does_something", SnagTests::redstoneChoice);
        test("snags_a_press_with_another_liquid_in_says_what_it_holds", SnagTests::pressHolds);
        test("snags_a_bottle_for_the_drink_takes_the_place_of_a_wrong_one", SnagTests::wrongBottle);
        test("snags_a_rest_short_of_a_bucket_names_the_glass_bottle", SnagTests::shortOfABucket);
        test("snags_a_drink_clicked_on_a_table_is_told_how_it_is_set_down", SnagTests::clickedOnATable);
        test("snags_setting_down_is_told_just_where_it_is_done", SnagTests::toldIsDone);
        test("snags_shelf_and_racks_say_what_they_take", SnagTests::shelfSays);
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

    private static void fill(DrinkMachineBlockEntity machine, int tank, Fluid fluid, int amount) {
        Tanks.set(machine.tanks().get(tank).handler(), fluid, amount);
    }

    private static String holds(DrinkMachineBlockEntity machine, int tank) {
        return Tanks.held(machine.tanks().get(tank).handler()).toString();
    }

    private static boolean holds(DrinkMachineBlockEntity machine, int tank, Fluid fluid, int amount) {
        return machine.tanks().get(tank).fluid() == fluid && machine.tanks().get(tank).amount() == amount;
    }

    private static List<String> keys(List<Component> said) {
        return said.stream().map(line -> line.getContents() instanceof TranslatableContents text ? text.getKey() : line.getString()).toList();
    }

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
    }

    /**
     * Copper Pipes laid from a Fermentation Tank to a Copper Tank, none turned with the Wrench, empty and asking for a
     * second what would go into what they join: the wine made then runs out by them. (The asking alone once marked the
     * side as one the tank is fed from, for good.) Real ticks.
     */
    private static void plainPipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FermentationTankBlockEntity tank = place(helper, new BlockPos(1, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.COPPER_TANK.get());
        for (int x = 2; x <= 3; x++) {
            BlockPos at = new BlockPos(x, 1, 3);
            helper.setBlock(at, Block.updateFromNeighbourShapes(ModBlocks.COPPER_PIPE.get().defaultBlockState(), level, helper.absolutePos(at)));
        }
        CopperTankBlockEntity far = helper.getBlockEntity(new BlockPos(4, 1, 3), CopperTankBlockEntity.class);
        helper.startSequence().thenExecuteAfter(25, () -> {
            check(helper, !tank.fedAt(Direction.EAST), "asked by an empty pipe what it would take, the tank is not fed from there");
            fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
        }).thenWaitUntil(() -> check(helper, far.amount() >= 900 && far.fluidHandler().getResource(0).getFluid() == fluid(Liquid.RED_WINE),
                "the wine runs through the pipes: " + far.amount() + " there, " + tank.tanks().get(1).amount() + " left"))
                .thenExecute(() -> {
                    int inPipes = 0;
                    for (int x = 2; x <= 3; x++) {
                        inPipes += helper.getBlockEntity(new BlockPos(x, 1, 3), FluidPipeBlockEntity.class).stored();
                    }
                    check(helper, tank.tanks().get(1).amount() + inPipes + far.amount() == 1_000, "none made or lost");
                }).thenSucceed();
    }

    /** Too little must for a batch, and juice poured in by hand: it washes the must out. Enough for one: it says what is in. */
    private static void dregs(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        ItemStack juice = new ItemStack(DrinkLiquids.of(Liquid.GRAPE_JUICE).bucket().get());
        fill(tank, 0, fluid(Liquid.RED_MUST), 300);
        use(helper, player, at, juice.copy());
        check(helper, holds(tank, 0, fluid(Liquid.RED_MUST), 300) && player.getMainHandItem().is(juice.getItem()), "a batch of must is kept: " + holds(tank, 0));
        check(helper, keys(said).equals(List.of("nookcask.machine.tank_holds")), "and it says what is in: " + keys(said));
        said.clear();
        fill(tank, 0, fluid(Liquid.RED_MUST), 100);
        use(helper, player, at, juice.copy());
        check(helper, holds(tank, 0, fluid(Liquid.GRAPE_JUICE), 1_000) && player.getMainHandItem().is(Items.BUCKET),
                "100 mB of must, never to be a batch, is washed out: " + holds(tank, 0));
        check(helper, said.isEmpty(), "nothing is said of it: " + keys(said));
        helper.succeed();
    }

    /**
     * Two glasses of wine left in a Bottler, short of a bottle: a bucket of beer does not wash them out, by hand or on its
     * screen (they were lost without a word: a reviewer, 2026-12-21); less than a glass, which no hand can take, it does.
     */
    private static void remnant(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        BottlerBlockEntity bottler = place(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        ItemStack beer = new ItemStack(DrinkLiquids.of(Liquid.BEER).bucket().get());
        for (boolean onScreen : new boolean[] {false, true}) {
            for (int left : new int[] {500, 249}) {
                fill(bottler, 0, fluid(Liquid.RED_WINE), left);
                said.clear();
                boolean poured;
                if (onScreen) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    dev.nookcask.machine.DrinkMenu.open(player, bottler);
                    var tabs = ((dev.nookcask.machine.DrinkMenu) player.containerMenu).tabs();
                    var slot = tabs.liquid().slot(dev.nookworks.menu.tab.LiquidTab.POUR);
                    slot.set(beer.copy());
                    for (int i = 0; i <= dev.nookworks.menu.tab.LiquidTab.TICKS; i++) {
                        tabs.tick(player);
                    }
                    poured = slot.getItem().is(Items.BUCKET);
                    slot.set(ItemStack.EMPTY);
                    player.closeContainer();
                } else {
                    use(helper, player, at, beer.copy());
                    poured = player.getMainHandItem().is(Items.BUCKET);
                    check(helper, keys(said).equals(left == 500 ? List.of("nookcask.machine.tank_holds") : List.of()), left + " mB of wine: " + keys(said));
                }
                boolean kept = left == 500;
                check(helper, poured != kept && holds(bottler, 0, fluid(kept ? Liquid.RED_WINE : Liquid.BEER), kept ? 500 : 1_000),
                        (onScreen ? "on its screen, " : "by hand, ") + left + " mB of wine: " + holds(bottler, 0) + ", poured " + poured);
            }
        }
        helper.succeed();
    }

    /**
     * A Bottler with wine bottles left in it, and vodka poured in: it needs a spirits bottle, it says, and a click with one was told
     * there was no room (a newcomer, 2026-12-25). The two change places, and so do corks and caps. A wrong one does not put the right
     * one out: it is told what is in there; and more of the same, that there is no room.
     */
    private static void wrongBottle(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        BottlerBlockEntity bottler = place(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        Item wine = DrinkBottling.EMPTY_WINE_BOTTLE.get(), spirits = DrinkBottling.EMPTY_SPIRITS_BOTTLE.get(), beer = DrinkBottling.EMPTY_BEER_BOTTLE.get();
        Item cork = DrinkBottling.CORK.get(), cap = DrinkBottling.CROWN_CAP.get();
        int most = new ItemStack(spirits).getMaxStackSize();
        bottler.giveIn(new ItemStack(wine, 3));
        bottler.giveIn(new ItemStack(cork, 5));
        fill(bottler, 0, fluid(Liquid.VODKA), 1_000);
        record Click(Item with, int count, boolean goes, @Nullable Item back, int backs, String says) {}
        for (Click click : List.of(new Click(beer, 2, false, null, 0, "nookcask.machine.slot_holds"), new Click(spirits, 2, true, wine, 3, ""),
                new Click(wine, 1, false, null, 0, "nookcask.machine.slot_holds"), new Click(spirits, most, true, null, 0, ""),
                new Click(spirits, 1, false, null, 0, "nookcask.machine.full"))) {
            said.clear();
            player.getInventory().clearContent();
            int before = bottler.getItem(BottlerBlockEntity.BOTTLES).getCount();
            use(helper, player, at, new ItemStack(click.with(), click.count()));
            ItemStack in = bottler.getItem(BottlerBlockEntity.BOTTLES);
            check(helper, keys(said).equals(click.says().isEmpty() ? List.of() : List.of(click.says())), click + " says " + keys(said));
            check(helper, click.goes() ? in.is(click.with()) : in.getCount() == before && player.getMainHandItem().getCount() == click.count(), click + ": in it " + in);
            check(helper, click.back() == null || player.getInventory().countItem(click.back()) == click.backs(), click + ": what was in it is the player's again");
            int all = in.getCount() + player.getInventory().countItem(in.getItem());
            check(helper, !click.goes() || all == click.count() + (click.back() == null ? before : 0), click + ": none made or lost, " + all);
        }
        Tanks.set(bottler.tanks().getFirst().handler(), fluid(Liquid.BEER), 1_000);
        player.getInventory().clearContent();
        use(helper, player, at, new ItemStack(cap, 4));
        check(helper, bottler.getItem(BottlerBlockEntity.CLOSURES).is(cap) && player.getInventory().countItem(cork) == 5, "caps in the place of the corks, for beer");
        helper.succeed();
    }

    /** What is left short of a bucket, but not of a glass bottle: the bucket is told so. Of must, which has no bottle, only how little it is. */
    private static void shortOfABucket(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BottlerBlockEntity bottler = place(helper, new BlockPos(1, 1, 3), DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        BlockPos kegAt = new BlockPos(5, 1, 3);
        helper.setBlock(kegAt, DrinkBar.KEG.get());
        var keg = helper.getBlockEntity(kegAt, dev.nookcask.bar.KegBlockEntity.class);
        String plain = "nookcask.machine.too_little_for", bottle = "nookcask.machine.too_little_for_bucket";
        for (int left : new int[] {500, 249}) {
            fill(bottler, 0, fluid(Liquid.WHITE_WINE), left);
            fill(tank, 0, fluid(Liquid.RED_MUST), left);
            Tanks.set(keg.tank(), fluid(Liquid.BEER), left);
            for (BlockPos at : List.of(new BlockPos(1, 1, 3), new BlockPos(3, 1, 3), kegAt)) {
                said.clear();
                use(helper, player, at, new ItemStack(Items.BUCKET));
                String wanted = left == 500 && at.getX() != 3 ? bottle : plain;
                check(helper, keys(said).equals(List.of(wanted)) && player.getMainHandItem().is(Items.BUCKET), left + " mB, at x " + at.getX() + ": " + said);
                check(helper, said.getFirst().getContents() instanceof TranslatableContents line && line.getArgs()[0].equals(Decimals.grouped(left)) && line.getArgs()[1].equals(Decimals.grouped(1_000)),
                        "how much there is, and how much a bucket takes: " + said);
            }
        }
        said.clear();
        Tanks.set(keg.tank(), Fluids.EMPTY, 0);
        use(helper, player, kegAt, new ItemStack(Items.BUCKET));
        check(helper, keys(said).equals(List.of("message.nookcask.keg.too_little")), "an empty keg: " + keys(said));
        helper.succeed();
    }

    /**
     * A full mug, a bottle of ours, a glass bottle of tea clicked on a table: nothing was drunk and nothing said (a newcomer, 2026-12-25).
     * Let go at once it is told that it is set down sneaking; held on for a while, or clicked at a wall, not. An empty bottle is told at
     * the click, and set down sneaking says nothing. An empty mug goes down at a click, as ever.
     */
    private static void clickedOnATable(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        ServerLevel level = helper.getLevel();
        BlockPos table = new BlockPos(3, 1, 3), abs = helper.absolutePos(table);
        helper.setBlock(table, DrinkBar.COUNTERS.get("oak").get());
        player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1);
        ItemStack mug = new ItemStack(DrinkVessels.BEER_MUG.get());
        BlockHitResult top = new BlockHitResult(Vec3.atBottomCenterOf(abs.above()), Direction.UP, abs, false);
        String word = "message.nookcask.set_down";
        for (ItemStack drink : List.of(HandDrinks.filled(mug, fluid(Liquid.BEER)), HandDrinks.filled(new ItemStack(ModBlocks.WINE_GLASS.get()), fluid(Liquid.RED_WINE)),
                new ItemStack(DrinkBottling.BOTTLED_VODKA.get()), new ItemStack(DrinkLiquids.of(Liquid.BLACK_TEA).bottle().get()))) {
            for (boolean atTable : new boolean[] {true, false}) {
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, atTable ? Vec3.atBottomCenterOf(abs.above()) : Vec3.atCenterOf(abs));
                for (int ticks : new int[] {0, 4, 12}) {
                    said.clear();
                    net.neoforged.neoforge.event.EventHooks.onUseItemStop(player, drink, drink.getUseDuration(player) - ticks);
                    check(helper, keys(said).equals(atTable && ticks < 7 ? List.of(word) : List.of()), drink + ", let go after " + ticks + " ticks, at its "
                            + (atTable ? "top" : "side") + ": " + keys(said));
                }
            }
        }
        // the whole of a click: the block does nothing with it, the drink is begun and let go
        said.clear();
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atBottomCenterOf(abs.above()));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.BOTTLED_VODKA.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        check(helper, said.isEmpty(), "a drink begun says nothing: " + keys(said));
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        check(helper, player.isUsingItem(), "it is being drunk");
        player.releaseUsingItem();
        check(helper, keys(said).equals(List.of(word)), "let go at once: " + keys(said));
        // an empty bottle, and then sneaking
        said.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        check(helper, keys(said).equals(List.of(word)) && helper.getBlockState(table.above()).isAir(), "an empty bottle: " + keys(said));
        said.clear();
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        player.setShiftKeyDown(false);
        check(helper, said.isEmpty() && helper.getBlockState(table.above()).is(DrinkBottling.STANDING_BOTTLES.get()), "set down sneaking: " + keys(said));
        helper.setBlock(table.above(), Blocks.AIR);
        player.setItemInHand(InteractionHand.MAIN_HAND, mug);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        check(helper, said.isEmpty() && helper.getBlockState(table.above()).is(DrinkVessels.BEER_MUG.get()), "an empty mug goes down at a click: " + keys(said));
        helper.succeed();
    }

    /**
     * Drinks, bottles and a Teapot on top of whatever there is: that sneaking sets a thing down is said just where a sneaking use then does
     * (it was said of a Teapot on a carpet, and of a glass where four things stood already: a second read of the code, 2026-12-25).
     */
    private static void toldIsDone(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        ServerLevel level = helper.getLevel();
        BlockPos on = new BlockPos(3, 2, 3), abs = helper.absolutePos(on);
        Block table = DrinkBar.COUNTERS.get("oak").get();
        ItemStack glass = new ItemStack(ModBlocks.WINE_GLASS.get()), corked = new ItemStack(DrinkBottling.BOTTLED_VODKA.get());
        ItemStack tea = new ItemStack(DrinkLiquids.of(Liquid.BLACK_TEA).bottle().get());
        // what is clicked, and what stands on it: things set down one by one by this very player
        record Top(Block under, List<ItemStack> on, @Nullable Block other) {}
        List<Top> tops = new ArrayList<>();
        for (Block under : List.of(table, Blocks.OAK_FENCE, Blocks.CAMPFIRE, Blocks.OAK_SLAB, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.WHITE), Blocks.GLASS_PANE, Blocks.HOPPER)) {
            tops.add(new Top(under, List.of(), null));
        }
        for (Block other : List.of(Blocks.CANDLE, Blocks.TORCH, Blocks.SNOW, Blocks.FLOWER_POT)) {
            tops.add(new Top(table, List.of(), other));
        }
        for (ItemStack thing : List.of(glass, corked, tea)) {
            for (int many : new int[] {1, 3, 4}) {
                tops.add(new Top(table, java.util.Collections.nCopies(many, thing), null));
            }
        }
        tops.add(new Top(table, List.of(glass, corked, tea), null));
        tops.add(new Top(table, List.of(corked, corked, corked, glass), null));
        tops.add(new Top(table, List.of(corked, glass, tea, glass), null));
        ItemStack saucer = new ItemStack(DrinkVessels.SAUCER.get()), cup = new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP.get());
        for (List<ItemStack> things : List.of(List.of(saucer), List.of(saucer, saucer, saucer, saucer), List.of(corked, glass, tea, saucer), List.of(cup, cup, cup, cup))) {
            tops.add(new Top(table, things, null));
        }
        int told = 0, untold = 0;
        for (Top top : tops) {
            for (ItemStack held : List.of(HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), fluid(Liquid.BEER)), HandDrinks.filled(glass, fluid(Liquid.RED_WINE)),
                    HandDrinks.filled(cup, fluid(Liquid.BLACK_TEA)), corked, new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()), tea,
                    new ItemStack(DrinkBar.TEAPOT_ITEM.get()))) {
                helper.setBlock(on.above(), Blocks.AIR);
                helper.setBlock(on, top.under());
                double high = level.getBlockState(abs).getShape(level, abs).max(Direction.Axis.Y);
                BlockHitResult hit = new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + high, abs.getZ() + 0.5), Direction.UP, abs, false);
                for (ItemStack thing : top.on()) {
                    player.setShiftKeyDown(!thing.is(glass.getItem()));
                    player.setItemInHand(InteractionHand.MAIN_HAND, thing.copy());
                    player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                }
                if (top.other() != null) {
                    helper.setBlock(on.above(), top.other());
                }
                BlockState before = level.getBlockState(abs.above());
                boolean teapot = held.is(DrinkBar.TEAPOT_ITEM.get());
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, held.copy());
                said.clear();
                if (teapot) {
                    if (player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction()) {
                        player.closeContainer();
                        continue; // the block's own click: a hopper opens
                    }
                } else {
                    dev.nookcask.drink.SetDownWords.clicked(player, abs, Direction.UP, player.getMainHandItem());
                }
                boolean says = keys(said).contains(teapot ? "message.nookcask.teapot.set_down" : "message.nookcask.set_down");
                player.setShiftKeyDown(true);
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                boolean down = player.getMainHandItem().isEmpty();
                check(helper, says == down, held + " on " + top.under() + " with " + before + ": " + (says ? "told, but not set down" : "not told, though it can be set down"));
                told += says ? 1 : 0;
                untold += says ? 0 : 1;
            }
        }
        check(helper, told > 40 && untold > 40, "both are seen: " + told + " told, " + untold + " not");
        helper.succeed();
    }

    /**
     * An empty glass at the front of a Back Bar Shelf or a Wine Rack, a mug at a Stemware Rack: what they take is said (they had turned
     * them away in silence: a newcomer, 2026-12-25). Nothing is said of what they take, of a drink, of a plank, or at a shelf's top.
     */
    private static void shelfSays(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos shelf = new BlockPos(1, 2, 3), rack = new BlockPos(3, 2, 3), glasses = new BlockPos(5, 2, 3);
        helper.setBlock(shelf, DrinkBar.BACK_BAR_SHELVES.get("oak").get());
        helper.setBlock(rack, DrinkBar.WINE_RACKS.get("oak").get());
        helper.setBlock(glasses.above(), Blocks.STONE);
        helper.setBlock(glasses, DrinkBar.STEMWARE_RACKS.get("oak").get());
        ItemStack mug = new ItemStack(DrinkVessels.BEER_MUG.get()), whisky = new ItemStack(DrinkVessels.WHISKY_GLASS.get()), wine = new ItemStack(ModBlocks.WINE_GLASS.get());
        ItemStack bottle = new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()), beer = HandDrinks.filled(mug, fluid(Liquid.BEER)), plank = new ItemStack(Items.OAK_PLANKS);
        String bottles = "message.nookcask.rack.bottles_only", wines = "message.nookcask.rack.wine_glasses_only";
        record Click(BlockPos at, ItemStack with, String says) {}
        for (Click click : List.of(new Click(shelf, whisky, bottles), new Click(shelf, mug, bottles), new Click(shelf, wine, bottles), new Click(shelf, beer, ""),
                new Click(shelf, plank, ""), new Click(rack, wine, bottles), new Click(rack, plank, ""), new Click(glasses, mug, wines),
                new Click(glasses, whisky, wines), new Click(glasses, bottle, wines), new Click(glasses, plank, ""), new Click(shelf, bottle, ""),
                new Click(rack, bottle, ""), new Click(glasses, wine, ""))) {
            said.clear();
            use(helper, player, click.at(), click.with().copy());
            check(helper, keys(said).equals(click.says().isEmpty() ? List.of() : List.of(click.says())), click + " says " + keys(said));
            boolean taken = click.says().isEmpty() && click.with() != beer;
            check(helper, player.getMainHandItem().isEmpty() == taken, click + ": in the hand after it " + player.getMainHandItem()); // (a plank is laid beside)
            for (Direction side : Direction.values()) { // the plank
                if (!click.at().relative(side).equals(glasses.above())) {
                    helper.setBlock(click.at().relative(side), Blocks.AIR);
                }
            }
        }
        said.clear();
        BlockPos abs = helper.absolutePos(shelf);
        player.setItemInHand(InteractionHand.MAIN_HAND, whisky.copy());
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atBottomCenterOf(abs.above()), Direction.UP, abs, false));
        check(helper, said.isEmpty(), "on a shelf's top, a word about what stands in it is none of the glass's: " + keys(said));
        helper.succeed();
    }

    /** New make at a cask with whisky in it: not "does not go in", but that the whisky is still there. Water, the control, does not. */
    private static void cask(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        OakCaskBlockEntity cask = place(helper, at, DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        fill(cask, 0, fluid(Liquid.WHISKY), 1_000);
        use(helper, player, at, new ItemStack(DrinkLiquids.of(Liquid.NEW_MAKE).bucket().get()));
        use(helper, player, at, new ItemStack(Items.WATER_BUCKET));
        check(helper, keys(said).equals(List.of("nookcask.machine.tank_holds", "nookcask.machine.not_this_liquid"))
                && holds(cask, 0, fluid(Liquid.WHISKY), 1_000), "whisky still in, then not this: " + keys(said) + " " + holds(cask, 0));
        // empty, what it does take is told as well (a newcomer took the cask for the place where wine goes, 2026-12-25)
        said.clear();
        fill(cask, 0, Fluids.EMPTY, 0);
        use(helper, player, at, new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bucket().get()));
        BlockPos beside = new BlockPos(5, 1, 3);
        place(helper, beside, DrinkCafe.COCOA_POT.get(), DrinkMachineBlockEntity.class);
        use(helper, player, beside, new ItemStack(Items.WATER_BUCKET));
        check(helper, said.stream().map(SnagTests::asked).toList().equals(List.of("nookcask.machine.not_this_liquid nookcask.oak_cask.idle",
                "nookcask.machine.not_this_liquid nookcask.cocoa_pot.no_milk")), "wine at an empty cask, water at an empty pot: " + said);
        helper.succeed();
    }

    /** The keys of the two lines in "not this, but ...". */
    private static String asked(Component said) {
        return said.getContents() instanceof TranslatableContents line && line.getKey().equals("nookcask.machine.not_this_but")
                ? String.join(" ", keys(List.of((Component) line.getArgs()[0], (Component) line.getArgs()[1]))) : said.toString();
    }

    /**
     * Over a belt, plain wine bottles in the Bottler: one with a name of its own cannot join them and stays on the belt
     * (it was taken off it and lost); a plain one, the control, is taken.
     */
    private static void namedBottle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos belt = new BlockPos(3, 1, 3);
        helper.setBlock(belt, TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.EAST));
        BlockPos at = belt.above();
        BottlerBlockEntity bottler = place(helper, at, DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        level.setBlock(helper.absolutePos(at), Block.updateFromNeighbourShapes(helper.getBlockState(at), level, helper.absolutePos(at)), Block.UPDATE_ALL);
        check(helper, bottler.onBelt(), "it stands over the belt");
        fill(bottler, 0, fluid(Liquid.RED_WINE), 3 * 750);
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 3));
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        Vec3 under = helper.absoluteVec(new Vec3(3.5, 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05, 3.5));
        ItemStack named = new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 2);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("1964"));
        ItemEntity riding = new ItemEntity(level, under.x, under.y, under.z, named, 0, 0, 0);
        level.addFreshEntity(riding);
        DrinkMachineBlockEntity.serverTick(level, helper.absolutePos(at), helper.getBlockState(at), bottler);
        check(helper, riding.isAlive() && riding.getItem().getCount() == 2 && bottler.getItem(BottlerBlockEntity.BOTTLES).getCount() == 1,
                "both named bottles ride on: " + riding.getItem());
        riding.setItem(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 4));
        DrinkMachineBlockEntity.serverTick(level, helper.absolutePos(at), helper.getBlockState(at), bottler);
        check(helper, riding.getItem().getCount() == 2 && bottler.getItem(BottlerBlockEntity.BOTTLES).getCount() == 3,
                "two plain ones are taken, as many as it can fill: " + riding.getItem() + ", " + bottler.getItem(BottlerBlockEntity.BOTTLES));
        helper.succeed();
    }

    /** An empty hand at a Samovar with no tea yet hears what it waits for; a lava bucket is fuel to it by hand, as by a hopper. */
    private static void samovar(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        SamovarBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), SamovarBlockEntity.class);
        said.add(samovar.said()); // as its screen and Jade say it
        samovar.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get()));
        said.add(samovar.said());
        fill(samovar, 0, Fluids.WATER, 1_000);
        said.add(samovar.said());
        check(helper, keys(said).equals(List.of("nookcask.samovar.idle", "nookcask.machine.no_water", "nookcask.samovar.no_fuel")),
                "it asks for leaves, water, then fuel: " + keys(said));
        said.clear();
        use(helper, player, at, new ItemStack(Items.LAVA_BUCKET));
        check(helper, samovar.getItem(SamovarBlockEntity.FUEL).is(Items.LAVA_BUCKET) && player.getMainHandItem().isEmpty() && said.isEmpty(),
                "a lava bucket goes in as fuel: " + samovar.getItem(SamovarBlockEntity.FUEL) + " " + keys(said));
        fill(samovar, 1, fluid(Liquid.BLACK_TEA), 500);
        samovar.setItem(SamovarBlockEntity.LEAVES, ItemStack.EMPTY);
        check(helper, keys(List.of(samovar.said())).equals(List.of("nookcask.samovar.has_tea")), "with tea made, it asks for a cup: " + samovar.said());
        helper.succeed();
    }

    /** Its button with no cup asks for one; a cup under way and the power gone, it says so, not that it is busy. */
    private static void espresso(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        CoffeeMachineBlockEntity machine = place(helper, at, DrinkCafe.COFFEE_MACHINE.get(), CoffeeMachineBlockEntity.class);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 2));
        fill(machine, 0, Fluids.WATER, 1_000);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        button(helper, player, at);
        check(helper, !machine.brewing() && keys(said).equals(List.of("nookcask.cafe.no_cup")), "its button asks for a cup: " + keys(said));
        said.clear();
        machine.setItem(CoffeeMachineBlockEntity.CUP, new ItemStack(dev.nookcask.registry.DrinkVessels.COFFEE_CUP_ITEM.get()));
        button(helper, player, at);
        check(helper, machine.brewing() && said.isEmpty() && player.containerMenu == player.inventoryMenu, "it brews: " + keys(said));
        DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        button(helper, player, at);
        machine.energy().set(0);
        DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        button(helper, player, at);
        check(helper, keys(said).equals(List.of("nookcask.coffee_machine.brewing", "nookcask.cafe.no_cable")),
                "how far it is, then that the power is gone: " + keys(said));
        helper.succeed();
    }

    /** An empty hand on the machine's front, where its button is over the cup. */
    private static void button(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + 12.5 / 16, abs.getY() + 6.5 / 16, abs.getZ() + 6.0 / 16), Direction.NORTH, abs, false));
    }

    /** A press whose tank is full because a signal keeps it shut says the signal is why; the signal gone, that it is full. */
    private static void heldPress(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        BasketPressBlockEntity press = place(helper, at, DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get()));
        fill(press, 0, fluid(Liquid.RED_WINE), BasketPressBlockEntity.CAPACITY);
        helper.setBlock(at.east(), Blocks.REDSTONE_BLOCK);
        check(helper, keys(List.of(press.said())).equals(List.of("gui.nookworks.machine.status.redstone")), "under a signal: " + press.said());
        helper.setBlock(at.east(), Blocks.AIR);
        check(helper, keys(List.of(press.said())).equals(List.of("nookcask.machine.tank_full")), "without one: " + press.said());
        helper.succeed();
    }

    /** A comparator against a Fermentation Tank's upper half reads the wine as it is let out, as one at its foot does. Real ticks. */
    private static void comparator(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        fill(tank, 1, fluid(Liquid.RED_WINE), 4_000);
        BlockPos reads = at.above().west();
        helper.setBlock(reads.below(), Blocks.STONE);
        helper.setBlock(reads, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST));
        ComparatorBlockEntity comparator = helper.getBlockEntity(reads, ComparatorBlockEntity.class);
        helper.startSequence().thenExecuteAfter(6, () -> {
            fill(tank, 1, fluid(Liquid.RED_WINE), 3_900);
            fill(tank, 1, fluid(Liquid.RED_WINE), 4_000);
        }).thenExecuteAfter(6, () -> {
            check(helper, comparator.getOutputSignal() == 15, "full: " + comparator.getOutputSignal());
            fill(tank, 1, Fluids.EMPTY, 0);
        }).thenExecuteAfter(6, () -> check(helper, comparator.getOutputSignal() == 0, "empty: " + comparator.getOutputSignal())).thenSucceed();
    }

    /** Copied as it poured (/clone, a blueprint), a Beer Tap stops pouring, and takes a hand again. Real ticks. */
    private static void tap(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.OAK_PLANKS);
        helper.setBlock(at, DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.POURING, true));
        helper.startSequence().thenExecuteAfter(BeerTapBlock.POUR_TICKS + 5, () -> check(helper, helper.getBlockState(at).is(DrinkBar.BEER_TAP.get())
                && !helper.getBlockState(at).getValue(BeerTapBlock.POURING), "it stopped: " + helper.getBlockState(at))).thenSucceed();
    }

    /** A signal means nothing to a Tea Roller or a Coffee Roaster: neither offers the choice. */
    private static void redstoneChoice(GameTestHelper helper) {
        TeaRollerBlockEntity roller = place(helper, new BlockPos(2, 1, 3), DrinkCafe.TEA_ROLLER.get(), TeaRollerBlockEntity.class);
        CoffeeRoasterBlockEntity roaster = place(helper, new BlockPos(4, 1, 3), DrinkCafe.COFFEE_ROASTER.get(), CoffeeRoasterBlockEntity.class);
        check(helper, !roller.hasRedstoneMode(), "a Tea Roller offers a redstone choice that changes nothing");
        check(helper, !roaster.hasRedstoneMode(), "a Coffee Roaster offers a redstone choice that changes nothing");
        helper.succeed();
    }

    /** One glass of grape juice left in the press, and fermented skins put in to be pressed into red wine. */
    private static void pressHolds(GameTestHelper helper) {
        BasketPressBlockEntity press = place(helper, new BlockPos(3, 1, 3), DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        fill(press, 0, fluid(Liquid.GRAPE_JUICE), 250);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get()));
        check(helper, keys(List.of(press.said())).equals(List.of("nookcask.machine.tank_holds")),
                "250 of 4,000 mB of juice in the way: " + keys(List.of(press.said())));
        fill(press, 0, fluid(Liquid.RED_WINE), BasketPressBlockEntity.CAPACITY);
        check(helper, keys(List.of(press.said())).equals(List.of("nookcask.machine.tank_full")), "full of its own: " + keys(List.of(press.said())));
        helper.succeed();
    }
}
