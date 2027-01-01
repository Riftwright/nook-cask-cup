package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.bottling.Bottling;
import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.drive.BeltKind;
import dev.nookworks.drive.Belts;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bottling (the user, 2026-12-08: 瓶詰めは共用、コルクや専用瓶も): the Bottler fills a drink's own bottle and shuts it,
 * by turns of its handle, only with the right bottle and the right cork or cap; a bottle of wine pours its three glasses
 * and is left empty; beer is drunk from its bottle; bottles stand on a table and are taken back as they were.
 */
final class BottlingTests {
    private BottlingTests() {}

    static void register() {
        test("bottling_a_bottle_a_belt_keeps_off_the_table_is_not_doubled", BottlingTests::standingUnderABelt);
        test("bottling_the_bottler_fills_and_corks_by_turns", BottlingTests::fillsAndCorks);
        test("bottling_another_drink_starts_the_turns_over", BottlingTests::anotherDrink);
        test("bottling_needs_the_right_bottle_and_closure", BottlingTests::rightBottle);
        test("bottling_a_bottle_pours_its_glasses_then_is_empty", BottlingTests::pours);
        test("bottling_beer_is_drunk_from_the_bottle", BottlingTests::drunk);
        test("bottling_bottles_stand_on_a_table_and_are_taken_back", BottlingTests::standing);
        test("bottling_every_bottled_drink_holds_its_servings", BottlingTests::servingsAgree);
    }

    private static BottlerBlockEntity bottler(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, DrinkBottling.BOTTLER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(at, BottlerBlockEntity.class);
    }

    private static void turn(GameTestHelper helper, BottlerBlockEntity bottler, int n) {
        for (int i = 0; i < n; i++) {
            ((Crankable) bottler).turn(helper.getLevel());
        }
    }

