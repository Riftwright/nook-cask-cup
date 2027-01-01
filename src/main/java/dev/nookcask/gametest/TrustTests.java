package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import dev.nookcask.bar.TeapotItem;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import dev.nookcask.crops.Ties;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * A guest in a claim open to clicks and closed to building (a bar let to visitors): what a claim mod refuses through the
 * place event, after the fact, is put back with nothing made and nothing lost. As Nookworks' refusedTrayAndPlateCopyNothing.
 */
final class TrustTests {
    private static final BlockPos TABLE = new BlockPos(3, 1, 3);
    private static final BlockPos AT = TABLE.above();

    private TrustTests() {}

    static void register() {
        test("trust_a_bottle_refused_by_a_claim_drops_no_copy", TrustTests::refusedBottleDropsNoCopy);
        test("trust_a_refused_glass_of_wine_is_neither_lost_nor_doubled", TrustTests::refusedWine);
        test("trust_a_refused_glass_of_beer_leaves_as_many_bottles", TrustTests::refusedBeer);
        test("trust_a_refused_cup_of_tea_stays_in_the_teapot", TrustTests::refusedTea);
        test("trust_a_refused_strip_gives_no_cork", TrustTests::refusedStrip);
        test("trust_no_bottle_added_in_adventure", TrustTests::adventureAddsNoBottle);
        test("trust_wire_refused_leaves_the_posts_untied", TrustTests::refusedWire);
    }

    // ---- G-1 ----

    /**
     * G-1 (S1). A bottle set down, refused after the fact: the hand keeps it, the cell is empty again, and nothing of it lies
     * about. Before its mend StandingBottlesBlockEntity.preRemoveSideEffects drops a copy as the snapshot is put back: one free bottle a
     * click, a full one too.
     */
    private static void refusedBottleDropsNoCopy(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        int[] refused = claim(helper, player);
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
        for (Item bottle : List.of(DrinkBottling.BOTTLED_RED_WINE.get(), DrinkBottling.EMPTY_BEER_BOTTLE.get())) {
            give(player, new ItemStack(bottle, 2));
            int before = refused[0];
            click(helper, player, TABLE, Vec3.atBottomCenterOf(helper.absolutePos(AT)), Direction.UP, true);
            check(helper, refused[0] > before, bottle + ": the claim was asked, and refused it");
            check(helper, helper.getBlockState(AT).isAir(), bottle + ": nothing stands there: " + helper.getBlockState(AT));
            int held = player.getInventory().countItem(bottle);
            int lying = lying(helper, AT, bottle);
            check(helper, held + lying == 2, bottle + ": two of them before, now " + held + " in the hand and " + lying + " on the floor");
            clear(helper);
        }
        helper.succeed();
    }

    // ---- G-2 ----

