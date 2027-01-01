package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.bar.BackBarShelfBlock;
import dev.nookcask.bar.BackBarShelfBlockEntity;
import dev.nookcask.bar.BarCounterBlock;
import dev.nookcask.bar.BarStoolBlock;
import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.StemwareRackBlockEntity;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.bar.TeapotItem;
import dev.nookcask.bar.WineRackBlock;
import dev.nookcask.bar.WineRackBlockEntity;
import dev.nookcask.compat.Holdings;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookworks.Decimals;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.furniture.SeatEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The bar and the café: the Stemware Rack takes Wine Glasses and gives them back, and its rails join; counters join in
 * runs and corners and hold tableware on top; a Bar Stool seats; shelves and wine racks keep bottles and drop them, a
 * hopper draws a wine rack's out; a Keg fills and drains by buckets and bottles and keeps its drink when taken away; a
 * Beer Tap pours a glass's worth from the keg under its counter into the glass in front of it, nothing from an empty
 * keg, and turns to pour along a counter a block deep; a Teapot fills at a keg and from bottles in the inventory, pours
 * cups and keeps its tea set down; every piece drops itself.
 */
final class BarTests {
    private BarTests() {}

    static void register() {
        test("bar_wine_rack_takes_one_bottle_to_a_cubby_from_a_hopper", BarTests::rackFedByHopper);
        test("bar_wine_rack_loses_no_bottle_to_a_pipe", BarTests::rackDrawnByPipe);
        test("bar_wine_rack_loses_no_bottle_to_a_hopper_with_no_room", BarTests::rackOverFullHopper);
        test("bar_stemware_rack_takes_and_gives_back_glasses", BarTests::rackGlasses);
        test("bar_stemware_racks_join_along_their_rails", BarTests::rackJoins);
        test("bar_stemware_rack_falls_with_its_ceiling", BarTests::rackFalls);
        test("bar_counters_join_in_runs_and_corners", BarTests::countersJoin);
        test("bar_a_counter_set_from_behind_faces_as_its_run", BarTests::counterFromBehind);
        test("bar_what_is_told_of_tanks_a_taps_keg_and_a_shelf", BarTests::holdings);
        test("bar_counter_holds_tableware_on_top", BarTests::counterTop);
        test("bar_stool_seats_a_player_high", BarTests::stoolSeats);
        test("bar_back_bar_shelf_keeps_and_drops_bottles", BarTests::shelfBottles);
        test("bar_back_bar_shelves_join_side_by_side", BarTests::shelvesJoin);
        test("bar_wine_rack_keeps_bottles_and_a_hopper_draws_them", 60, BarTests::wineRack);
        test("bar_wine_racks_side_by_side_are_one_rack", BarTests::wineRacksJoin);
        test("bar_keg_fills_and_drains_by_bucket_and_bottle", BarTests::kegFillsAndDrains);
        test("bar_keg_keeps_its_drink_when_taken_away", BarTests::kegKeeps);
        test("bar_beer_tap_pours_a_glass_from_the_keg_below", 120, BarTests::tapPours);
        test("bar_beer_tap_pours_nothing_from_an_empty_keg", BarTests::tapRefuses);
        test("bar_beer_taps_set_face_to_face_keep_to_their_own_glass", BarTests::tapsFaceToFace);
        test("bar_a_beer_tap_faces_whoever_sets_it_down", BarTests::tapFacesItsSetter);
        test("bar_teapot_fills_at_a_keg_and_pours_cups", BarTests::teapotPours);
        test("bar_teapot_takes_bottles_in_the_inventory", BarTests::teapotBottles);
        test("bar_teapot_set_down_keeps_its_tea", BarTests::teapotSetDown);
        test("bar_a_teapot_stands_over_a_campfire", BarTests::teapotOverFire);
        test("bar_a_teapot_set_down_is_filled_by_bucket_and_bottle", BarTests::teapotByBucket);
        test("bar_every_piece_drops_itself", BarTests::dropsItself);
        test("bar_comes_in_every_wood", BarTests::everyWood);
        test("bar_a_full_mug_is_taken_where_it_is_seen", 120, BarTests::mugSeen);
        test("bar_a_beer_tap_draws_past_a_pipe_or_an_empty_keg", BarTests::tapPastAPipe);
        test("bar_a_keg_says_why_by_what_is_in_the_hand", BarTests::kegSaysWhy);
        test("bar_a_tap_used_on_the_keg_is_told_where_it_goes", BarTests::tapAtTheKeg);
    }