    private static void fillsAndCorks(GameTestHelper helper) {
        BottlerBlockEntity bottler = bottler(helper, new BlockPos(1, 2, 1));
        check(helper, !bottler.wantsTurn(), "an empty bottler wants no turn");
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_000);
        check(helper, bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 2)).isEmpty()
                && bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 2)).isEmpty(), "bottles and corks go in by hand");
        check(helper, bottler.wantsTurn(), "with wine, a bottle and a cork, it wants turning");
        turn(helper, bottler, BottlerBlockEntity.TURNS - 1);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).isEmpty(), "not done before its turns");
        turn(helper, bottler, 1);
        ItemStack out = bottler.getItem(BottlerBlockEntity.OUTPUT);
        check(helper, out.is(DrinkBottling.BOTTLED_RED_WINE.get()) && ((BottledDrinkItem) out.getItem()).left(out) == 3,
                "a bottle of red wine of three glasses: " + out);
        check(helper, bottler.tanks().get(0).amount() == 250 && bottler.getItem(BottlerBlockEntity.BOTTLES).getCount() == 1
                && bottler.getItem(BottlerBlockEntity.CLOSURES).getCount() == 1, "three glasses, a bottle and a cork taken");
        check(helper, !bottler.wantsTurn(), "a quarter bucket is not a bottle's worth");
        check(helper, bottler.canTakeItemThroughFace(BottlerBlockEntity.OUTPUT, out, Direction.DOWN)
                && !bottler.canTakeItemThroughFace(BottlerBlockEntity.BOTTLES, out, Direction.DOWN), "the bottled drinks come out below");
        var drops = Block.getDrops(helper.getBlockState(new BlockPos(1, 2, 1)), helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)),
                bottler, null, ItemStack.EMPTY);
        check(helper, drops.stream().anyMatch(s -> s.is(DrinkBottling.BOTTLER_ITEM.get())), "it drops itself: " + drops);
        helper.succeed();
    }

    /**
     * Turns given for one drink do not count for another in the same bottle: red wine turned twice, then drawn off and
     * white wine poured in, takes its full turns (the bottle once came out after one).
     */
    private static void anotherDrink(GameTestHelper helper) {
        BottlerBlockEntity bottler = bottler(helper, new BlockPos(1, 2, 1));
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_000);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get(), 2));
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get(), 2));
        turn(helper, bottler, BottlerBlockEntity.TURNS - 1);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.WHITE_WINE), 1_000);
        turn(helper, bottler, 1);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).isEmpty(),
                "white wine after red: the red's turns do not count: " + bottler.getItem(BottlerBlockEntity.OUTPUT));
        turn(helper, bottler, BottlerBlockEntity.TURNS - 1);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).is(DrinkBottling.BOTTLED_WHITE_WINE.get()),
                "its own turns: a bottle of white wine: " + bottler.getItem(BottlerBlockEntity.OUTPUT));
        helper.succeed();
    }

    private static void rightBottle(GameTestHelper helper) {
        BottlerBlockEntity bottler = bottler(helper, new BlockPos(1, 2, 1));
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.BEER), 1_000);
        check(helper, !bottler.canPlaceItem(BottlerBlockEntity.BOTTLES, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)),
                "a plain glass bottle is not one of the line's");
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get()));
        check(helper, !bottler.wantsTurn(), "beer is not bottled in a wine bottle");
        bottler.removeItem(BottlerBlockEntity.BOTTLES, 1);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()));
        check(helper, !bottler.wantsTurn(), "nor shut with a cork");
        bottler.removeItem(BottlerBlockEntity.CLOSURES, 1);
        bottler.giveIn(new ItemStack(DrinkBottling.CROWN_CAP.get()));
        check(helper, bottler.wantsTurn(), "a beer bottle and a crown cap");
        turn(helper, bottler, BottlerBlockEntity.TURNS);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).is(DrinkBottling.BOTTLED_BEER.get())
                && bottler.tanks().get(0).amount() == 750, "a bottle of beer, a glass of it");
        check(helper, Bottling.of(DrinkLiquids.fluid(Liquid.RED_MUST)) == null
                && !bottler.tanks().get(0).handler().isValid(0, net.neoforged.neoforge.transfer.fluid.FluidResource.of(DrinkLiquids.fluid(Liquid.RED_MUST))),
                "must is not bottled, nor taken in");
        helper.succeed();
    }

    private static void pours(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, ModBlocks.WINE_GLASS.get().defaultBlockState().setValue(TablewareBlock.COUNT, 4));
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()));
        for (int place = 0; place < 3; place++) {
            double[] spot = TablewareBlock.spots(helper.getBlockState(at))[place];
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(abs.getX() + spot[0] / 16, abs.getY() + 0.1, abs.getZ() + spot[1] / 16), Direction.NORTH, abs, false));
            check(helper, TablewareBlock.liquid(helper.getLevel(), abs, place) == DrinkLiquids.fluid(Liquid.RED_WINE),
                    "glass " + place + " poured from the bottle");
        }
        check(helper, player.getMainHandItem().is(DrinkBottling.EMPTY_WINE_BOTTLE.get()),
                "three glasses poured, the empty bottle is left: " + player.getMainHandItem());
        helper.succeed();
    }

    private static void drunk(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.removeAllEffects();
        ItemStack beer = new ItemStack(DrinkBottling.BOTTLED_BEER.get());
        ItemStack left = beer.getItem().finishUsingItem(beer, helper.getLevel(), player);
        check(helper, player.hasEffect(DrinkEffects.TIPSY) && left.is(DrinkBottling.EMPTY_BEER_BOTTLE.get()),
                "drunk from the bottle: a glass of beer, the bottle left: " + left);
        ItemStack wine = new ItemStack(DrinkBottling.BOTTLED_WHISKY.get());
        ItemStack after = wine.getItem().finishUsingItem(wine, helper.getLevel(), player);
        check(helper, after.is(DrinkBottling.BOTTLED_WHISKY.get()) && ((BottledDrinkItem) after.getItem()).left(after) == 2,
                "a swig from a bottle of whisky leaves two glasses in it: " + after);
        helper.succeed();
    }

    private static void standing(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos table = new BlockPos(2, 1, 2);
        BlockPos at = table.above();
        helper.setBlock(table, Blocks.OAK_PLANKS);
        BlockPos abs = helper.absolutePos(table);
        ItemStack half = new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get());
        half.set(DrinkBottling.SERVINGS.get(), 2);
        ItemStack[] bottles = {half, new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()), new ItemStack(DrinkBottling.BOTTLED_VODKA.get())};
        player.setShiftKeyDown(true);
        for (ItemStack bottle : bottles) {
            player.setItemInHand(InteractionHand.MAIN_HAND, bottle.copy());
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
            check(helper, player.getMainHandItem().isEmpty(), "set down: " + bottle);
        }
        player.setShiftKeyDown(false);
        var stand = helper.getBlockEntity(at, StandingBottlesBlockEntity.class);
        check(helper, stand != null && stand.count() == 3 && helper.getBlockState(at).getValue(StandingBottlesBlock.COUNT) == 3,
                "three bottles stand on the table");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(at)), Direction.NORTH, helper.absolutePos(at), false));
        check(helper, stand.count() == 3 && !player.getMainHandItem().isEmpty(), "no room for a fourth");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        double[] first = StandingBottlesBlock.spots(helper.getBlockState(at))[0];
        BlockPos standAt = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(standAt.getX() + first[0] / 16, standAt.getY() + 0.3, standAt.getZ() + first[1] / 16),
                        Direction.NORTH, standAt, false));
        ItemStack back = player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(DrinkBottling.BOTTLED_RED_WINE.get()))
                .findFirst().orElse(ItemStack.EMPTY);
        check(helper, ((BottledDrinkItem) DrinkBottling.BOTTLED_RED_WINE.get()).left(back) == 2 && stand.count() == 2
                && helper.getBlockState(at).getValue(StandingBottlesBlock.COUNT) == 2, "taken back as it was, two glasses in it: " + back);
        helper.setBlock(table, Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            check(helper, helper.getBlockState(at).isAir(), "with the table gone they fall");
            long dropped = helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, at, 2).stream()
                    .filter(e -> e.getItem().is(DrinkBottling.EMPTY_BEER_BOTTLE.get()) || e.getItem().is(DrinkBottling.BOTTLED_VODKA.get())).count();
            check(helper, dropped == 2, "and drop as they were: " + dropped);
            helper.succeed();
        });
    }

    private static void servingsAgree(GameTestHelper helper) {
        for (var item : DrinkBottling.bottled()) {
            BottledDrinkItem bottled = item.get();
            Bottling bottling = Bottling.of(DrinkLiquids.fluid(bottled.liquid()));
            check(helper, bottling != null && bottling.result().value() == bottled
                    && bottling.amount() == bottled.servings() * BottledDrinkItem.GLASS && bottling.bottle().value() == bottled.empty(),
                    item.getId() + ": bottled as it says, a glass a serving");
        }
        helper.succeed();
    }

    private static DriveWheelBlockEntity wheel(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(at, DriveWheelBlockEntity.class);
    }

    /**
     * B2 (S1), with the required mods alone: Nookworks lets nothing be set down in a drive belt's way, and takes the bottle
     * back up after the fact. The one in the hand is then all there is of it, as with a claim (TrustTests).
     */
    private static void standingUnderABelt(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 5.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos table = new BlockPos(3, 1, 3);
        helper.setBlock(table, Blocks.OAK_PLANKS);
        check(helper, Belts.tie(helper.getLevel(), wheel(helper, new BlockPos(1, 2, 3)), wheel(helper, new BlockPos(5, 2, 3)), BeltKind.ROPE, null,
                new ItemStack(ModItems.ROPE.get())) == null, "a drive belt runs over the table");
        BlockPos abs = helper.absolutePos(table);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()));
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
        player.setShiftKeyDown(false);
        check(helper, helper.getBlockState(table.above()).isAir(), "the belt keeps it off the table: " + helper.getBlockState(table.above()));
        int held = player.getInventory().countItem(DrinkBottling.BOTTLED_RED_WINE.get());
        int lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2.5)).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(DrinkBottling.BOTTLED_RED_WINE.get())).mapToInt(ItemStack::getCount).sum();
        check(helper, held == 1 && lying == 0, "the one bottle is in the hand, and there is no other: " + held + " held, " + lying + " lying there");
        helper.succeed();
    }
}