    /**
     * G-2 (S1). A glass of wine poured into a wine glass, refused after the fact: the glasses in the bottles and in the glass stay as
     * many. Before its mend from one bottle a glass is gone (2 of 3); from two, the lessened one is in the inventory beside both (8 of 6).
     * With the mend that asks only the click (as Nookworks' own bottle does) the glass is full, and the sum is the same.
     */
    private static void refusedWine(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        claim(helper, player);
        for (int bottles : new int[] {1, 2}) {
            vessel(helper, ModBlocks.WINE_GLASS.get());
            give(player, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get(), bottles));
            int before = glasses(player);
            click(helper, player, AT, spot(helper), Direction.UP, false);
            int after = glasses(player) + (full(helper) ? 1 : 0);
            check(helper, after == before, bottles + " bottle(s): " + before + " glasses of wine before, " + after + " after");
        }
        helper.succeed();
    }

    /**
     * G-2 (S1). The same with beer, one glass to a bottle: as many bottles as before, capped and empty together, and as much beer.
     * Before its mend from two bottles both stay capped and an empty one is there as well (3 of 2); from one, the beer is gone.
     */
    private static void refusedBeer(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        claim(helper, player);
        for (int bottles : new int[] {1, 2}) {
            vessel(helper, DrinkVessels.BEER_MUG.get());
            give(player, new ItemStack(DrinkBottling.BOTTLED_BEER.get(), bottles));
            click(helper, player, AT, spot(helper), Direction.UP, false);
            int capped = player.getInventory().countItem(DrinkBottling.BOTTLED_BEER.get());
            int empty = player.getInventory().countItem(DrinkBottling.EMPTY_BEER_BOTTLE.get());
            check(helper, capped + empty == bottles, bottles + " bottle(s) before, " + capped + " capped and " + empty + " empty after");
            check(helper, capped + (full(helper) ? 1 : 0) == bottles, bottles + " beer(s) before, " + capped + " in bottles after and the mug "
                    + (full(helper) ? "full" : "empty"));
        }
        helper.succeed();
    }

    /**
     * G-2 (S1). A cup poured from the Teapot, refused after the fact: the tea is in the pot or in the cup. Before its mend it is in neither
     * (750 of 1,000 mB): the hook puts back the stack's count, not its data.
     */
    private static void refusedTea(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        claim(helper, player);
        vessel(helper, DrinkVessels.TEA_CUP.get());
        ItemStack teapot = new ItemStack(DrinkBar.TEAPOT.get());
        teapot.set(ModDataComponents.FLUID_CONTENTS.get(),
                SimpleFluidContent.copyOf(new FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), TeapotItem.CAPACITY)));
        give(player, teapot);
        click(helper, player, AT, spot(helper), Direction.UP, false);
        int left = TeapotItem.contents(player.getMainHandItem()).getAmount();
        check(helper, left + (full(helper) ? TeapotItem.CUP : 0) == TeapotItem.CAPACITY, left + " mB left in the pot, the cup "
                + (full(helper) ? "full" : "empty"));
        helper.succeed();
    }

    // ---- G-3 ----

    /**
     * G-3 (S2). An axe on a cork oak log, refused after the fact: no cork without a stripped log. Before its mend the two pieces of bark fall
     * (BlockTransformer drops them before it sets the block) and the log keeps its bark, click after click.
     */
    private static void refusedStrip(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        claim(helper, player);
        helper.setBlock(TABLE, DrinkCrops.CORK_OAK_LOG.get());
        give(player, new ItemStack(Items.IRON_AXE));
        click(helper, player, TABLE, Vec3.atCenterOf(helper.absolutePos(TABLE)).add(0, 0, 0.5), Direction.SOUTH, false);
        boolean stripped = helper.getBlockState(TABLE).is(DrinkCrops.STRIPPED_CORK_OAK_LOG.get());
        int bark = lying(helper, TABLE, DrinkCrops.CORK_BARK.get());
        check(helper, bark == (stripped ? 2 : 0), "the log " + (stripped ? "stripped" : "in its bark") + ", and " + bark + " cork bark on the floor");
        clear(helper);
        helper.succeed();
    }

    // ---- G-6 ----

    /** G-6 (S3). Adventure mode: no bottle is added to those standing, as none is set down or taken back. Before its mend one goes in, for good. */
    private static void adventureAddsNoBottle(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        Item bottle = DrinkBottling.EMPTY_BEER_BOTTLE.get();
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
        give(player, new ItemStack(bottle, 2));
        click(helper, player, TABLE, Vec3.atBottomCenterOf(helper.absolutePos(AT)), Direction.UP, true);
        check(helper, standing(helper) == 1 && player.getMainHandItem().getCount() == 1, "one set down in survival, one left: " + standing(helper));
        player.setGameMode(GameType.ADVENTURE);
        click(helper, player, AT, Vec3.atBottomCenterOf(helper.absolutePos(AT)).add(0, 0.1, 0), Direction.UP, false);
        check(helper, standing(helper) == 1 && player.getInventory().countItem(bottle) == 1, "in adventure it stays in the hand: "
                + standing(helper) + " stand there, " + player.getInventory().countItem(bottle) + " in the hand");
        helper.succeed();
    }

    // ---- G-7 ----

    /**
     * G-7 (S3). Trellis wire refused by a claim: no wire, none taken from the hand, and the posts as bare as before. Before its mend the item puts
     * back its own snapshots, which are of the wires' cells only, and answers FAIL, so the hook drops its own: the posts' tops stay tied.
     */
    private static void refusedWire(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        BlockPos west = new BlockPos(1, 1, 3);
        BlockPos east = new BlockPos(4, 1, 3);
        for (BlockPos soil : List.of(west, east)) {
            helper.setBlock(soil, Blocks.GRASS_BLOCK);
            give(player, new ItemStack(DrinkCrops.TRELLIS_POST_ITEM.get()));
            click(helper, player, soil, Vec3.atBottomCenterOf(helper.absolutePos(soil.above())), Direction.UP, false);
            check(helper, helper.getBlockState(soil.above(2)).is(DrinkCrops.TRELLIS_POST.get()), "a post stands at " + soil);
        }
        int[] refused = claim(helper, player);
        give(player, new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), 4));
        BlockPos foot = west.above();
        click(helper, player, foot, Vec3.atCenterOf(helper.absolutePos(foot)).add(0.06, 0, 0), Direction.EAST, false);
        check(helper, refused[0] > 0, "the claim was asked, and refused it");
        check(helper, helper.getBlockState(foot.east()).isAir() && player.getMainHandItem().getCount() == 4, "no wire, and none used: "
                + helper.getBlockState(foot.east()) + ", " + player.getMainHandItem());
        BlockState westTop = helper.getBlockState(west.above(2));
        BlockState eastTop = helper.getBlockState(east.above(2));
        check(helper, !westTop.getValue(Ties.EAST) && !eastTop.getValue(Ties.WEST), "the posts tied to nothing: " + westTop + ", " + eastTop);
        helper.succeed();
    }

    // ---- G-5 ----

    // ---- helpers ----

    /** A claim open to clicks and closed to building: what {@code player} sets down is refused after the fact, by the place event. */
    private static int[] claim(GameTestHelper helper, ServerPlayer player) {
        int[] refused = {0};
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
                refused[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        DrinkGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        return refused;
    }

    /** {@code held} in the main hand, and nothing else on the player. */
    private static void give(ServerPlayer player, ItemStack held) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
    }

    /** One of {@code vessel}, empty, on a table. */
    private static void vessel(GameTestHelper helper, Block vessel) {
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, vessel);
        check(helper, !full(helper), "an empty one to begin with");
    }

    private static boolean full(GameTestHelper helper) {
        return TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(AT), 0) != null;
    }

    /** At the one vessel on the table, low down on it. */
    private static Vec3 spot(GameTestHelper helper) {
        double[] spot = TablewareBlock.spots(helper.getBlockState(AT))[0];
        return Vec3.atLowerCornerOf(helper.absolutePos(AT)).add(spot[0] / 16, 0.1, spot[1] / 16);
    }

    /** Glasses left in all the bottles {@code player} has. */
    private static int glasses(ServerPlayer player) {
        int glasses = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            glasses += stack.getItem() instanceof BottledDrinkItem bottle ? bottle.left(stack) * stack.getCount() : 0;
        }
        return glasses;
    }

    private static int standing(GameTestHelper helper) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(AT)) instanceof StandingBottlesBlockEntity bottles ? bottles.count() : 0;
    }

    private static List<ItemEntity> items(GameTestHelper helper, BlockPos around) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(around)).inflate(3));
    }

    private static int lying(GameTestHelper helper, BlockPos around, Item item) {
        return items(helper, around).stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void clear(GameTestHelper helper) {
        items(helper, AT).forEach(ItemEntity::discard);
    }

    /** A click with what is in the main hand, as the game mode takes it: the block first, then the item (inside NeoForge's placing hook). */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos at, Vec3 where, Direction face, boolean sneaking) {
        BlockPos abs = helper.absolutePos(at);
        player.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 2.5, 180, 30);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, face, abs, false));
        player.setShiftKeyDown(false);
    }
}
