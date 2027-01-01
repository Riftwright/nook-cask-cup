package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkMilk;
import dev.nookcask.winery.CrusherDestemmerBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.CopperTankBlockEntity;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.CauldronFluidContent;
import net.neoforged.neoforge.fluids.RegisterCauldronFluidContentEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Beside other mods, and vanilla's own hands: a fluid somebody else has a cauldron for, a pipe that asks at any face or none,
 * water and buckets, villagers, fire.
 */
final class NeighbourTests {
    private NeighbourTests() {}

    /**
     * The creative tabs, as they stand beside one another: Nookworks' four, Nook Technology's, ours, with none of ours among theirs (it
     * stood between Nookworks' building and kitchen; the user, 2026-12-29).
     */
    private static void tabAfterTheirs(GameTestHelper helper) {
        List<String> tabs = net.neoforged.neoforge.common.CreativeModeTabRegistry.getSortedCreativeModeTabs().stream()
                .map(tab -> BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab).toString()).toList();
        List<String> ours = tabs.stream().filter(tab -> tab.startsWith("nook")).toList();
        check(helper, ours.stream().filter(tab -> tab.matches("(nookworks|nooktech|nookcask):.*")).toList().equals(List.of("nookworks:building",
                "nookworks:kitchen", "nookworks:workshop", "nookworks:posters", "nooktech:main", "nookcask:drinks")), "in the series' order: " + ours);
        check(helper, tabs.indexOf("minecraft:spawn_eggs") >= 0 && tabs.indexOf("minecraft:spawn_eggs") < tabs.indexOf("nookworks:building"), "after vanilla's: " + tabs);
        helper.succeed();
    }

    static void register() {
        test("neighbours_milk_that_has_a_cauldron_already", NeighbourTests::milkHasACauldron);
        test("neighbours_low_wines_stay_when_drawn_above", 200, NeighbourTests::lowWinesStayAbove);
        test("neighbours_blocks_keep_their_solidity", NeighbourTests::blocksKeepTheirSolidity);
        test("neighbours_a_bucket_poured_on_a_machine_leaves_it", NeighbourTests::bucketLeavesMachine);
        test("neighbours_water_washes_barley_out_as_wheat", NeighbourTests::waterWashesBarley);
        test("neighbours_what_water_carries_off_is_all_there", NeighbourTests::carriedOffWhole);
        test("neighbours_asked_from_no_side_a_machine_keeps_its_grapes", NeighbourTests::keepsItsGrapes);
        test("neighbours_the_bar_burns_as_its_planks", NeighbourTests::barBurns);
        test("neighbours_a_pole_is_not_lost_to_a_pushed_block", NeighbourTests::poleNotLost);
        test("neighbours_low_wines_pass_a_filter_on_their_line", 200, NeighbourTests::lowWinesPassAFilter);
        test("neighbours_our_tab_comes_after_theirs", NeighbourTests::tabAfterTheirs);
    }

    // ---- helpers (LineTests', CropTests') ----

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

    private static int held(DrinkMachineBlockEntity machine, int tank, Fluid fluid) {
        DrinkMachineBlockEntity.Tank t = machine.tanks().get(tank);
        return t.fluid() == fluid ? t.amount() : 0;
    }

    private static FluidPipeBlockEntity pipe(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(at, Block.updateFromNeighbourShapes(ModBlocks.COPPER_PIPE.get().defaultBlockState(), level, helper.absolutePos(at)));
        return (FluidPipeBlockEntity) level.getBlockEntity(helper.absolutePos(at));
    }

    /** The player uses {@code held} on the top of the block at {@code at}. */
    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
    }

    private static int dropped(GameTestHelper helper, ItemLike item) {
        int n = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds())) {
            if (entity.getItem().is(item.asItem())) {
                n += entity.getItem().getCount();
            }
        }
        return n;
    }

    // ---- F-1 ----

    /**
     * F-1 (S1). NeoForge's milk is everybody's: where another mod has a cauldron of it already, ours is not registered over it.
     * The game's own registration is over when a test runs, so milk has a cauldron (ours) and the listener is asked once more, as it
     * would be after another mod's. Before its mend it registers without looking, and NeoForge throws while the game loads. (Nothing is changed:
     * NeoForge looks for the double before it writes.)
     */
    private static void milkHasACauldron(GameTestHelper helper) {
        check(helper, CauldronFluidContent.getForFluid(DrinkMilk.fluid()) != null, "milk has a cauldron");
        try {
            var constructor = RegisterCauldronFluidContentEvent.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            var listener = DrinkMilk.class.getDeclaredMethod("cauldronFluid", RegisterCauldronFluidContentEvent.class);
            listener.setAccessible(true);
            listener.invoke(null, constructor.newInstance());
        } catch (InvocationTargetException e) {
            check(helper, false, "milk has a cauldron already, whoever's: ours registered over it stops the game at its start: " + e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    // ---- F-2 ----

    /**
     * F-2 (S2). LineTests.lowWinesStay at the upper half: a Copper Pipe set to pull there into a Copper Tank leaves the low wines in the
     * still for their second run, as at the lower half, and so does whoever asks from no side; the new make is given out there as
     * ever. Before its mend the upper half hands out the tanks themselves, so the low wines are gone and no new make is ever made.
     */
    private static void lowWinesStayAbove(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(1, 2, 3);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        PotStillBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        fill(still, 0, fluid(Liquid.WASH), 250);
        fill(still, 2, fluid(Liquid.LOW_WINES), 375);
        helper.setBlock(at.above().east(2), ModBlocks.COPPER_TANK.get());
        FluidPipeBlockEntity pipe = pipe(helper, at.above().east());
        check(helper, pipe.cycle(level, Direction.WEST) == FluidPipeBlockEntity.SideSetting.PULLING, "the pipe is set to pull");
        helper.runAfterDelay(100, () -> {
            CopperTankBlockEntity tank = (CopperTankBlockEntity) level.getBlockEntity(helper.absolutePos(at.above().east(2)));
            check(helper, tank.amount() == 0 && held(still, 2, fluid(Liquid.LOW_WINES)) == 375,
                    "the low wines wait in the still for their second run: " + tank.amount() + " of " + tank.resource() + " in the tank, "
                            + still.tanks().get(2).amount() + " left");
            fill(still, 1, fluid(Liquid.NEW_MAKE), 250);
            FluidResource low = FluidResource.of(fluid(Liquid.LOW_WINES));
            BlockPos foot = helper.absolutePos(at);
            List<String> given = new ArrayList<>();
            ResourceHandler<FluidResource> east = level.getCapability(Capabilities.Fluid.BLOCK, foot.above(), Direction.EAST);
            ResourceHandler<FluidResource> above = level.getCapability(Capabilities.Fluid.BLOCK, foot.above(), null);
            ResourceHandler<FluidResource> below = level.getCapability(Capabilities.Fluid.BLOCK, foot, null);
            if (east != null && Move.extract(east, low, 375) > 0) {
                given.add("the upper half, east");
            }
            if (above != null && Move.extract(above, low, 375) > 0) {
                given.add("the upper half, from no side");
            }
            if (below != null && Move.extract(below, low, 375) > 0) {
                given.add("the lower half, from no side");
            }
            check(helper, given.isEmpty(), "low wines given out to a stranger: " + given);
            check(helper, east != null && Move.extract(east, FluidResource.of(fluid(Liquid.NEW_MAKE)), 250) == 250,
                    "the new make is drawn at the upper half as ever");
            helper.succeed();
        });
    }

    // ---- F-3 ----

    /**
     * F-3 (S2). Nookworks' blocks_keep_their_solidity, on ours: 26.4 reads by tag what a liquid washes away and what stops rain and
     * feet, so a block that is solid in some state is in #minecraft:blocks_motion (by blocks_motion_no_leaves) and any other in
     * #minecraft:washed_away_by_fluids. Before its mend no block of ours is in either but by way of vanilla's own tags (logs, leaves, cauldrons).
     */
    private static void blocksKeepTheirSolidity(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            BlockState state = block.defaultBlockState();
            if (block.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::isSolid)) {
                if (!state.is(BlockTags.BLOCKS_MOTION)) {
                    wrong.add(id + " is solid, but not in #minecraft:blocks_motion");
                }
            } else if (!(block instanceof LiquidBlockContainer) && !state.is(BlockTags.WASHED_AWAY_BY_FLUIDS)) {
                wrong.add(id + " is not solid, but not in #minecraft:washed_away_by_fluids");
            }
        }
        check(helper, wrong.isEmpty(), wrong.size() + ": " + String.join(" | ", wrong));
        helper.succeed();
    }

    /**
     * F-3 (S2). Technology's rule for its machines: a bucket of water poured where a machine stands washes none away. Poured for real into
     * the Pot Still's neck (a player sneaking with the bucket on its shoulder does it, or pouring on a wall beside it), then every
     * state of every machine asked. Before its mend the still is broken off its place, and the Tea Tray would be.
     */
    private static void bucketLeavesMachine(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        Block still = DrinkMachines.POT_STILL.get();
        place(helper, at, still, PotStillBlockEntity.class);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        ((BucketItem) Items.WATER_BUCKET).emptyContents(null, helper.getLevel(), helper.absolutePos(at.above()), null, bucket);
        boolean stands = helper.getBlockState(at).is(still) && helper.getBlockState(at.above()).is(still);
        List<String> goes = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof DrinkMachineBlock) {
                block.getStateDefinition().getPossibleStates().stream().filter(state -> state.canBeReplaced(Fluids.WATER)).findFirst()
                        .ifPresent(state -> goes.add(state.toString()));
            }
        }
        check(helper, stands && goes.isEmpty(), (stands ? "the still stands" : "a bucket of water in the still's neck broke it off its place")
                + "; machines a bucket takes the place of: " + goes);
        helper.succeed();
    }

    /**
     * F-3 (S2). Water let into a field washes ripe barley out as it does wheat (and Nookworks' corn). Each crop in a trough of two
     * cells, the water in the other. Before its mend the wheat is water after a few ticks and the barley stands dry as a wall.
     */
    private static void waterWashesBarley(GameTestHelper helper) {
        BlockPos wheat = new BlockPos(3, 2, 1);
        BlockPos barley = new BlockPos(3, 2, 5);
        for (BlockPos crop : List.of(wheat, barley)) {
            for (BlockPos cell : BlockPos.betweenClosed(crop.offset(-2, -1, -1), crop.offset(1, 0, 1))) {
                if (!cell.equals(crop) && !cell.equals(crop.west())) {
                    helper.setBlock(cell.immutable(), cell.equals(crop.below()) ? Blocks.FARMLAND : Blocks.STONE);
                }
            }
        }
        helper.setBlock(wheat, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        helper.setBlock(barley, DrinkCrops.BARLEY.get().getStateForAge(DrinkCrops.BARLEY.get().getMaxAge()));
        check(helper, helper.getBlockState(wheat).is(Blocks.WHEAT) && helper.getBlockState(barley).is(DrinkCrops.BARLEY.get()), "both stand");
        helper.setBlock(wheat.west(), Blocks.WATER);
        helper.setBlock(barley.west(), Blocks.WATER);
        helper.runAfterDelay(40, () -> {
            check(helper, helper.getBlockState(wheat).is(Blocks.WATER), "the water runs over the wheat: " + helper.getBlockState(wheat));
            check(helper, helper.getBlockState(barley).is(Blocks.WATER), "and over the barley: " + helper.getBlockState(barley));
            helper.succeed();
        });
    }

    /** What the water takes off its place lies there whole: a teapot, a bottle, a cheese, and a vine's wire with its cutting. */
    private static void carriedOffWhole(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 4, 3.5));
        player.snapTo(near.x, near.y, near.z);
        List<BlockPos> places = List.of(new BlockPos(1, 2, 1), new BlockPos(1, 2, 5), new BlockPos(5, 2, 1), new BlockPos(5, 2, 5));
        for (BlockPos at : places) { // each in a well of its own
            for (BlockPos cell : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (cell.getX() != at.getX() || cell.getZ() != at.getZ() || cell.getY() < at.getY()) {
                    helper.setBlock(cell.immutable(), Blocks.GLASS);
                }
            }
        }
        helper.setBlock(places.get(0), DrinkBar.TEAPOT.get());
        player.setShiftKeyDown(true);
        use(helper, player, places.get(1).below(), new ItemStack(DrinkBottling.BOTTLED_VODKA.get()));
        player.setShiftKeyDown(false);
        check(helper, helper.getBlockState(places.get(1)).is(DrinkBottling.STANDING_BOTTLES.get()), "a bottle stands: " + helper.getBlockState(places.get(1)));
        helper.setBlock(places.get(2), DrinkKitchen.CHEESE_WHEEL.get());
        BlockState vine = DrinkCrops.MERLOT.vine().get().defaultBlockState();
        helper.setBlock(places.get(3).below(), Blocks.GRASS_BLOCK);
        helper.setBlock(places.get(3), vine);
        helper.setBlock(places.get(3).above(), vine.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        check(helper, helper.getBlockState(places.get(3)).is(vine.getBlock()), "a vine stands: " + helper.getBlockState(places.get(3)));
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.setBlock(places.get(0).above(), Blocks.WATER);
        helper.setBlock(places.get(1).above(), Blocks.WATER);
        helper.setBlock(places.get(2).above(), Blocks.WATER);
        helper.setBlock(places.get(3).above(2), Blocks.WATER);
        helper.runAfterDelay(40, () -> {
            for (BlockPos at : places) {
                check(helper, helper.getBlockState(at).is(Blocks.WATER), "the water is over it: " + helper.getBlockState(at));
            }
            check(helper, dropped(helper, DrinkBar.TEAPOT_ITEM.get()) == 1, "the teapot lies there");
            check(helper, dropped(helper, DrinkBottling.BOTTLED_VODKA.get()) == 1, "the bottle lies there");
            check(helper, dropped(helper, DrinkKitchen.CHEESE_WHEEL_ITEM.get()) == 1, "the cheese lies there");
            check(helper, dropped(helper, DrinkCrops.TRELLIS_WIRE.get()) == 1, "the vine's wire lies there");
            check(helper, dropped(helper, DrinkCrops.MERLOT.cutting().get()) == 1, "and its cutting");
            helper.succeed();
        });
    }

    // ---- F-5 ----

    /**
     * F-5 (S3). Asked from no side, as some mods ask, a machine gives out only what it gives out at some face (Nookworks' and Technology's
     * rule): the Crusher gives nothing out at any. Before its mend NeoForge's own wrapper lets the grapes out.
     */
    private static void keepsItsGrapes(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        CrusherDestemmerBlockEntity crusher = place(helper, at, DrinkMachines.CRUSHER_DESTEMMER.get(), CrusherDestemmerBlockEntity.class);
        ItemStack grapes = new ItemStack(DrinkCrops.CHARDONNAY.grapes().get(), 8);
        crusher.setItem(0, grapes.copy());
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(at), null);
        int taken = handler == null ? 0 : Move.extract(handler, ItemResource.of(grapes), 8);
        check(helper, taken == 0, "asked from no side, the Crusher keeps the grapes it is to crush: " + taken + " taken");
        helper.succeed();
    }

    // ---- F-6 ----

    /**
     * F-6 (S3). DECISIONS: each piece of the bar "sounds, burns and shows on a map as its planks". BarTests.everyWood asks only whether
     * lava lights it; here the fire beside it and the furnace are asked too, as for Nookworks' chairs. Before its mend every odds is 0, and no
     * piece is fuel. (The fuel can be left out if it is not wanted: drop the second check.)
     */
    private static void barBurns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        List<Map<String, ? extends Supplier<? extends Block>>> pieces = List.of(DrinkBar.COUNTERS, DrinkBar.STOOLS,
                DrinkBar.STEMWARE_RACKS, DrinkBar.BACK_BAR_SHELVES, DrinkBar.WINE_RACKS);
        List<String> odds = new ArrayList<>();
        List<String> fuel = new ArrayList<>();
        for (String wood : DrinkBar.WOODS) {
            Block planks = BuiltInRegistries.BLOCK.getValue(
                    Identifier.fromNamespaceAndPath(wood.equals("dawnwood") ? "nookworks" : "minecraft", wood + "_planks"));
            check(helper, planks != Blocks.AIR, "planks of " + wood);
            BlockState like = planks.defaultBlockState();
            for (var piece : pieces) {
                Block made = piece.get(wood).get();
                BlockState state = made.defaultBlockState();
                if (state.getIgniteOdds(level, pos, Direction.UP) != like.getIgniteOdds(level, pos, Direction.UP)
                        || state.getBurnOdds(level, pos, Direction.UP) != like.getBurnOdds(level, pos, Direction.UP)) {
                    odds.add(BuiltInRegistries.BLOCK.getKey(made).getPath());
                }
                if (new ItemStack(made).has(DataComponents.COOKING_FUEL) != new ItemStack(planks).has(DataComponents.COOKING_FUEL)) {
                    fuel.add(BuiltInRegistries.BLOCK.getKey(made).getPath());
                }
            }
        }
        check(helper, odds.isEmpty(), odds.size() + " do not burn beside a fire as their planks do: " + odds);
        check(helper, fuel.isEmpty(), fuel.size() + " are fuel, or not, as their planks are not: " + fuel);
        helper.succeed();
    }

    // ---- F-7 ----

    /**
     * F-7 (S3). Whatever fells a hop bine, the pole set up by hand - three sticks - is not lost with it: it stands there again, or, where
     * something else is in its place by then, lies there. Here a piston pushes a stone into the bine's foot. Before its mend the pole is set back
     * only into air, and where that fails nothing drops it. (With H's mend for the lost soil alone this one still fails.)
     */
    private static void poleNotLost(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 5.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos soil = new BlockPos(2, 1, 2);
        BlockPos foot = soil.above();
        helper.setBlock(soil, Blocks.FARMLAND);
        use(helper, player, soil, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        use(helper, player, foot.above(), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(foot).is(DrinkCrops.HOP_BINE.get()), "a bine at its pole: " + helper.getBlockState(foot));
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.setBlock(foot.east(), Blocks.STONE);
        helper.setBlock(foot.east(2), Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        helper.setBlock(foot.east(3), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(15, () -> {
            check(helper, helper.getBlockState(foot).is(Blocks.STONE) && helper.getBlockState(foot.above()).isAir()
                    && dropped(helper, DrinkCrops.HOP_RHIZOME.get()) == 1, "the stone pushed in fells the bine, which gives its rhizome back: "
                            + helper.getBlockState(foot));
            int poles = dropped(helper, DrinkCrops.HOP_POLE_ITEM.get());
            check(helper, poles == 1, "and its pole, which has no place to stand, is given back too: " + poles);
            helper.succeed();
        });
    }

    // ---- F-10 ----

    /**
     * F-10 (S3). LineTests.lowWines with a Charcoal Filter on the same line: it takes no low wines, so they go on to the next still as
     * without it. Before its mend its empty output tank, which only the filter itself fills, passes for a taker, and they stay in the first.
     */
    private static void lowWinesPassAFilter(GameTestHelper helper) {
        PotStillBlockEntity first = place(helper, new BlockPos(1, 1, 3), DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        PotStillBlockEntity second = place(helper, new BlockPos(3, 1, 3), DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        place(helper, new BlockPos(2, 1, 4), DrinkMachines.CHARCOAL_FILTER.get(), CharcoalFilterBlockEntity.class);
        fill(first, 2, fluid(Liquid.LOW_WINES), 750);
        FluidPipeBlockEntity between = pipe(helper, new BlockPos(2, 1, 3));
        helper.runAfterDelay(120, () -> {
            int there = held(second, 0, fluid(Liquid.LOW_WINES));
            check(helper, there >= 700 && there + between.stored() + held(first, 2, fluid(Liquid.LOW_WINES)) == 750,
                    "the low wines go on to the next still, past what does not take them: " + there + " there, " + between.stored()
                            + " on the way, " + first.tanks().get(2).amount() + " left");
            helper.succeed();
        });
    }
}