    /**
     * Every planks of vanilla's, and Nookworks' Dawnwood, has the five pieces, each crafted of that wood and sounding,
     * burning and showing on a map as its planks do: a wood a Minecraft update adds fails here until it is in
     * {@link DrinkBar#WOODS} (until 2026-12-14 the bar came in five).
     */
    private static void everyWood(GameTestHelper helper) {
        List<java.util.Map<String, ? extends java.util.function.Supplier<? extends Block>>> pieces = List.of(DrinkBar.COUNTERS,
                DrinkBar.STOOLS, DrinkBar.STEMWARE_RACKS, DrinkBar.BACK_BAR_SHELVES, DrinkBar.WINE_RACKS);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        List<String> wrong = new java.util.ArrayList<>();
        int woods = 0;
        for (var planks : BuiltInRegistries.BLOCK.getTagOrEmpty(net.minecraft.tags.BlockTags.PLANKS)) {
            var id = BuiltInRegistries.BLOCK.getKey(planks.value());
            if (!id.getNamespace().equals("minecraft") && !id.getNamespace().equals("nookworks") || id.getPath().startsWith("turned_")) {
                continue; // another mod's wood, or Nookworks' planks of a wood laid the other way
            }
            woods++;
            String wood = id.getPath().replace("_planks", "");
            var slab = BuiltInRegistries.ITEM.getValue(id.withPath(wood + "_slab"));
            BlockState like = planks.value().defaultBlockState();
            for (var piece : pieces) {
                if (!piece.containsKey(wood)) {
                    wrong.add("nothing of " + id);
                    continue;
                }
                Block made = piece.get(wood).get();
                BlockState state = made.defaultBlockState();
                String name = BuiltInRegistries.BLOCK.getKey(made).toString();
                if (!state.getSounds().equals(like.getSounds())) {
                    wrong.add(name + " sounds of another wood");
                }
                if (state.ignitedByLava() != like.ignitedByLava()) {
                    wrong.add(name + " burns, or not, as its planks do not");
                }
                if (made.defaultMapColor() != planks.value().defaultMapColor()) {
                    wrong.add(name + " shows another colour on a map");
                }
                var recipe = recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                        BuiltInRegistries.BLOCK.getKey(made)));
                if (recipe.isEmpty() || recipe.get().value().placementInfo().ingredients().stream().noneMatch(in ->
                        in.test(new ItemStack(planks.value())) || in.test(new ItemStack(slab)))) {
                    wrong.add(name + " is not crafted of its wood");
                }
            }
        }
        check(helper, woods == DrinkBar.WOODS.size() && wrong.isEmpty(), woods + " woods, the bar in " + DrinkBar.WOODS.size() + ": " + wrong);
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 5.5));
        player.snapTo(near.x, near.y, near.z);
        return player;
    }

    /** {@code player} uses {@code held} on the block at {@code at}, aimed at pixel {@code px, py, pz} of it. */
    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, BlockPos at, double px, double py, double pz,
            ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + px / 16, abs.getY() + py / 16, abs.getZ() + pz / 16), Direction.DOWN, abs, false));
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    private static void rackGlasses(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos ceiling = new BlockPos(3, 4, 3);
        BlockPos at = ceiling.below();
        helper.setBlock(ceiling, Blocks.STONE);
        helper.setBlock(at, DrinkBar.STEMWARE_RACKS.get("dark_oak").get().defaultBlockState());
        StemwareRackBlockEntity rack = helper.getBlockEntity(at, StemwareRackBlockEntity.class);
        ItemStack glasses = new ItemStack(ModBlocks.WINE_GLASS.get(), 8);
        // aimed at the slot at x 12, the middle glass along it (z 8)
        InteractionResult first = use(helper, player, at, 12, 10, 8, glasses);
        check(helper, first.consumesAction() && rack.count() == 1 && glasses.getCount() == 7, "a Wine Glass slides in: " + first + ", " + rack.count());
        double[] spot = rack.spot(4);
        check(helper, !rack.item(4).isEmpty() && spot[0] == 12 && spot[2] == 8, "into the place aimed at: " + java.util.Arrays.toString(spot));
        use(helper, player, at, 12, 10, 8, glasses);
        check(helper, rack.count() == 1 && glasses.getCount() == 7, "aimed at a taken place, it goes nowhere else: " + rack.count());
        for (int place = 0; place < 6; place++) {
            if (place != 4) {
                use(helper, player, at, rack.spot(place)[0], 10, rack.spot(place)[2], glasses);
            }
        }
        check(helper, rack.count() == 6 && glasses.getCount() == 2, "six to a rack: " + rack.count() + ", " + glasses.getCount() + " left");
        InteractionResult full = use(helper, player, at, 4, 10, 3, glasses);
        check(helper, full.consumesAction() && rack.count() == 6 && glasses.getCount() == 2, "a seventh is refused, and kept: " + full);
        ItemStack mug = new ItemStack(ModBlocks.MUG.get());
        rack.take(0);
        use(helper, player, at, 4, 10, 3, mug);
        check(helper, rack.count() == 5 && mug.getCount() == 1, "a mug has no stem to hang by");
        ItemStack wine = new ItemStack(ModBlocks.WINE_GLASS.get());
        wine.set(dev.nookworks.registry.ModDataComponents.POURED.get(),
                net.minecraft.core.registries.BuiltInRegistries.FLUID.wrapAsHolder(DrinkLiquids.fluid(Liquid.RED_WINE)));
        use(helper, player, at, 4, 10, 3, wine);
        check(helper, rack.count() == 5 && wine.getCount() == 1, "a glass with wine in it is not hung upside down");
        player.getInventory().clearContent();
        InteractionResult took = use(helper, player, at, 12, 10, 8, ItemStack.EMPTY);
        check(helper, took.consumesAction() && rack.item(4).isEmpty() && count(player, ModBlocks.WINE_GLASS.get().asItem()) == 1,
                "an empty hand takes back the glass aimed at: " + took);
        check(helper, rack.getBlockState().getShape(helper.getLevel(), rack.getBlockPos()).bounds().minY <= StemwareRackBlock.RIM / 16 + 1e-6,
                "the glasses hanging are aimed at");
        helper.succeed();
    }

    private static void rackJoins(GameTestHelper helper) {
        BlockPos[] row = {new BlockPos(3, 4, 1), new BlockPos(3, 4, 2), new BlockPos(3, 4, 3)};
        for (BlockPos pos : row) {
            helper.setBlock(pos.above(), Blocks.STONE);
        }
        BlockState rack = DrinkBar.STEMWARE_RACKS.get("oak").get().defaultBlockState().setValue(StemwareRackBlock.AXIS, Direction.Axis.Z);
        for (BlockPos pos : row) {
            helper.setBlock(pos, rack);
        }
        // a rack across the row's end, the other way: not joined to it
        helper.setBlock(new BlockPos(3, 5, 4), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 4, 4), rack.setValue(StemwareRackBlock.AXIS, Direction.Axis.X));
        // set down one by one, each told of the next as it came
        for (BlockPos pos : row) {
            helper.getLevel().setBlock(helper.absolutePos(pos), Block.updateFromNeighbourShapes(helper.getBlockState(pos), helper.getLevel(),
                    helper.absolutePos(pos)), Block.UPDATE_ALL);
        }
        BlockState first = helper.getBlockState(row[0]);
        BlockState middle = helper.getBlockState(row[1]);
        BlockState last = helper.getBlockState(row[2]);
        check(helper, first.getValue(StemwareRackBlock.CAP_MIN) && !first.getValue(StemwareRackBlock.CAP_MAX), "the north end has its end board: " + first);
        check(helper, !middle.getValue(StemwareRackBlock.CAP_MIN) && !middle.getValue(StemwareRackBlock.CAP_MAX), "the middle runs on both ways: " + middle);
        check(helper, !last.getValue(StemwareRackBlock.CAP_MIN) && last.getValue(StemwareRackBlock.CAP_MAX),
                "the south end too, the rack across it no part of the row: " + last);
        helper.setBlock(row[1], Blocks.AIR);
        check(helper, helper.getBlockState(row[0]).getValue(StemwareRackBlock.CAP_MAX), "taken apart, each end gets its board again");
        helper.succeed();
    }

    private static void rackFalls(GameTestHelper helper) {
        BlockPos ceiling = new BlockPos(2, 4, 2);
        BlockPos at = ceiling.below();
        helper.setBlock(ceiling, Blocks.OAK_PLANKS);
        helper.setBlock(at, DrinkBar.STEMWARE_RACKS.get("spruce").get().defaultBlockState());
        helper.getBlockEntity(at, StemwareRackBlockEntity.class).put(0, new ItemStack(ModBlocks.WINE_GLASS.get()));
        check(helper, !DrinkBar.STEMWARE_RACKS.get("spruce").get().defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(5, 2, 5))),
                "nothing to hang from, it is not hung");
        helper.destroyBlock(ceiling);
        helper.runAfterDelay(2, () -> {
            check(helper, helper.getBlockState(at).isAir(), "its ceiling gone, it falls");
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(2));
            check(helper, drops.stream().anyMatch(e -> e.getItem().is(ModBlocks.WINE_GLASS.get().asItem()))
                    && drops.stream().anyMatch(e -> e.getItem().is(DrinkBar.STEMWARE_RACKS.get("spruce").get().asItem())),
                    "and drops itself and its glass: " + drops.stream().map(ItemEntity::getItem).toList());
            helper.succeed();
        });
    }

    private static BlockState counter(Direction facing) {
        return DrinkBar.COUNTERS.get("mangrove").get().defaultBlockState().setValue(BarCounterBlock.FACING, facing);
    }

    /** Every counter in {@code at} told of its neighbours, as when they are set down one after another. */
    private static void settle(GameTestHelper helper, BlockPos... at) {
        for (BlockPos pos : at) {
            BlockPos abs = helper.absolutePos(pos);
            helper.getLevel().setBlock(abs, BarCounterBlock.joined(helper.getBlockState(pos), helper.getLevel(), abs), Block.UPDATE_ALL);
        }
    }

    private static void countersJoin(GameTestHelper helper) {
        // a run of three facing north (customers to the north), its east end turning south behind it: an outer corner
        BlockPos a = new BlockPos(1, 1, 2);
        BlockPos b = new BlockPos(2, 1, 2);
        BlockPos corner = new BlockPos(3, 1, 2);
        BlockPos behind = new BlockPos(3, 1, 3);
        helper.setBlock(a, counter(Direction.NORTH));
        helper.setBlock(b, counter(Direction.NORTH));
        helper.setBlock(corner, counter(Direction.NORTH));
        helper.setBlock(behind, counter(Direction.EAST));
        settle(helper, a, b, corner, behind);
        BlockState west = helper.getBlockState(a);
        BlockState middle = helper.getBlockState(b);
        BlockState turn = helper.getBlockState(corner);
        check(helper, west.getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.STRAIGHT && west.getValue(BarCounterBlock.END_RIGHT)
                && !west.getValue(BarCounterBlock.END_LEFT), "the run's west end: its rail ends on its right (west): " + west);
        check(helper, middle.getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.STRAIGHT && !middle.getValue(BarCounterBlock.END_LEFT)
                && !middle.getValue(BarCounterBlock.END_RIGHT), "the middle runs on both ways: " + middle);
        check(helper, turn.getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.OUTER_LEFT,
                "where it turns away behind, the outer corner, its front going round onto its left (east): " + turn);
        check(helper, helper.getBlockState(behind).getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.STRAIGHT,
                "the counter behind the corner is a plain run: " + helper.getBlockState(behind));
        // an inner corner: a run facing north at z 5, and one facing east coming down to it from the north at x 1
        BlockPos innerCorner = new BlockPos(1, 1, 5);
        BlockPos east = new BlockPos(2, 1, 5);
        BlockPos north = new BlockPos(1, 1, 4);
        helper.setBlock(innerCorner, counter(Direction.NORTH));
        helper.setBlock(east, counter(Direction.NORTH));
        helper.setBlock(north, counter(Direction.EAST));
        settle(helper, innerCorner, east, north);
        BlockState inner = helper.getBlockState(innerCorner);
        check(helper, inner.getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.INNER_LEFT,
                "where it turns towards the customers, the inner corner, notched at its front left (north-east): " + inner);
        // a lone counter: its rail ends both ways
        BlockPos alone = new BlockPos(5, 1, 5);
        helper.setBlock(alone, counter(Direction.SOUTH));
        settle(helper, alone);
        BlockState lone = helper.getBlockState(alone);
        check(helper, lone.getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.STRAIGHT && lone.getValue(BarCounterBlock.END_LEFT)
                && lone.getValue(BarCounterBlock.END_RIGHT), "a counter alone: its rail ends both ways: " + lone);
        // taking the corner's partner away straightens it
        helper.setBlock(behind, Blocks.AIR);
        check(helper, helper.getBlockState(corner).getValue(BarCounterBlock.SHAPE) == BarCounterBlock.Shape.STRAIGHT,
                "with the counter behind gone, the corner is straight again: " + helper.getBlockState(corner));
        helper.succeed();
    }

    /**
     * A counter set down by the barman, from behind the bar: in a run that faces the guests, and on at its end, it faces them too (it had
     * turned its panels to the barman: a newcomer's play, 2026-12-25). Alone, between two that face apart, or sneaking, it faces its setter.
     */
    private static void counterFromBehind(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BarCounterBlock block = (BarCounterBlock) DrinkBar.COUNTERS.get("mangrove").get();
        BlockPos gap = new BlockPos(2, 1, 2), end = new BlockPos(4, 1, 2), alone = new BlockPos(2, 1, 5), apart = new BlockPos(5, 1, 5);
        helper.setBlock(gap.west(), counter(Direction.NORTH));
        helper.setBlock(gap.east(), counter(Direction.NORTH));
        helper.setBlock(apart.west(), counter(Direction.NORTH));
        helper.setBlock(apart.east(), counter(Direction.SOUTH));
        record Set(BlockPos at, Direction looking, boolean sneaking, Direction faces) {}
        for (Set set : List.of(new Set(gap, Direction.NORTH, false, Direction.NORTH), new Set(end, Direction.NORTH, false, Direction.NORTH),
                new Set(gap, Direction.SOUTH, false, Direction.NORTH), new Set(gap, Direction.NORTH, true, Direction.SOUTH),
                new Set(gap, Direction.EAST, false, Direction.WEST), new Set(alone, Direction.NORTH, false, Direction.SOUTH),
                new Set(apart, Direction.NORTH, false, Direction.SOUTH), new Set(apart, Direction.SOUTH, false, Direction.NORTH))) {
            BlockPos abs = helper.absolutePos(set.at());
            player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, set.looking().toYRot(), 40);
            player.setYHeadRot(set.looking().toYRot());
            player.setShiftKeyDown(set.sneaking());
            BlockState state = block.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND,
                    new ItemStack(block), new BlockHitResult(Vec3.atBottomCenterOf(abs), Direction.UP, abs.below(), false)));
            check(helper, state.getValue(BarCounterBlock.FACING) == set.faces(), set + ": " + state);
            check(helper, set.at() != gap || set.looking().getAxis() == Direction.Axis.X
                    || !state.getValue(BarCounterBlock.END_LEFT) && !state.getValue(BarCounterBlock.END_RIGHT), "its rail runs on both ways, " + set + ": " + state);
        }
        player.setShiftKeyDown(false);
        helper.succeed();
    }

    /** What Jade is told ({@link Holdings}): an empty kettle's first tank, a tap's keg, a shelf's bottles, those alike together. */
    private static void holdings(GameTestHelper helper) {
        BlockPos kettle = new BlockPos(1, 1, 1), tap = new BlockPos(3, 3, 3), shelf = new BlockPos(5, 1, 5);
        helper.setBlock(kettle, DrinkMachines.BREW_KETTLE.get());
        DrinkMachineBlockEntity brew = helper.getBlockEntity(kettle, DrinkMachineBlockEntity.class);
        Fluid wort = DrinkLiquids.fluid(Liquid.WORT), beer = DrinkLiquids.fluid(Liquid.BEER);
        told(helper, brew, new Holdings.Held(Fluids.EMPTY, 0, 2_000));
        Tanks.set(brew.tanks().get(1).handler(), wort, 750);
        told(helper, brew, new Holdings.Held(wort, 750, 2_000));
        Tanks.set(brew.tanks().get(0).handler(), Fluids.WATER, 1_000);
        told(helper, brew, new Holdings.Held(Fluids.WATER, 1_000, 2_000), new Holdings.Held(wort, 750, 2_000));
        // a tap over nothing, over an empty keg, over one with beer in it, over a bare pipe
        helper.setBlock(tap, DrinkBar.BEER_TAP.get());
        BeerTapBlockEntity drawn = helper.getBlockEntity(tap, BeerTapBlockEntity.class);
        told(helper, drawn);
        helper.setBlock(tap.below(2), DrinkBar.KEG.get());
        KegBlockEntity keg = helper.getBlockEntity(tap.below(2), KegBlockEntity.class);
        told(helper, drawn, new Holdings.Held(Fluids.EMPTY, 0, KegBlockEntity.CAPACITY));
        Tanks.set(keg.tank(), beer, 3_750);
        told(helper, drawn, new Holdings.Held(beer, 3_750, KegBlockEntity.CAPACITY));
        helper.setBlock(tap.below(2), ModBlocks.COPPER_PIPE.get());
        told(helper, drawn);
        // a shelf
        helper.setBlock(shelf, DrinkBar.BACK_BAR_SHELVES.get("oak").get());
        BackBarShelfBlockEntity bottles = helper.getBlockEntity(shelf, BackBarShelfBlockEntity.class);
        check(helper, Holdings.bottles(bottles).isEmpty(), "an empty shelf: " + Holdings.bottles(bottles));
        ItemStack named = new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Christmas"));
        bottles.put(0, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()));
        bottles.put(2, named);
        bottles.put(3, new ItemStack(DrinkBottling.BOTTLED_WHISKY.get()));
        bottles.put(5, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()));
        List<ItemStack> listed = Holdings.bottles(bottles);
        check(helper, listed.size() == 3 && listed.get(0).getCount() == 2 && ItemStack.isSameItemSameComponents(listed.get(1), named)
                && listed.get(2).is(DrinkBottling.BOTTLED_WHISKY.get()), "the like ones together, the named one apart: " + listed);
        check(helper, bottles.item(0).getCount() == 1, "and the shelf's own are not touched: " + bottles.item(0));
        helper.succeed();
    }

    private static void told(GameTestHelper helper, BlockEntity of, Holdings.Held... tanks) {
        check(helper, Holdings.liquids(of).equals(List.of(tanks)), of.getBlockState() + " is told as " + Holdings.liquids(of) + ", not " + List.of(tanks));
    }

    private static void counterTop(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, counter(Direction.WEST));
        check(helper, helper.getBlockState(at).isFaceSturdy(helper.getLevel(), helper.absolutePos(at), Direction.UP), "its top is a whole face");
        for (Block standing : new Block[] {ModBlocks.WINE_GLASS.get(), ModBlocks.MUG.get(), dev.nookcask.registry.DrinkVessels.BEER_MUG.get()}) {
            check(helper, standing.defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(at.above())),
                    standing + " stands on a counter");
        }
        helper.setBlock(at.above(), ModBlocks.WINE_GLASS.get());
        helper.runAfterDelay(1, () -> {
            check(helper, helper.getBlockState(at.above()).is(ModBlocks.WINE_GLASS.get()), "and stays there");
            helper.succeed();
        });
    }

    private static void stoolSeats(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.STOOLS.get("cherry").get().defaultBlockState());
        BlockPos abs = helper.absolutePos(at);
        InteractionResult sat = use(helper, player, at, 8, 12, 8, ItemStack.EMPTY);
        check(helper, sat.consumesAction() && player.getVehicle() instanceof SeatEntity, "a Bar Stool seats a player: " + sat + ", " + player.getVehicle());
        double height = player.getVehicle().getY() - abs.getY();
        check(helper, Math.abs(height - BarStoolBlock.SEAT_HEIGHT) < 1e-6 && height > dev.nookworks.furniture.StoolBlock.SEAT_HEIGHT,
                "higher than a stool: " + height);
        check(helper, BarStoolBlock.SEAT_HEIGHT - 0.6 + 1.62 > 1.6, "the rider's eyes well over a counter's top");
        player.stopRiding();
        helper.succeed();
    }

    private static ItemStack wine() {
        return new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bottle().get());
    }

    private static void shelfBottles(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.BACK_BAR_SHELVES.get("dark_oak").get().defaultBlockState().setValue(BackBarShelfBlock.FACING, Direction.NORTH));
        BackBarShelfBlockEntity shelf = helper.getBlockEntity(at, BackBarShelfBlockEntity.class);
        ItemStack wine = wine().copyWithCount(4);
        // the upper tier, the right as one in front sees it (west, low x)
        use(helper, player, at, 2.7, 12, 11.5, wine);
        check(helper, shelf.count() == 1 && shelf.item(3).is(wine.getItem()) && wine.getCount() == 3,
                "a bottle of wine goes on the tier and place aimed at: " + shelf.item(3));
        ItemStack potion = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        use(helper, player, at, 8, 3, 11.5, potion);
        check(helper, shelf.item(1).is(Items.POTION) && potion.isEmpty(), "a potion too, on the lower tier");
        ItemStack bread = new ItemStack(Items.BREAD);
        use(helper, player, at, 13, 3, 11.5, bread);
        check(helper, shelf.count() == 2 && bread.getCount() == 1, "bread is no bottle");
        player.getInventory().clearContent();
        use(helper, player, at, 8, 3, 11.5, ItemStack.EMPTY);
        check(helper, shelf.item(1).isEmpty() && count(player, Items.POTION) == 1, "an empty hand takes back the one aimed at");
        use(helper, player, at, 2.7, 12, 11.5, wine);
        check(helper, shelf.count() == 1 && wine.getCount() == 3, "aimed at a taken place, a bottle goes nowhere else: " + shelf.count());
        for (int place = 0; place < 6; place++) {
            double[] spot = shelf.spot(place);
            for (double up : new double[] {0.5, 6.5}) { // anywhere up its tier
                use(helper, player, at, spot[0], spot[1] + up, 11.5, wine.isEmpty() ? wine().copyWithCount(1) : wine);
                check(helper, !shelf.item(place).isEmpty(), "a bottle in place " + place + ", aimed at " + up + " up its tier");
            }
        }
        check(helper, shelf.count() == 6, "six to a shelf: " + shelf.count());
        helper.destroyBlock(at);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(2));
        int bottles = drops.stream().filter(e -> e.getItem().is(wine().getItem())).mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, bottles == 6, "broken, it drops its bottles: " + bottles);
        helper.succeed();
    }

    private static void shelvesJoin(GameTestHelper helper) {
        BlockState shelf = DrinkBar.BACK_BAR_SHELVES.get("oak").get().defaultBlockState().setValue(BackBarShelfBlock.FACING, Direction.SOUTH);
        BlockPos a = new BlockPos(1, 1, 3);
        BlockPos b = new BlockPos(2, 1, 3);
        helper.setBlock(a, shelf);
        helper.setBlock(b, shelf);
        helper.setBlock(new BlockPos(3, 1, 3), shelf.setValue(BackBarShelfBlock.FACING, Direction.NORTH));
        for (BlockPos pos : new BlockPos[] {a, b}) {
            helper.getLevel().setBlock(helper.absolutePos(pos), Block.updateFromNeighbourShapes(helper.getBlockState(pos), helper.getLevel(),
                    helper.absolutePos(pos)), Block.UPDATE_ALL);
        }
        // facing south, one in front looks north: their left is west
        check(helper, helper.getBlockState(a).getValue(BackBarShelfBlock.RIGHT) && !helper.getBlockState(a).getValue(BackBarShelfBlock.LEFT),
                "the west one is joined on its right (east): " + helper.getBlockState(a));
        check(helper, helper.getBlockState(b).getValue(BackBarShelfBlock.LEFT) && !helper.getBlockState(b).getValue(BackBarShelfBlock.RIGHT),
                "the east one on its left, not to the one beside it facing the other way: " + helper.getBlockState(b));
        helper.succeed();
    }

    /**
     * Wine Racks side by side facing the same way are one long rack, their end boards only where the row ends; one
     * facing the other way beside them is not joined (the user's photograph, 2026-12-09: a stacking rack, the bottles
     * on rails between end boards).
     */
    private static void wineRacksJoin(GameTestHelper helper) {
        BlockState rack = DrinkBar.WINE_RACKS.get("oak").get().defaultBlockState().setValue(WineRackBlock.FACING, Direction.NORTH);
        BlockPos a = new BlockPos(2, 1, 2);
        BlockPos b = a.east();
        helper.setBlock(a, rack);
        helper.setBlock(b, rack);
        helper.setBlock(b.east(), rack.setValue(WineRackBlock.FACING, Direction.SOUTH));
        for (BlockPos pos : new BlockPos[] {a, b}) { // as set down: each joined to what is beside it then
            helper.getLevel().setBlock(helper.absolutePos(pos), Block.updateFromNeighbourShapes(helper.getBlockState(pos), helper.getLevel(),
                    helper.absolutePos(pos)), Block.UPDATE_ALL);
        }
        BlockState west = helper.getBlockState(a);
        BlockState east = helper.getBlockState(b);
        // facing north, one in front looks south: their left is east
        check(helper, west.getValue(WineRackBlock.LEFT) && !west.getValue(WineRackBlock.RIGHT),
                "the west one is joined on its left (east): " + west);
        check(helper, east.getValue(WineRackBlock.RIGHT) && !east.getValue(WineRackBlock.LEFT),
                "the east one on its right, not to the one beside it facing the other way: " + east);
        helper.succeed();
    }

    private static void wineRack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, DrinkBar.WINE_RACKS.get("spruce").get().defaultBlockState());
        WineRackBlockEntity rack = helper.getBlockEntity(at, WineRackBlockEntity.class);
        ItemStack wine = wine().copyWithCount(2);
        check(helper, rack.size() == WineRackBlock.PLACES && WineRackBlock.PLACES == 6, "two tiers of three: " + rack.size());
        use(helper, player, at, 8, 12, 0, wine);
        check(helper, rack.count() == 1 && !rack.item(4).isEmpty() && wine.getCount() == 1, "a bottle goes into the upper tier's middle, aimed at");
        use(helper, player, at, 8, 12, 0, wine);
        check(helper, rack.count() == 1 && wine.getCount() == 1, "another, aimed at the taken one, goes nowhere else");
        use(helper, player, at, 3, 4, 0, wine);
        check(helper, rack.count() == 2 && wine.isEmpty(), "it goes into an empty one aimed at");
        player.getInventory().clearContent();
        use(helper, player, at, 8, 4, 0, ItemStack.EMPTY);
        check(helper, rack.count() == 2 && player.getInventory().isEmpty(), "an empty hand at an empty place draws out no other");
        check(helper, rack.canPlaceItem(0, wine()) && !rack.canPlaceItem(0, new ItemStack(Items.COBBLESTONE)) && rack.getMaxStackSize() == 1,
                "it holds bottles, one to a cubby");
        check(helper, helper.getBlockState(at).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(at), Direction.NORTH) > 0,
                "a comparator reads it");
        player.getInventory().clearContent();
        use(helper, player, at, 8, 12, 0, ItemStack.EMPTY);
        check(helper, rack.count() == 1 && count(player, wine().getItem()) == 1, "an empty hand draws out the one aimed at");
        helper.setBlock(at.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        helper.runAfterDelay(20, () -> {
            HopperBlockEntity hopper = helper.getBlockEntity(at.below(), HopperBlockEntity.class);
            check(helper, rack.count() == 0 && hopper.countItem(wine().getItem()) == 1, "a hopper under it draws the bottle out: " + rack.count());
            helper.succeed();
        });
    }

    private static net.minecraft.world.level.material.Fluid beer() {
        return DrinkLiquids.fluid(Liquid.BEER);
    }

    /** The key of a message, or "" for none. */
    private static String key(net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component message) {
        return message != null && message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
    }

    private static void kegFillsAndDrains(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.KEG.get().defaultBlockState());
        KegBlockEntity keg = helper.getBlockEntity(at, KegBlockEntity.class);
        DrinkLiquids.Set beer = DrinkLiquids.of(Liquid.BEER);
        use(helper, player, at, 8, 8, 1, new ItemStack(beer.bottle().get()));
        check(helper, keg.amount() == 250 && keg.liquid() == beer() && player.getMainHandItem().is(Items.GLASS_BOTTLE),
                "a bottle of beer pours in, the glass bottle back in hand: " + keg.amount());
        use(helper, player, at, 8, 8, 1, new ItemStack(beer.bucket().get()));
        check(helper, keg.amount() == 1250 && player.getMainHandItem().is(Items.BUCKET), "a bucket of beer pours in: " + keg.amount());
        check(helper, helper.getBlockState(at).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(at), Direction.NORTH) == 3,
                "a comparator reads how full: " + keg.signal());
        use(helper, player, at, 8, 8, 1, new ItemStack(Items.GLASS_BOTTLE));
        check(helper, keg.amount() == 1000 && player.getMainHandItem().is(beer.bottle().get()), "a glass bottle draws a bottle of beer");
        use(helper, player, at, 8, 8, 1, new ItemStack(Items.BUCKET));
        check(helper, keg.amount() == 0 && player.getMainHandItem().is(beer.bucket().get()), "an empty bucket draws the rest");
        ItemStack wort = new ItemStack(DrinkLiquids.of(Liquid.WORT).bucket().get());
        use(helper, player, at, 8, 8, 1, wort);
        check(helper, keg.amount() == 0 && player.getMainHandItem().is(wort.getItem()), "wort is not a drink yet: it stays in its bucket");
        use(helper, player, at, 8, 8, 1, new ItemStack(Items.LAVA_BUCKET));
        check(helper, keg.amount() == 0 && player.getMainHandItem().is(Items.LAVA_BUCKET), "nor lava");
        use(helper, player, at, 8, 8, 1, new ItemStack(Items.WATER_BUCKET));
        check(helper, keg.amount() == 1000 && keg.liquid() == net.minecraft.world.level.material.Fluids.WATER, "water goes in");
        use(helper, player, at, 8, 8, 1, new ItemStack(beer.bucket().get()));
        check(helper, keg.amount() == 1000 && player.getMainHandItem().is(beer.bucket().get()), "one drink at a time: no beer on water");
        for (int i = 0; i < 8; i++) {
            use(helper, player, at, 8, 8, 1, new ItemStack(Items.WATER_BUCKET));
        }
        check(helper, keg.amount() == KegBlockEntity.CAPACITY && player.getMainHandItem().is(Items.WATER_BUCKET),
                "eight buckets and no more: " + keg.amount());
        check(helper, keg.signal() == 15, "full, a comparator reads 15");
        helper.succeed();
    }

    private static void kegKeeps(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, DrinkBar.KEG.get().defaultBlockState());
        KegBlockEntity keg = helper.getBlockEntity(at, KegBlockEntity.class);
        check(helper, dev.nookworks.experience.Move.insertExactly(keg.tank(), net.neoforged.neoforge.transfer.fluid.FluidResource.of(beer()), 3000),
                "a pipe fills it from any side");
        check(helper, keg.tank() == helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                helper.absolutePos(at), Direction.EAST), "pipes reach its tank");
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), keg, null, ItemStack.EMPTY);
        ItemStack dropped = drops.size() == 1 ? drops.getFirst() : ItemStack.EMPTY;
        var held = KegBlockEntity.held(dropped);
        check(helper, dropped.is(DrinkBar.KEG.get().asItem()) && held != null && held.getFluid() == beer() && held.getAmount() == 3000
                && dropped.getMaxStackSize() == 1, "taken away full, its item holds the beer, one to a stack: " + drops);
        // set down again, it holds it still
        helper.setBlock(at, Blocks.AIR);
        BlockPos floor = new BlockPos(4, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos abs = helper.absolutePos(floor);
        player.setItemInHand(InteractionHand.MAIN_HAND, dropped);
        player.gameMode.useItemOn(player, helper.getLevel(), dropped, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5), Direction.UP, abs, false));
        KegBlockEntity again = helper.getBlockEntity(floor.above(), KegBlockEntity.class);
        check(helper, again.amount() == 3000 && again.liquid() == beer(), "set down again, it still holds it: " + again.amount());
        helper.succeed();
    }

    /** A bar: a keg on the floor, a counter on it with a tap on top facing east. */
    private static BlockPos[] bar(GameTestHelper helper) {
        BlockPos keg = new BlockPos(2, 1, 2);
        BlockPos tap = keg.above(2);
        helper.setBlock(keg, DrinkBar.KEG.get().defaultBlockState());
        helper.setBlock(keg.above(), counter(Direction.NORTH));
        helper.setBlock(tap, DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.FACING, Direction.EAST));
        return new BlockPos[] {keg, tap};
    }

    /** Where a hand finds the tray in front of a tap facing east, and its handle behind, in the block's own pixels. */
    private static final double[] TRAY = {13, 1, 8};
    private static final double[] HANDLE = {5, 12, 8};

    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, BlockPos at, double[] spot, ItemStack held) {
        return use(helper, player, at, spot[0], spot[1], spot[2], held);
    }

    /** A pint drawn as a barman draws one: the glass set under the spout, the handle pulled, the beer taken up. Real ticks. */
    private static void tapPours(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos[] bar = bar(helper);
        KegBlockEntity keg = helper.getBlockEntity(bar[0], KegBlockEntity.class);
        dev.nookworks.experience.Move.insertExactly(keg.tank(), net.neoforged.neoforge.transfer.fluid.FluidResource.of(beer()), 750);
        BeerTapBlockEntity tap = helper.getBlockEntity(bar[1], BeerTapBlockEntity.class);
        ItemStack mugs = new ItemStack(dev.nookcask.registry.DrinkVessels.BEER_MUG_ITEM.get(), 2);
        use(helper, player, bar[1], TRAY, mugs);
        check(helper, mugs.getCount() == 1 && CupStand.vessel(tap.glass().cup()) && keg.amount() == 750, "a mug set under the spout, nothing poured yet");
        // pulled at once, it waits for the mug to stand there
        InteractionResult pulled = use(helper, player, bar[1], HANDLE, ItemStack.EMPTY);
        check(helper, pulled.consumesAction(), "an empty hand pulls the handle: " + pulled);
        helper.startSequence().thenExecuteAfter(CupStand.SLIDE + 3, () -> {
            check(helper, tap.glass().pouring() && helper.getBlockState(bar[1]).getValue(BeerTapBlock.POURING), "it pours, its handle held back");
            check(helper, keg.amount() == 500 && tap.onTap() == beer(), "a glass's worth drawn from the keg under the counter: " + keg.amount());
            use(helper, player, bar[1], TRAY, ItemStack.EMPTY);
            check(helper, player.getMainHandItem().isEmpty(), "not to be taken from under the stream");
        }).thenExecuteAfter(BeerTapBlock.POUR_TICKS + 2, () -> {
            check(helper, !helper.getBlockState(bar[1]).getValue(BeerTapBlock.POURING) && tap.glass().full(), "the handle springs back, the mug full");
            String full = key(BeerTapBlock.pour(helper.getLevel(), helper.absolutePos(bar[1]), helper.getBlockState(bar[1])));
            check(helper, full.equals("message.nookcask.beer_tap.all_full") && keg.amount() == 500, "it pours no more into it: " + full);
            // the next mug takes its place, the full one goes into the inventory
            player.getInventory().clearContent();
            ItemStack next = new ItemStack(dev.nookcask.registry.DrinkVessels.BEER_MUG_ITEM.get(), 1);
            use(helper, player, bar[1], TRAY, next);
            check(helper, next.isEmpty() && CupStand.vessel(tap.glass().cup()), "the next mug set in its place");
            int full1 = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                full1 += dev.nookcask.drink.HandDrinks.in(player.getInventory().getItem(i)) == beer() ? 1 : 0;
            }
            check(helper, full1 == 1, "and the full one is the player's");
            // whatever is in hand, the handle is pulled; a full one is taken from the tray into an empty hand
            use(helper, player, bar[1], HANDLE, new ItemStack(Items.BREAD));
        }).thenExecuteAfter(CupStand.SLIDE + BeerTapBlock.POUR_TICKS + 4, () -> {
            check(helper, tap.glass().full() && keg.amount() == 250, "with bread in hand too: " + keg.amount());
            use(helper, player, bar[1], TRAY, ItemStack.EMPTY);
            check(helper, dev.nookcask.drink.HandDrinks.in(player.getMainHandItem()) == beer() && tap.glass().isEmpty(), "the beer in the hand");
        }).thenSucceed();
    }

    private static void tapRefuses(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos[] bar = bar(helper);
        BlockPos tapAt = helper.absolutePos(bar[1]);
        BeerTapBlockEntity tap = helper.getBlockEntity(bar[1], BeerTapBlockEntity.class);
        check(helper, key(BeerTapBlock.pour(helper.getLevel(), tapAt, helper.getBlockState(bar[1]))).equals("message.nookcask.beer_tap.no_glass"),
                "with no glass under its spout, it says so");
        use(helper, player, bar[1], TRAY, new ItemStack(ModBlocks.WINE_GLASS.get()));
        check(helper, key(BeerTapBlock.pour(helper.getLevel(), tapAt, helper.getBlockState(bar[1]))).equals("message.nookcask.beer_tap.dry"),
                "from an empty keg it pours nothing, and says so");
        helper.setBlock(bar[0], Blocks.AIR);
        check(helper, key(BeerTapBlock.pour(helper.getLevel(), tapAt, helper.getBlockState(bar[1]))).equals("message.nookcask.beer_tap.no_keg"),
                "with no keg under the counter, says so");
        check(helper, CupStand.vessel(tap.glass().cup()), "the glass is still empty");
        // sneaking, an empty hand takes the empty glass back
        player.setShiftKeyDown(true);
        use(helper, player, bar[1], TRAY, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        check(helper, tap.glass().isEmpty() && CupStand.vessel(player.getMainHandItem()), "an empty glass taken back");
        // broken with a glass in it, the glass drops
        use(helper, player, bar[1], TRAY, new ItemStack(ModBlocks.WINE_GLASS.get()));
        helper.setBlock(bar[0].above(), Blocks.AIR);
        check(helper, helper.getBlockState(bar[1]).isAir(), "it goes with the counter under it");
        helper.assertItemEntityPresent(ModBlocks.WINE_GLASS.get().asItem(), bar[1], 2.0);
        helper.succeed();
    }

    /**
     * Two taps on counters side by side, facing each other: neither reaches into the other's block, and each pours into its own
     * glass from the keg under it - pulled one after the other, then the second time told its glass is full.
     */
    private static void tapsFaceToFace(GameTestHelper helper) {
        BlockPos west = bar(helper)[1], east = west.east();
        helper.setBlock(east.below(2), DrinkBar.KEG.get().defaultBlockState());
        helper.setBlock(east.below(), counter(Direction.NORTH));
        helper.setBlock(east, DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.FACING, Direction.WEST));
        var wine = DrinkLiquids.fluid(Liquid.RED_WINE);
        ServerPlayer player = player(helper);
        for (BlockPos at : new BlockPos[] {west, east}) {
            var bounds = helper.getBlockState(at).getShape(helper.getLevel(), helper.absolutePos(at)).bounds();
            check(helper, bounds.minX >= 0 && bounds.maxX <= 1 && bounds.minZ >= 0 && bounds.maxZ <= 1, "a tap keeps to its block: " + bounds);
            dev.nookworks.experience.Move.insertExactly(helper.getBlockEntity(at.below(2), KegBlockEntity.class).tank(),
                    net.neoforged.neoforge.transfer.fluid.FluidResource.of(at.equals(west) ? beer() : wine), 1000);
            use(helper, player, at, at.equals(west) ? 13 : 3, 1, 8, new ItemStack(ModBlocks.WINE_GLASS.get()));
        }
        BeerTapBlockEntity beers = helper.getBlockEntity(west, BeerTapBlockEntity.class), wines = helper.getBlockEntity(east, BeerTapBlockEntity.class);
        BeerTapBlock.pour(helper.getLevel(), helper.absolutePos(west), helper.getBlockState(west));
        helper.startSequence().thenExecuteAfter(CupStand.SLIDE + BeerTapBlock.POUR_TICKS + 5, () -> {
            check(helper, dev.nookcask.drink.HandDrinks.in(beers.glass().cup()) == beer(), "beer in the glass under the tap that was pulled: " + beers.glass().cup());
            check(helper, !wines.glass().full() && helper.getBlockEntity(east.below(2), KegBlockEntity.class).amount() == 1000, "and nothing in the other's");
            BeerTapBlock.pour(helper.getLevel(), helper.absolutePos(east), helper.getBlockState(east));
        }).thenExecuteAfter(CupStand.SLIDE + BeerTapBlock.POUR_TICKS + 5, () -> {
            check(helper, dev.nookcask.drink.HandDrinks.in(wines.glass().cup()) == wine, "wine in its own glass: " + wines.glass().cup());
            check(helper, dev.nookcask.drink.HandDrinks.in(beers.glass().cup()) == beer()
                    && helper.getBlockEntity(west.below(2), KegBlockEntity.class).amount() == 750, "the beer as it was");
        }).thenSucceed();
    }

    /** Set down by hand, a tap faces whoever sets it down. */
    private static void tapFacesItsSetter(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setYRot(180);
        BlockPos on = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.getLevel().setBlockAndUpdate(on, counter(Direction.NORTH));
        ItemStack item = new ItemStack(DrinkBar.BEER_TAP.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        player.gameMode.useItemOn(player, helper.getLevel(), item, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1, on.getZ() + 0.5), Direction.UP, on, false));
        BlockState set = helper.getLevel().getBlockState(on.above());
        check(helper, set.is(DrinkBar.BEER_TAP.get()) && set.getValue(BeerTapBlock.FACING) == Direction.SOUTH, "it faces whoever sets it down: " + set);
        helper.succeed();
    }


    private static int teaIn(ItemStack teapot) {
        var held = TeapotItem.contents(teapot);
        return held.getFluid() == DrinkLiquids.fluid(Liquid.BLACK_TEA) ? held.getAmount() : -held.getAmount();
    }

    private static void teapotPours(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos kegAt = new BlockPos(1, 1, 2);
        helper.setBlock(kegAt, DrinkBar.KEG.get().defaultBlockState());
        KegBlockEntity keg = helper.getBlockEntity(kegAt, KegBlockEntity.class);
        dev.nookworks.experience.Move.insertExactly(keg.tank(),
                net.neoforged.neoforge.transfer.fluid.FluidResource.of(DrinkLiquids.fluid(Liquid.BLACK_TEA)), 1500);
        use(helper, player, kegAt, 8, 8, 1, new ItemStack(DrinkBar.TEAPOT_ITEM.get()));
        check(helper, teaIn(player.getMainHandItem()) == TeapotItem.CAPACITY && keg.amount() == 500,
                "a teapot clicked on a keg of tea fills, a bucket's worth: " + teaIn(player.getMainHandItem()) + ", " + keg.amount());
        // two tea cups on the floor, a teapot's pour into each, aimed
        BlockPos cups = new BlockPos(3, 1, 2);
        helper.setBlock(cups, dev.nookcask.registry.DrinkVessels.TEA_CUP.get().defaultBlockState().setValue(TablewareBlock.COUNT, 2));
        double[][] spots = TablewareBlock.spots(helper.getBlockState(cups));
        BlockPos abs = helper.absolutePos(cups);
        ItemStack teapot = player.getMainHandItem();
        InteractionResult poured = use(helper, player, cups, spots[1][0], 3, spots[1][1], teapot);
        teapot = player.getMainHandItem();
        net.minecraft.world.level.material.Fluid second = TablewareBlock.liquid(helper.getLevel(), abs, 1);
        check(helper, poured.consumesAction() && second != null && second == DrinkLiquids.fluid(Liquid.BLACK_TEA)
                && TablewareBlock.liquid(helper.getLevel(), abs, 0) == null && teaIn(teapot) == 750,
                "used on the cups, it pours a cup into the one aimed at: " + poured + ", " + second + ", " + teaIn(teapot));
        use(helper, player, cups, spots[1][0], 3, spots[1][1], teapot);
        check(helper, TablewareBlock.liquid(helper.getLevel(), abs, 0) != null && teaIn(player.getMainHandItem()) == 500,
                "aimed at the full one again, it pours into the empty one beside it");
        use(helper, player, cups, spots[0][0], 3, spots[0][1], player.getMainHandItem());
        check(helper, teaIn(player.getMainHandItem()) == 500, "both full, it pours no more");
        helper.succeed();
    }

    private static void teapotBottles(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(1);
        ItemStack teapot = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        box.setItem(0, teapot);
        net.minecraft.world.inventory.Slot slot = new net.minecraft.world.inventory.Slot(box, 0, 0, 0, net.minecraft.world.inventory.Slot.Section.INPUT);
        ItemStack[] cursor = {new ItemStack(DrinkLiquids.of(Liquid.BLACK_TEA).bottle().get(), 2)};
        net.minecraft.world.entity.SlotAccess carried = new net.minecraft.world.entity.SlotAccess() {
            @Override
            public ItemStack get() {
                return cursor[0];
            }

            @Override
            public boolean set(ItemStack stack) {
                cursor[0] = stack;
                return true;
            }
        };
        net.minecraft.world.inventory.ClickAction right = net.minecraft.world.inventory.ClickAction.SECONDARY;
        boolean took = teapot.getItem().overrideOtherStackedOnMe(teapot, cursor[0], slot, right, player, carried);
        check(helper, took && teaIn(teapot) == 250 && cursor[0].getCount() == 1 && count(player, Items.GLASS_BOTTLE) == 1,
                "right-clicked with two bottles of tea on the cursor, it takes one, the empty bottle to the inventory: " + teaIn(teapot));
        teapot.getItem().overrideOtherStackedOnMe(teapot, cursor[0], slot, right, player, carried);
        check(helper, teaIn(teapot) == 500 && cursor[0].is(Items.GLASS_BOTTLE), "the last bottle: its empty comes back to the cursor");
        cursor[0] = new ItemStack(DrinkLiquids.of(Liquid.BEER).bottle().get());
        boolean beer = teapot.getItem().overrideOtherStackedOnMe(teapot, cursor[0], slot, right, player, carried);
        check(helper, beer && teaIn(teapot) == 500 && cursor[0].is(DrinkLiquids.of(Liquid.BEER).bottle().get()),
                "no beer into tea: nothing moves, and the two are not swapped");
        cursor[0] = new ItemStack(DrinkLiquids.of(Liquid.BLACK_TEA).bucket().get());
        teapot.getItem().overrideOtherStackedOnMe(teapot, cursor[0], slot, right, player, carried);
        check(helper, teaIn(teapot) == 500 && cursor[0].is(DrinkLiquids.of(Liquid.BLACK_TEA).bucket().get()), "no room for a bucket on half a pot");
        ItemStack fresh = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        box.setItem(0, fresh);
        fresh.getItem().overrideOtherStackedOnMe(fresh, cursor[0], slot, right, player, carried);
        check(helper, teaIn(fresh) == TeapotItem.CAPACITY && cursor[0].is(Items.BUCKET), "an empty one takes the bucket whole");
        cursor[0] = new ItemStack(DrinkLiquids.of(Liquid.WORT).bucket().get());
        ItemStack another = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        another.getItem().overrideOtherStackedOnMe(another, cursor[0], slot, right, player, carried);
        check(helper, TeapotItem.contents(another).isEmpty(), "wort is no drink to pour");
        cursor[0] = new ItemStack(Items.PUFFERFISH_BUCKET);
        ItemStack fishy = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        fishy.getItem().overrideOtherStackedOnMe(fishy, cursor[0], slot, right, player, carried);
        check(helper, TeapotItem.contents(fishy).isEmpty() && cursor[0].is(Items.PUFFERFISH_BUCKET),
                "a pufferfish in its bucket is not poured in as water (the fish would be lost)");
        cursor[0] = new ItemStack(Items.WATER_BUCKET);
        fishy.getItem().overrideOtherStackedOnMe(fishy, cursor[0], slot, right, player, carried);
        check(helper, TeapotItem.contents(fishy).getAmount() == TeapotItem.CAPACITY && cursor[0].is(Items.BUCKET),
                "a water bucket is: " + TeapotItem.contents(fishy));
        // milk, whose bucket is vanilla's own (a review, 2026-12-26: the two were swapped)
        cursor[0] = new ItemStack(Items.MILK_BUCKET);
        boolean onWater = fishy.getItem().overrideOtherStackedOnMe(fishy, cursor[0], slot, right, player, carried);
        check(helper, onWater && TeapotItem.contents(fishy).is(Fluids.WATER) && cursor[0].is(Items.MILK_BUCKET), "no milk into water: nothing moves");
        ItemStack milky = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        boolean milk = milky.getItem().overrideOtherStackedOnMe(milky, cursor[0], slot, right, player, carried);
        check(helper, milk && TeapotItem.contents(milky).is(dev.nookcask.registry.DrinkMilk.fluid()) && TeapotItem.contents(milky).getAmount() == TeapotItem.CAPACITY
                && cursor[0].is(Items.BUCKET), "a milk bucket is poured in too: " + TeapotItem.contents(milky) + ", " + cursor[0]);
        check(helper, !teapot.getItem().overrideOtherStackedOnMe(teapot, new ItemStack(Items.BREAD), slot, right, player, carried),
                "bread on the cursor: the usual swap");
        helper.succeed();
    }

    /**
     * A Teapot on a table: a water bucket used on it had gone out over the table and the floor (a newcomer, 2026-12-25). It is
     * poured in, as at a machine, and nothing that will not go in is spilt; a bottle and a bucket are filled from it.
     */
    private static void teapotByBucket(GameTestHelper helper) {
        var said = new ArrayList<Component>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos table = new BlockPos(3, 1, 3);
        helper.setBlock(table, Blocks.OAK_PLANKS);
        BlockPos at = table.above();
        helper.setBlock(at, DrinkBar.TEAPOT.get());
        TeapotBlockEntity pot = helper.getBlockEntity(at, TeapotBlockEntity.class);
        java.util.function.BiFunction<net.minecraft.world.item.Item, String, ItemStack> click = (item, word) -> {
            said.clear();
            use(helper, player, at, 8, 4, 8, new ItemStack(item));
            String key = said.isEmpty() ? null : said.getFirst().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line ? line.getKey() : "?";
            check(helper, java.util.Objects.equals(key, word), item + " used on it says " + key + ", not " + word);
            for (BlockPos near : BlockPos.betweenClosed(table.offset(-1, 0, -1), at.offset(1, 1, 1))) {
                check(helper, helper.getBlockState(near).getFluidState().isEmpty(), item + " spilt at " + near);
            }
            return player.getMainHandItem();
        };
        check(helper, click.apply(Items.BUCKET, "message.nookcask.teapot.empty").is(Items.BUCKET), "nothing to draw");
        check(helper, click.apply(Items.LAVA_BUCKET, "nookcask.machine.not_this_liquid").is(Items.LAVA_BUCKET), "lava is no drink");
        check(helper, click.apply(Items.WATER_BUCKET, null).is(Items.BUCKET) && pot.contents().is(net.minecraft.world.level.material.Fluids.WATER)
                && pot.contents().getAmount() == TeapotItem.CAPACITY, "a water bucket goes in: " + pot.contents());
        check(helper, click.apply(Items.WATER_BUCKET, "nookcask.machine.no_room").is(Items.WATER_BUCKET), "and no second");
        ItemStack bottle = click.apply(Items.GLASS_BOTTLE, null);
        check(helper, dev.nookworks.fluid.Bottles.fluidOf(bottle) == net.minecraft.world.level.material.Fluids.WATER && pot.contents().getAmount() == 750,
                "a bottle is filled from it: " + bottle + ", " + pot.contents().getAmount());
        check(helper, click.apply(Items.BUCKET, "nookcask.machine.too_little_for_bucket").is(Items.BUCKET), "three bottles are no bucket");
        check(helper, click.apply(DrinkLiquids.of(Liquid.COFFEE).bottle().get(), "nookcask.machine.tank_holds").is(DrinkLiquids.of(Liquid.COFFEE).bottle().get()),
                "coffee does not go in the water");
        said.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, bottle);
        use(helper, player, at, 8, 4, 8, bottle);
        check(helper, player.getMainHandItem().is(Items.GLASS_BOTTLE) && pot.contents().getAmount() == TeapotItem.CAPACITY, "the bottle poured back: " + said);
        said.clear();
        use(helper, player, at, 8, 4, 8, ItemStack.EMPTY);
        check(helper, said.size() == 1 && said.getFirst().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("nookworks.copper_tank.holds") && line.getArgs()[1].equals(Decimals.grouped(TeapotItem.CAPACITY)), "an empty hand reads it: " + said);
        var shown = new ArrayList<Component>();
        pot.jade(shown::add);
        check(helper, shown.equals(said), "and so does Jade: " + shown);
        // leaves in it: what steeps is neither drawn off nor poured on
        use(helper, player, at, 8, 4, 8, new ItemStack(dev.nookcask.registry.DrinkCafe.BLACK_TEA_LEAVES.get(), 8));
        check(helper, pot.leaves() > 0, "leaves in the water");
        check(helper, click.apply(Items.BUCKET, "nookcask.machine.no_heat").is(Items.BUCKET) && pot.contents().getAmount() == TeapotItem.CAPACITY, "it steeps");
        // tea taken by the bucket
        pot.steep(0);
        pot.setContents(new net.neoforged.neoforge.fluids.FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), TeapotItem.CAPACITY));
        check(helper, click.apply(Items.BUCKET, null).is(DrinkLiquids.of(Liquid.BLACK_TEA).bucket().get()) && pot.contents().isEmpty(), "a bucket of tea out of it");
        helper.succeed();
    }

    private static void teapotSetDown(GameTestHelper helper) {
        var said = new ArrayList<Component>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        ItemStack teapot = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        teapot.set(dev.nookworks.registry.ModDataComponents.FLUID_CONTENTS.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(
                new net.neoforged.neoforge.fluids.FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), 750)));
        BlockPos table = new BlockPos(2, 1, 2);
        helper.setBlock(table, counter(Direction.NORTH));
        BlockPos abs = helper.absolutePos(table);
        BlockHitResult top = new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5), Direction.UP, abs, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, teapot);
        player.gameMode.useItemOn(player, helper.getLevel(), teapot, InteractionHand.MAIN_HAND, top);
        check(helper, helper.getBlockState(table.above()).isAir() && teaIn(player.getMainHandItem()) == 750,
                "without sneaking it is not set down");
        check(helper, said.size() == 1 && said.getFirst().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.nookcask.teapot.set_down"), "and it says how: " + said);
        // on a campfire it says so too, wherever on it a look lands; on Nookworks' Grill astride one that it cannot stand there, sneaking or not
        BlockPos fire = new BlockPos(5, 1, 5), hearth = helper.absolutePos(fire);
        helper.setBlock(fire, Blocks.CAMPFIRE);
        for (int up = 0; up < 2; up++) { // the campfire itself, and the Grill
            for (int way = 0; way < 2 + 2 * up; way++) { // on top; from the front, where most of a look lands; both again sneaking, with nothing to stand on beside the Grill
                said.clear();
                boolean front = way % 2 == 1;
                player.setShiftKeyDown(way >= 2);
                player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(
                        new Vec3(hearth.getX() + 0.5, hearth.getY() + up + (front ? 0.2 : 7 / 16.0), hearth.getZ() + (front ? 1 : 0.5)),
                        front ? Direction.SOUTH : Direction.UP, hearth.above(up), false));
                check(helper, said.size() == 1 && said.getFirst().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                        && line.getKey().equals(up == 0 ? "message.nookcask.teapot.set_down" : "message.nookcask.teapot.not_on_a_grill")
                        && helper.getBlockState(fire.above(up + 1)).isAir(), "over a campfire, " + up + " up, the click " + way + ": " + said);
            }
            helper.setBlock(fire.above(), dev.nookworks.registry.ModCooking.GRILL.get().defaultBlockState()
                    .setValue(dev.nookworks.cooking.GrillBlock.OVER_FIRE, true));
        }
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        player.setShiftKeyDown(false);
        check(helper, helper.getBlockState(table.above()).is(DrinkBar.TEAPOT.get()), "sneaking, it is set down on the counter");
        TeapotBlockEntity set = helper.getBlockEntity(table.above(), TeapotBlockEntity.class);
        check(helper, set.contents().getAmount() == 750, "set down, it keeps its tea: " + set.contents().getAmount());
        // an empty hand reads what is in it; not while the other hand holds a cup for it, which is filled
        BlockHitResult pot = new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1.4, abs.getZ() + 0.5), Direction.UP, abs.above(), false);
        for (ItemStack other : List.of(ItemStack.EMPTY, new ItemStack(Items.TORCH), new ItemStack(dev.nookcask.registry.DrinkVessels.TEA_CUP.get()))) {
            boolean cup = dev.nookcask.machine.CupStand.vessel(other);
            said.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, other);
            for (InteractionHand hand : InteractionHand.values()) { // as the game asks them: the second only if the first did nothing
                if (player.gameMode.useItemOn(player, helper.getLevel(), player.getItemInHand(hand), hand, pot).consumesAction()) {
                    break;
                }
            }
            check(helper, said.size() == (cup ? 0 : 1) && set.contents().getAmount() == (cup ? 500 : 750), (cup ? "a cup" : "no cup") + " in the other hand: "
                    + said + ", " + set.contents().getAmount());
        }
        player.getInventory().clearContent();
        set.setContents(new net.neoforged.neoforge.fluids.FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), 750));
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(table.above()), helper.getLevel(), helper.absolutePos(table.above()), set, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1 && teaIn(drops.getFirst()) == 750, "taken back, it holds the same: " + drops);
        helper.setBlock(table, Blocks.AIR);
        check(helper, helper.getBlockState(table.above()).isAir(), "with nothing under it, it falls");
        helper.succeed();
    }

    /**
     * Over a campfire a Teapot stands as a machine does (the user, 2026-12-25), wherever on the campfire it is used; lit, the fire steeps its
     * tea; with something over the fire already it goes down beside it; the campfire gone, it falls.
     */
    private static void teapotOverFire(GameTestHelper helper) {
        var said = new ArrayList<Component>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        ServerLevel level = helper.getLevel();
        BlockPos fire = new BlockPos(3, 1, 3), over = fire.above(), hearth = helper.absolutePos(fire);
        for (Block campfire : List.of(Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE)) {
            for (boolean lit : new boolean[] {true, false}) {
                for (Direction face : List.of(Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                    String what = campfire + (lit ? ", lit, " : ", out, ") + face;
                    helper.setBlock(over, Blocks.AIR);
                    helper.setBlock(fire, campfire.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, lit));
                    ItemStack teapot = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
                    teapot.set(dev.nookworks.registry.ModDataComponents.FLUID_CONTENTS.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(
                            new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, TeapotItem.CAPACITY)));
                    said.clear();
                    player.setShiftKeyDown(true);
                    player.setItemInHand(InteractionHand.MAIN_HAND, teapot);
                    player.gameMode.useItemOn(player, level, teapot, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(hearth.getX() + 0.5 + face.getStepX() * 0.5,
                            hearth.getY() + (face == Direction.UP ? 7 / 16.0 : 0.2), hearth.getZ() + 0.5 + face.getStepZ() * 0.5), face, hearth, false));
                    player.setShiftKeyDown(false);
                    check(helper, helper.getBlockState(over).is(DrinkBar.TEAPOT.get()) && player.getMainHandItem().isEmpty() && said.isEmpty(),
                            what + ": it stands over the fire, not " + helper.getBlockState(over) + ", said " + said);
                    TeapotBlockEntity pot = helper.getBlockEntity(over, TeapotBlockEntity.class);
                    pot.steep(pot.wants());
                    for (int i = 0; i < TeapotBlockEntity.STEEP; i++) {
                        TeapotBlockEntity.serverTick(level, hearth.above(), pot);
                    }
                    check(helper, (pot.contents().getFluid() == DrinkLiquids.fluid(Liquid.BLACK_TEA)) == lit, what + ": it holds " + pot.contents() + ", and says " + pot.said());
                }
            }
        }
        // a slab over the fire: at its side, on the floor there
        helper.setBlock(over, Blocks.OAK_SLAB);
        helper.setBlock(fire.north().below(), Blocks.STONE);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkBar.TEAPOT_ITEM.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(hearth.getX() + 0.5, hearth.getY() + 0.2, hearth.getZ()), Direction.NORTH, hearth, false));
        player.setShiftKeyDown(false);
        check(helper, helper.getBlockState(over).is(Blocks.OAK_SLAB) && helper.getBlockState(fire.north()).is(DrinkBar.TEAPOT.get()), "no room over it: beside it");
        helper.setBlock(over, Blocks.AIR);
        helper.setBlock(over, DrinkBar.TEAPOT.get());
        helper.setBlock(fire, Blocks.AIR);
        check(helper, helper.getBlockState(over).isAir(), "the campfire gone, it falls: " + helper.getBlockState(over));
        helper.succeed();
    }

    private static void dropsItself(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        for (Block block : DrinkBar.blocks()) {
            BlockState state = block.defaultBlockState();
            var drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(at), null, null, ItemStack.EMPTY);
            check(helper, drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1,
                    block + " drops itself: " + drops);
        }
        helper.succeed();
    }

    /** A full mug under the spout is found by a look at any of it, not only where the tap's neck stands behind it. */
    private static void mugSeen(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos[] bar = bar(helper); // the tap faces east
        BlockPos abs = helper.absolutePos(bar[1]);
        BeerTapBlockEntity tap = helper.getBlockEntity(bar[1], BeerTapBlockEntity.class);
        use(helper, player, bar[1], TRAY, new ItemStack(dev.nookcask.registry.DrinkVessels.BEER_MUG_ITEM.get()));
        tap.glass().pour(helper.getLevel(), abs, beer());
        helper.startSequence().thenExecuteAfter(CupStand.POUR + 3, () -> {
            check(helper, tap.glass().full(), "the mug is full");
            BlockHitResult hit = null;
            for (double x : new double[] {8, 6.5, 9.5}) {
                // two blocks before the tap, the eyes 0.62 blocks over the counter
                hit = DrinkGameTests.look(helper, abs, Direction.EAST, new Vec3(8, 9.92, -32), new Vec3(x, 6, CupStand.Z));
                check(helper, DrinkGameTests.on(hit, abs), "the mug seen at x " + x + " is there to be clicked, not " + hit.getType() + " "
                        + hit.getBlockPos().subtract(abs));
                check(helper, dev.nookcask.machine.Shapes.pixels(hit.getLocation(), abs, Direction.EAST).z < 9, "and it is the glass, not the handle: " + x);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            check(helper, dev.nookcask.drink.HandDrinks.in(player.getMainHandItem()) == beer() && tap.glass().isEmpty(), "the beer in the hand");
        }).thenSucceed();
    }

    /** A full keg three blocks under the tap; between it and the counter nothing, then an empty keg, then a Copper Pipe. */
    private static void tapPastAPipe(GameTestHelper helper) {
        BlockPos full = new BlockPos(3, 1, 3);
        BlockPos tap = full.above(3);
        helper.setBlock(full, DrinkBar.KEG.get().defaultBlockState());
        KegBlockEntity keg = helper.getBlockEntity(full, KegBlockEntity.class);
        dev.nookworks.experience.Move.insertExactly(keg.tank(), net.neoforged.neoforge.transfer.fluid.FluidResource.of(beer()), 1_000);
        helper.setBlock(full.above(2), counter(Direction.NORTH));
        helper.setBlock(tap, DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.FACING, Direction.EAST));
        for (Block between : List.<Block>of(Blocks.AIR, DrinkBar.KEG.get(), ModBlocks.COPPER_PIPE.get())) {
            helper.setBlock(full.above(), between);
            var found = BeerTapBlockEntity.firstIn(BeerTapBlockEntity.source(helper.getLevel(), helper.absolutePos(tap)), 250);
            check(helper, found.getFluid() == beer(), "with " + between + " between, it finds the keg's beer: " + found);
        }
        helper.succeed();
    }

    /** A bucket of wash at an empty keg, an empty bucket at one with three glasses of beer in it. */
    private static void kegSaysWhy(GameTestHelper helper) {
        List<net.minecraft.network.chat.Component> said = new java.util.ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 5.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos at = new BlockPos(3, 1, 3);
        helper.setBlock(at, DrinkBar.KEG.get().defaultBlockState());
        KegBlockEntity keg = helper.getBlockEntity(at, KegBlockEntity.class);
        use(helper, player, at, 8, 8, 1, new ItemStack(DrinkLiquids.of(Liquid.WASH).bucket().get()));
        String wash = said.isEmpty() ? "" : key(said.getLast());
        check(helper, wash.equals("message.nookcask.keg.will_not_take"), "wash at an empty keg: " + wash);
        dev.nookworks.experience.Move.insertExactly(keg.tank(), net.neoforged.neoforge.transfer.fluid.FluidResource.of(beer()), 750);
        use(helper, player, at, 8, 8, 1, new ItemStack(Items.BUCKET));
        String empty = key(said.getLast());
        check(helper, empty.equals("nookcask.machine.too_little_for_bucket") && keg.amount() == 750, "an empty bucket at three glasses of beer: " + empty);
        helper.succeed();
    }

    /**
     * A Beer Tap used on the Keg itself, its top or its end: nothing had come of it and nothing was said, or it stood on the floor before it
     * and drew nothing. Where it goes is told; sneaking, it is set down on the floor all the same.
     */
    private static void tapAtTheKeg(GameTestHelper helper) {
        List<net.minecraft.network.chat.Component> said = new java.util.ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        BlockPos abs = helper.absolutePos(at);
        helper.setBlock(at.north().below(), Blocks.STONE);
        helper.setBlock(at, DrinkBar.KEG.get().defaultBlockState());
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 1.5));
        player.snapTo(near.x, near.y, near.z, 0, 30);
        ItemStack tap = new ItemStack(DrinkBar.BEER_TAP.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, tap);
        for (Direction face : List.of(Direction.UP, Direction.NORTH)) {
            said.clear();
            player.gameMode.useItemOn(player, helper.getLevel(), tap, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false));
            check(helper, said.size() == 1 && key(said.getFirst()).equals("message.nookcask.beer_tap.on_a_counter") && tap.getCount() == 1
                    && helper.getBlockState(at.relative(face)).isAir(), face + ": where it goes is told, and it stays in the hand: " + said);
        }
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), tap, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.NORTH, 0.5), Direction.NORTH, abs, false));
        check(helper, helper.getBlockState(at.north()).is(DrinkBar.BEER_TAP.get()) && tap.isEmpty(), "sneaking, on the floor before it");
        helper.succeed();
    }

    /**
     * A Wine Rack at {@code at} fed {@code n} bottles of one wine as a hopper feeds it, one at a time: vanilla's hopper goes by
     * what the item stacks to, never by the container's own limit.
     */
    private static WineRackBlockEntity hopperFed(GameTestHelper helper, BlockPos at, int n) {
        helper.setBlock(at, DrinkBar.WINE_RACKS.get("spruce").get().defaultBlockState());
        WineRackBlockEntity rack = helper.getBlockEntity(at, WineRackBlockEntity.class);
        for (int i = 1; i <= n; i++) {
            check(helper, HopperBlockEntity.addItem(null, rack, wine(), Direction.UP).isEmpty(), "a hopper puts bottle " + i + " in");
        }
        return rack;
    }

    /** Every bottle in the rack, heaped or not. */
    private static int bottlesIn(WineRackBlockEntity rack) {
        int n = 0;
        for (int place = 0; place < rack.size(); place++) {
            n += rack.item(place).getCount();
        }
        return n;
    }

    /** B1 (S1): six bottles take the six cubbies, and a seventh stays in the hopper. */
    private static void rackFedByHopper(GameTestHelper helper) {
        WineRackBlockEntity rack = hopperFed(helper, new BlockPos(3, 2, 3), WineRackBlock.PLACES);
        for (int place = 0; place < rack.size(); place++) {
            check(helper, rack.item(place).getCount() == 1, "one bottle to a cubby, in cubby " + place + ": " + rack.item(place));
        }
        check(helper, !HopperBlockEntity.addItem(null, rack, wine(), Direction.UP).isEmpty(), "a seventh finds no room");
        helper.succeed();
    }

    /** B1 (S1): a pipe that only asks takes nothing, and one that takes a bottle takes one. */
    private static void rackDrawnByPipe(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        WineRackBlockEntity rack = hopperFed(helper, at, 3);
        ResourceHandler<ItemResource> pipe = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), Direction.DOWN);
        check(helper, pipe != null, "a pipe finds the rack");
        ItemResource bottle = ItemResource.of(wine());
        try (Transaction asking = Transaction.openRoot()) {
            pipe.extract(bottle, 1, asking);
        }
        check(helper, bottlesIn(rack) == 3, "asked and given up, all three are there: " + bottlesIn(rack));
        try (Transaction taking = Transaction.openRoot()) {
            check(helper, pipe.extract(bottle, 1, taking) == 1, "a pipe takes one");
            taking.commit();
        }
        check(helper, bottlesIn(rack) == 2, "and two are left: " + bottlesIn(rack));
        helper.succeed();
    }

    /** B1 (S1): a hopper under the rack with no room for a bottle leaves them all in it. */
    private static void rackOverFullHopper(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        WineRackBlockEntity rack = hopperFed(helper, at, 3);
        helper.setBlock(at.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = helper.getBlockEntity(at.below(), HopperBlockEntity.class);
        for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
            hopper.setItem(slot, new ItemStack(Items.COBBLESTONE, 63));
        }
        HopperBlockEntity.suckInItems(helper.getLevel(), hopper);
        check(helper, bottlesIn(rack) == 3, "no room under it, all three stay: " + bottlesIn(rack));
        helper.succeed();
    }
}
