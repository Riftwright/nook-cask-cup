package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;

import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.Decimals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Every bar drink made from its harvest to the bottle with nothing but a player's hand - buckets, bottles, a handle
 * turned -, by the bucket, and nothing left over at the end that no hand could take out. The other tests put liquids into
 * the tanks themselves, and so stepped over a still whose low wines no bucket could take up (a reviewer, 2026-12-21).
 */
final class HandTests {
    private HandTests() {}

    static void register() {
        test("hands_whisky_and_vodka_from_grist_to_bottle", HandTests::spirits);
        test("hands_a_still_fed_a_bucket_at_a_time_loses_nothing", HandTests::byTheBucket);
        test("hands_beer_from_grist_and_hops_to_bottle", HandTests::beer);
        test("hands_wine_from_grapes_to_bottle", HandTests::wine);
    }

    private static Item bucket(Liquid liquid) {
        return DrinkLiquids.of(liquid).bucket().get();
    }

    private static DrinkMachineBlockEntity place(GameTestHelper helper, BlockPos at, Block block, boolean heated) {
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH);
        if (heated) {
            helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        }
        helper.setBlock(at, state);
        if (block instanceof TallMachineBlock) {
            helper.setBlock(at.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        }
        return (DrinkMachineBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at));
    }

    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        }
    }

    /** {@code held} used on the front of {@code machine}; what is in the hand after. */
    private static ItemStack use(GameTestHelper helper, ServerPlayer player, DrinkMachineBlockEntity machine, ItemStack held) {
        BlockPos abs = machine.getBlockPos();
        player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
        return player.getMainHandItem();
    }

    /** A bucket or bottle used on {@code machine} that must come back as {@code becomes}. */
    private static void swap(GameTestHelper helper, DrinkGameTests.Guest player, DrinkMachineBlockEntity machine, Item held, Item becomes, String what) {
        player.said.clear();
        ItemStack after = use(helper, player, machine, new ItemStack(held));
        check(helper, after.is(becomes) && after.getCount() == 1, what + ": " + after + " in hand, " + holds(machine) + ", said " + player.said);
    }

    private static String holds(DrinkMachineBlockEntity machine) {
        StringBuilder out = new StringBuilder();
        machine.tanks().forEach(tank -> out.append(tank.name()).append(' ').append(tank.amount()).append(' ')
                .append(tank.fluid().getDescription().getString()).append("; "));
        return out.toString();
    }

    private static void empty(GameTestHelper helper, DrinkMachineBlockEntity machine, String what) {
        check(helper, machine.tanks().stream().allMatch(tank -> tank.amount() == 0), what + ": " + holds(machine));
    }

    private static int held(DrinkMachineBlockEntity machine, int tank, Liquid liquid) {
        Fluid fluid = DrinkLiquids.fluid(liquid);
        return machine.tanks().get(tank).fluid() == fluid ? machine.tanks().get(tank).amount() : 0;
    }

    /** Four grist, a bucket of water and, for beer, a handful of hops, all by hand; a bucket of {@code wort} drawn. */
    private static void mash(GameTestHelper helper, DrinkGameTests.Guest player, DrinkMachineBlockEntity kettle, Liquid wort) {
        swap(helper, player, kettle, Items.WATER_BUCKET, Items.BUCKET, "water into the kettle");
        check(helper, use(helper, player, kettle, new ItemStack(DrinkMachines.MALT_GRIST.get(), 4)).isEmpty(), "grist into the kettle");
        if (wort == Liquid.HOPPED_WORT) {
            check(helper, use(helper, player, kettle, new ItemStack(DrinkCrops.HOPS.get())).isEmpty(), "hops into the kettle");
        }
        run(helper, kettle, 200 * 4);
        swap(helper, player, kettle, Items.BUCKET, bucket(wort), "a bucket of wort out of the kettle");
    }

    private static void spirits(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        DrinkMachineBlockEntity kettle = place(helper, new BlockPos(1, 2, 1), DrinkMachines.BREW_KETTLE.get(), true);
        DrinkMachineBlockEntity tank = place(helper, new BlockPos(3, 1, 1), DrinkMachines.FERMENTATION_TANK.get(), false);
        DrinkMachineBlockEntity still = place(helper, new BlockPos(5, 2, 1), DrinkMachines.POT_STILL.get(), true);
        for (Liquid spirit : new Liquid[] {Liquid.WHISKY, Liquid.VODKA}) {
            for (int i = 0; i < 3; i++) {
                mash(helper, player, kettle, Liquid.WORT);
                swap(helper, player, tank, bucket(Liquid.WORT), Items.BUCKET, "wort into the tank");
            }
            run(helper, tank, 1_600);
            for (int i = 0; i < 3; i++) {
                swap(helper, player, tank, Items.BUCKET, bucket(Liquid.WASH), "wash out of the tank");
                swap(helper, player, still, bucket(Liquid.WASH), Items.BUCKET, "wash into the still");
            }
            run(helper, still, 8 * 300 + 1);
            swap(helper, player, still, Items.BUCKET, bucket(Liquid.NEW_MAKE), "a bucket of new make out of the still, both runs its own doing");
            empty(helper, still, "nothing is left in the still");
            boolean cask = spirit == Liquid.WHISKY;
            DrinkMachineBlockEntity next = place(helper, new BlockPos(cask ? 1 : 3, 1, 5),
                    cask ? DrinkMachines.OAK_CASK.get() : DrinkMachines.CHARCOAL_FILTER.get(), false);
            if (!cask) {
                check(helper, use(helper, player, next, new ItemStack(Items.CHARCOAL)).isEmpty(), "charcoal into the filter");
            }
            swap(helper, player, next, bucket(Liquid.NEW_MAKE), Items.BUCKET, "new make into it");
            run(helper, next, cask ? 72_000 : 800);
            for (int i = 0; i < 4; i++) { // the angels have their cup of two buckets, not of one
                swap(helper, player, next, Items.GLASS_BOTTLE, DrinkLiquids.of(spirit).bottle().get(), "a bottle of " + spirit.id());
            }
            empty(helper, next, "nothing no bottle could take is left of the " + spirit.id());
        }
        helper.succeed();
    }

    /** Three buckets of wash, each run down before the next: what is short of a batch waits for more, and it comes out even. */
    private static void byTheBucket(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        DrinkMachineBlockEntity still = place(helper, new BlockPos(3, 2, 3), DrinkMachines.POT_STILL.get(), true);
        for (int i = 1; i <= 3; i++) {
            swap(helper, player, still, bucket(Liquid.WASH), Items.BUCKET, "bucket " + i + " of wash into the still");
            run(helper, still, 5 * 300);
            check(helper, still.tanks().get(2).amount() == 0, "the low wines run again by themselves: " + holds(still));
            if (i < 3) {
                player.said.clear();
                check(helper, use(helper, player, still, new ItemStack(Items.BUCKET)).is(Items.BUCKET) && player.said.size() == 1
                        && player.said.getFirst().getContents() instanceof TranslatableContents line
                        && line.getKey().equals("nookcask.machine.too_little_for") && line.getArgs()[0].equals(Decimals.grouped(still.tanks().get(1).amount()))
                        && line.getArgs()[1].equals(Decimals.grouped(1_000)), "short of a bucket, it says how much there is: " + player.said + ", " + holds(still));
            }
        }
        check(helper, held(still, 1, Liquid.NEW_MAKE) == 1_000, "a bucket of new make of three of wash: " + holds(still));
        swap(helper, player, still, Items.BUCKET, bucket(Liquid.NEW_MAKE), "it is drawn");
        empty(helper, still, "and nothing left");
        // a pipe has drawn some of it and left an odd amount: it still comes to a bucket
        dev.nookworks.fluid.Tanks.set(still.tanks().get(1).handler(), DrinkLiquids.fluid(Liquid.NEW_MAKE), 999);
        swap(helper, player, still, bucket(Liquid.WASH), Items.BUCKET, "a bucket more of wash");
        run(helper, still, 5 * 300);
        swap(helper, player, still, Items.BUCKET, bucket(Liquid.NEW_MAKE), "an odd amount and a batch more fill a bucket");
        helper.succeed();
    }

    private static void beer(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        DrinkMachineBlockEntity kettle = place(helper, new BlockPos(1, 2, 3), DrinkMachines.BREW_KETTLE.get(), true);
        DrinkMachineBlockEntity tank = place(helper, new BlockPos(4, 1, 3), DrinkMachines.FERMENTATION_TANK.get(), false);
        mash(helper, player, kettle, Liquid.HOPPED_WORT);
        swap(helper, player, tank, bucket(Liquid.HOPPED_WORT), Items.BUCKET, "hopped wort into the tank");
        run(helper, tank, 2_000);
        for (int i = 0; i < 4; i++) {
            swap(helper, player, tank, Items.GLASS_BOTTLE, DrinkLiquids.of(Liquid.BEER).bottle().get(), "a bottle of beer");
        }
        empty(helper, kettle, "nothing is left in the kettle");
        empty(helper, tank, "nor in the tank");
        helper.succeed();
    }

    /** Four bunches of red crushed, of white pressed, the handle turned by hand; the bucket of either fermented and bottled. */
    private static void wine(GameTestHelper helper) {
        var player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        DrinkMachineBlockEntity tank = place(helper, new BlockPos(5, 1, 3), DrinkMachines.FERMENTATION_TANK.get(), false);
        for (boolean red : new boolean[] {true, false}) {
            BlockPos at = new BlockPos(1, 1, red ? 1 : 5);
            DrinkMachineBlockEntity mill = place(helper, at, red ? DrinkMachines.CRUSHER_DESTEMMER.get() : DrinkMachines.BASKET_PRESS.get(), false);
            Item grapes = (red ? DrinkCrops.CABERNET_SAUVIGNON : DrinkCrops.CHARDONNAY).grapes().get();
            check(helper, use(helper, player, mill, new ItemStack(grapes, 4)).isEmpty(), "the grapes go in");
            BlockPos abs = mill.getBlockPos();
            Vec3 handle = Vec3.atLowerCornerOf(abs).add(red ? 15 / 16.0 : 2 / 16.0, red ? 0.5 : 15 / 16.0, 0.5);
            for (int turn = 0; turn < 40 && mill.tanks().getFirst().amount() < 1_000; turn++) {
                player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(handle, Direction.UP, abs, false));
            }
            Liquid must = red ? Liquid.RED_MUST : Liquid.GRAPE_JUICE;
            swap(helper, player, mill, Items.BUCKET, bucket(must), "a bucket of " + must.id());
            swap(helper, player, tank, bucket(must), Items.BUCKET, "into the tank");
            run(helper, tank, 2_400);
            for (int i = 0; i < 4; i++) {
                swap(helper, player, tank, Items.GLASS_BOTTLE, DrinkLiquids.of(red ? Liquid.RED_WINE : Liquid.WHITE_WINE).bottle().get(), "a bottle of wine");
            }
            empty(helper, mill, "nothing is left where the grapes went in");
            empty(helper, tank, "nor in the tank");
        }
        helper.succeed();
    }
}
