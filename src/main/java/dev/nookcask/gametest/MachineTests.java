package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.BrewKettleBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.DrinkRecipes;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookcask.winery.OakCaskBlockEntity;
import dev.nookworks.Decimals;
import dev.nookworks.feature.WrenchRecovery;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.item.WrenchItem;
import dev.nookworks.item.WrenchMode;
import dev.nookworks.machine.Crankable;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The winery's and brewery's machines (the user, 2026-12-08: 「それぞれの液体を作る農場、機材も専用で作る」): each makes what
 * its table says, only with what it needs (heat under a kettle or still, charcoal in a filter), a handle turned by hand;
 * a tank's fermented skins come out at its foot; a cask matures as a whole and blends what is added; buckets pour in and
 * draw out by hand, pipes reach a tall machine at its top half too; a tall machine breaks whole and drops once.
 * The grapes and barley are the plants' part's (their tags), so the machines here are worked from what they make next.
 */
final class MachineTests {
    private MachineTests() {}

    static void register() {
        test("machines_press_skins_into_wine", MachineTests::press);
        test("machines_tank_ferments_and_leaves_skins", MachineTests::ferment);
        test("machines_tank_pours_a_glass_from_its_tap", MachineTests::tankTap);
        test("machines_kettle_needs_heat", MachineTests::kettle);
        test("machines_still_distills_wash", MachineTests::still);
        test("machines_cask_matures_and_blends", MachineTests::cask);
        test("machines_filter_needs_charcoal", MachineTests::filter);
        test("machines_a_packs_large_batch_wants_all_its_charcoal_and_hops", MachineTests::largeBatch);
        test("machines_buckets_by_hand_and_pipes_at_the_top", MachineTests::byHand);
        test("machines_a_bottle_is_told_a_must_has_no_bottle", MachineTests::noBottle);
        test("machines_the_wrench_takes_each_machine_up", MachineTests::wrench);
        test("machines_tall_ones_break_whole", MachineTests::tallBreak);
        test("machines_every_block_with_entities_has_one_in_every_state", MachineTests::entityInEveryState);
        test("machines_one_named_at_an_anvil_keeps_its_name", MachineTests::namesKept);
    }

    /**
     * A machine set down from an item named at an anvil goes by that name, and broken - a tall one at its top half - it
     * is on the item again, as Nookworks' machines keep theirs (the user, 2026-12-14: 「残す」); one with no name drops
     * with none, and stacks with a new one.
     */
    private static void namesKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Component given = Component.literal("House Red");
        List<String> problems = new ArrayList<>();
        int seen = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            String name = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (!name.startsWith(NookCask.MODID + ":") || !(block instanceof DrinkMachineBlock)) {
                continue;
            }
            seen++;
            for (boolean named : new boolean[] {true, false}) {
                BlockPos at = new BlockPos(3, 1, 3);
                BlockPos abs = helper.absolutePos(at);
                helper.setBlock(at.above(), Blocks.AIR);
                helper.setBlock(at, Blocks.AIR);
                helper.setBlock(at.below(), Blocks.STONE);
                ServerPlayer player = DrinkGameTests.serverPlayer(helper);
                player.setGameMode(GameType.SURVIVAL);
                player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 2.5);
                ItemStack stack = new ItemStack(block);
                if (named) {
                    stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, given);
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atBottomCenterOf(abs), Direction.UP, abs.below(), false));
                if (!(level.getBlockEntity(abs) instanceof DrinkMachineBlockEntity machine)) {
                    problems.add(name + " was not set down: " + level.getBlockState(abs));
                    break;
                }
                if (!machine.getDisplayName().equals(named ? given : block.getName())) {
                    problems.add(name + " goes by " + machine.getDisplayName().getString());
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                player.gameMode.destroyBlock(block instanceof TallMachineBlock ? abs.above() : abs);
                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3), e -> e.getItem().is(block.asItem()));
                if (drops.size() != 1) {
                    problems.add(name + " dropped " + drops.size());
                } else if (!java.util.Objects.equals(drops.get(0).getItem().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME),
                        named ? given : null)) {
                    problems.add(name + (named ? " lost its name" : " was given a name"));
                } else if (!named && !ItemStack.isSameItemSameComponents(drops.get(0).getItem(), new ItemStack(block))) {
                    problems.add(name + " does not stack with a new one");
                }
                drops.forEach(ItemEntity::discard);
            }
        }
        check(helper, seen >= 13 && problems.isEmpty(), seen + " machines: " + String.join(" | ", problems));
        helper.succeed();
    }

    /**
     * Every block of ours with block entities gives one in each of its states (Nookworks found the gap in its own,
     * 2026-12-09): world generation - a structure's template, as an add-on's towns may set our blocks - puts a
     * placeholder at every such block, and the chunk, once loaded, asks the block for its entity there; a state with none
     * (a tall machine's upper half, until then) left "Tried to load a block entity ... but failed" in the server's log,
     * once for each. Placed, a tall machine's upper half holds an empty one of its own: the machine is the lower half's.
     */
    private static void entityInEveryState(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookCask.MODID)
                    || !(block instanceof net.minecraft.world.level.block.EntityBlock entityBlock)) {
                continue;
            }
            checked++;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                try {
                    if (entityBlock.newBlockEntity(BlockPos.ZERO, state) == null) {
                        missing.add(state.toString());
                        break; // one state is enough to name the block
                    }
                } catch (RuntimeException e) {
                    missing.add(state + " (" + e + ")");
                    break;
                }
            }
        }
        check(helper, checked > 0, "no block of ours has block entities");
        check(helper, missing.isEmpty(), "no block entity for " + missing);
        BlockPos at = new BlockPos(1, 1, 1);
        PotStillBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        BlockPos top = helper.absolutePos(at.above());
        var upper = helper.getLevel().getBlockEntity(top);
        check(helper, upper != null && !(upper instanceof DrinkMachineBlockEntity), "the upper half's block entity: " + upper);
        check(helper, DrinkMachines.POT_STILL.get().machine(helper.getLevel(), top, helper.getLevel().getBlockState(top)) == still,
                "the upper half reaches the still below");
        check(helper, helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, top, Direction.UP) != null,
                "a pipe at the upper half still reaches the still's tanks");
        helper.succeed();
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

    /** Ticks the machine {@code n} times, as the server would. */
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

    private static void press(GameTestHelper helper) {
        BasketPressBlockEntity press = place(helper, new BlockPos(3, 1, 3), DrinkMachines.BASKET_PRESS.get(), BasketPressBlockEntity.class);
        // nothing to press: a turn does nothing, and a Motor would wait
        check(helper, !press.wantsTurn(), "an empty press wants no turn");
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkMachines.FERMENTED_POMACE.get(), 4));
        check(helper, press.wantsTurn(), "a press with skins in it wants turning");
        for (int i = 0; i < 40; i++) {
            ((Crankable) press).turn(helper.getLevel());
        }
        check(helper, held(press, 0, fluid(Liquid.RED_WINE)) == 1_000, "four lots of skins press out a bucket of red wine: "
                + press.tanks().get(0).amount());
        check(helper, press.getItem(BasketPressBlockEntity.LEFTOVER).is(DrinkMachines.POMACE.get())
                && press.getItem(BasketPressBlockEntity.LEFTOVER).getCount() == 4, "and leave their pomace");
        check(helper, press.getItem(BasketPressBlockEntity.INPUT).isEmpty() && !press.wantsTurn(), "all pressed, it wants no more turns");
        helper.succeed();
    }

    /**
     * The Fermentation Tank's tap (the user, 2026-12-21: 「蛇口の下にグラスを置いたら直接ワインを注げる」): a glass set under it is
     * poured of the wine it has made and comes back full into the hand, the must beside it untouched; with too little for
     * a glass it waits; what is not a drink (wash) is not poured; its skins and its glass are taken out apart.
     */
    private static void tankTap(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        ServerPlayer player = CafeTests.barista(helper);
        fill(tank, 0, fluid(Liquid.RED_MUST), 1_000);
        Tanks.set(tank.tanks().get(1).handler(), fluid(Liquid.RED_WINE), 400);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.nookworks.registry.ModBlocks.WINE_GLASS.get()));
        CafeTests.clickTray(helper, player, at);
        check(helper, player.getMainHandItem().isEmpty() && CupStand.vessel(tank.getItem(FermentationTankBlockEntity.CUP)), "the glass is set under the tap");
        run(helper, tank, CupStand.SLIDE + 3);
        check(helper, tank.cups().pouring() && held(tank, 1, fluid(Liquid.RED_WINE)) == 150 && tank.tanks().get(0).amount() == 1_000,
                "a glass is poured of the wine, none of the must");
        check(helper, tank.canTakeItemThroughFace(FermentationTankBlockEntity.POMACE, ItemStack.EMPTY, Direction.DOWN)
                && !tank.canTakeItemThroughFace(FermentationTankBlockEntity.CUP, ItemStack.EMPTY, Direction.DOWN), "a hopper waits for the pour");
        run(helper, tank, CupStand.POUR + 1);
        CafeTests.clickTray(helper, player, at);
        check(helper, HandDrinks.in(player.getMainHandItem()) == fluid(Liquid.RED_WINE) && tank.getItem(FermentationTankBlockEntity.CUP).isEmpty(),
                "a glass of red wine in the hand: " + player.getMainHandItem());
        // a cup and a half was there: the half pours nothing, and wash is no drink
        for (Liquid liquid : List.of(Liquid.RED_WINE, Liquid.WASH)) {
            Tanks.set(tank.tanks().get(1).handler(), fluid(liquid), liquid == Liquid.WASH ? 1_000 : 150);
            tank.setItem(FermentationTankBlockEntity.CUP, new ItemStack(dev.nookworks.registry.ModBlocks.WINE_GLASS.get()));
            run(helper, tank, CupStand.SLIDE + 5);
            check(helper, !tank.cups().pouring() && CupStand.vessel(tank.getItem(FermentationTankBlockEntity.CUP)), "nothing to pour of " + liquid.id());
        }
        // it says why, and takes no cup for it out of a hand
        check(helper, key(tank.said()).equals("nookcask.fermentation_tank.distil"), "a cup under wash is told of the still: " + key(tank.said()));
        tank.setItem(FermentationTankBlockEntity.CUP, ItemStack.EMPTY);
        ((DrinkGameTests.Guest) player).said.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.nookworks.registry.ModBlocks.WINE_GLASS.get()));
        CafeTests.clickTray(helper, player, at);
        check(helper, tank.getItem(FermentationTankBlockEntity.CUP).isEmpty() && CupStand.vessel(player.getMainHandItem())
                && key(((DrinkGameTests.Guest) player).said.getLast()).equals("nookcask.fermentation_tank.distil"), "the glass stays in the hand, and it says why");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, !tank.canPlaceItem(FermentationTankBlockEntity.POMACE, new ItemStack(DrinkMachines.FERMENTED_POMACE.get()))
                && !tank.canPlaceItem(FermentationTankBlockEntity.CUP, new ItemStack(Items.APPLE)), "nothing but a glass goes in");
        helper.succeed();
    }

    private static void ferment(GameTestHelper helper) {
        FermentationTankBlockEntity tank = place(helper, new BlockPos(3, 1, 3), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(tank, 0, fluid(Liquid.RED_MUST), 1_000);
        // its whole charge at once: a bucket takes a quarter bucket's 600 ticks and a fifth of three times that again
        run(helper, tank, 959);
        check(helper, tank.tanks().get(1).amount() == 0, "a charge takes its time");
        run(helper, tank, 1);
        check(helper, held(tank, 1, fluid(Liquid.RED_WINE)) == 1_000 && tank.tanks().get(0).amount() == 0, "the bucket is all wine");
        check(helper, tank.getItem(FermentationTankBlockEntity.POMACE).is(DrinkMachines.FERMENTED_POMACE.get()),
                "the skins of a bucket of red must are left for the press");
        // a white is fermented from pressed juice, with no skins
        FermentationTankBlockEntity white = place(helper, new BlockPos(1, 1, 1), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(white, 0, fluid(Liquid.GRAPE_JUICE), 1_000);
        run(helper, white, 600 * 4);
        check(helper, held(white, 1, fluid(Liquid.WHITE_WINE)) == 1_000 && white.getItem(0).isEmpty(), "juice into white wine, no skins");
        // a wort without hops ferments into wash, with hops into beer
        FermentationTankBlockEntity beer = place(helper, new BlockPos(5, 1, 1), DrinkMachines.FERMENTATION_TANK.get(),
                FermentationTankBlockEntity.class);
        fill(beer, 0, fluid(Liquid.HOPPED_WORT), 250);
        run(helper, beer, 500);
        check(helper, held(beer, 1, fluid(Liquid.BEER)) == 250, "hopped wort into beer");
        // water is no must: it is not taken in
        check(helper, !tank.tanks().get(0).handler().isValid(0, FluidResource.of(Fluids.WATER)), "a fermentation tank takes no water");
        helper.succeed();
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : line.getString();
    }

    private static void kettle(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        BrewKettleBlockEntity kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, Fluids.WATER, 1_000);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 4));
        run(helper, kettle, 400);
        check(helper, kettle.tanks().get(1).amount() == 0, "a kettle with no heat under it does not mash");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, kettle, 60);
        check(helper, key(kettle.said()).equals("nookcask.brew_kettle.mashing"), "with no hops it mashes: " + key(kettle.said()));
        run(helper, kettle, 120 * 4 - 60);
        check(helper, held(kettle, 1, fluid(Liquid.WORT)) == 1_000, "over heat, four grist and a bucket of water mash into a bucket of wort: "
                + kettle.tanks().get(1).amount());
        check(helper, kettle.tanks().get(0).amount() == 0 && kettle.getItem(BrewKettleBlockEntity.GRAIN).isEmpty(), "the water and grist used");
        // with hops: mashed, then boiled with them, and it says which
        fill(kettle, 0, Fluids.WATER, 250);
        fill(kettle, 1, fluid(Liquid.WORT), 0);
        kettle.setItem(BrewKettleBlockEntity.GRAIN, new ItemStack(DrinkMachines.MALT_GRIST.get(), 1));
        kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 1));
        run(helper, kettle, 119);
        check(helper, key(kettle.said()).equals("nookcask.brew_kettle.mashing") && kettle.tanks().get(1).amount() == 0, "first the mash");
        run(helper, kettle, 2);
        check(helper, key(kettle.said()).equals("nookcask.brew_kettle.boiling") && kettle.tanks().get(1).amount() == 0,
                "then the boil with the hops: " + key(kettle.said()));
        run(helper, kettle, 79);
        check(helper, held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 250, "and the hopped wort comes out after both");
        helper.succeed();
    }

    private static void still(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        PotStillBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), PotStillBlockEntity.class);
        fill(still, 0, fluid(Liquid.WASH), 1_500);
        run(helper, still, 600);
        check(helper, still.tanks().get(1).amount() == 0, "a cold still makes nothing");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, still, 600);
        check(helper, held(still, 2, fluid(Liquid.LOW_WINES)) == 750 && still.tanks().get(0).amount() == 0 && still.tanks().get(1).amount() == 0,
                "over heat, a bucket and a half of wash runs off as low wines, half as much, into a receiver of their own");
        // the second run, of its own accord once the wash is gone
        run(helper, still, 60);
        check(helper, still.said().getContents() instanceof TranslatableContents line && line.getKey().equals("nookcask.pot_still.working")
                && line.getArgs()[0] instanceof Component from && key(from).equals("block.nookcask.low_wines"), "it says it runs the low wines: " + still.said());
        run(helper, still, 540);
        check(helper, held(still, 1, fluid(Liquid.NEW_MAKE)) == 500 && still.tanks().get(2).amount() == 0,
                "run again, they give half a bucket of new make: a third of the wash");
        // its spirit receiver full, it goes on with the wash it has room for, then says it is full
        fill(still, 1, fluid(Liquid.NEW_MAKE), PotStillBlockEntity.SPIRIT);
        fill(still, 0, fluid(Liquid.WASH), PotStillBlockEntity.WASH);
        run(helper, still, 5 * 300);
        check(helper, held(still, 2, fluid(Liquid.LOW_WINES)) == PotStillBlockEntity.LOW_WINES && still.tanks().get(0).amount() == 0
                && key(still.said()).equals("nookcask.machine.tank_full"), "a full pot run down, its spirit still not drawn off: " + key(still.said()));
        fill(still, 1, fluid(Liquid.NEW_MAKE), 0);
        run(helper, still, 4 * 300);
        check(helper, held(still, 1, fluid(Liquid.NEW_MAKE)) == 1_000 && still.tanks().get(2).amount() == 0, "drawn off, the second run goes on");
        helper.succeed();
    }

    private static void cask(GameTestHelper helper) {
        OakCaskBlockEntity cask = place(helper, new BlockPos(3, 1, 3), DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        ResourceHandler<FluidResource> pipe = cask.fluids(Direction.UP);
        check(helper, pipe != null && dev.nookworks.experience.Move.insert(pipe, FluidResource.of(Fluids.WATER), 250) == 0,
                "a cask takes no water");
        check(helper, dev.nookworks.experience.Move.insert(pipe, FluidResource.of(fluid(Liquid.NEW_MAKE)), 500) == 500, "a pipe fills it with new make");
        run(helper, cask, 36_000);
        check(helper, cask.maturing() && dev.nookworks.experience.Move.extract(pipe, FluidResource.of(fluid(Liquid.NEW_MAKE)), 250) == 0,
                "half matured, a pipe draws nothing from it");
        // as much again added: the cask's age goes back by half, so it needs as long again as it had
        check(helper, dev.nookworks.experience.Move.insert(pipe, FluidResource.of(fluid(Liquid.NEW_MAKE)), 500) == 500, "more is blended in");
        run(helper, cask, 53_999);
        check(helper, cask.maturing(), "blended, it is not done when the first spirit would have been");
        run(helper, cask, 1);
        check(helper, held(cask, 0, fluid(Liquid.WHISKY)) == 1_000, "three days in the wood, and the bucket is whisky: " + cask.tanks().get(0).amount());
        check(helper, dev.nookworks.experience.Move.extract(pipe, FluidResource.of(fluid(Liquid.WHISKY)), 250) == 250, "matured, a pipe draws it");
        // a cup of every two buckets is the angels', and nothing of less; in whole cups, whatever went in
        for (int[] amounts : new int[][] {{4_000, 3_500}, {3_000, 2_750}, {2_000, 1_750}, {1_990, 1_750}, {700, 500}, {500, 500}, {250, 250}}) {
            fill(cask, 0, fluid(Liquid.NEW_MAKE), amounts[0]);
            run(helper, cask, 72_001);
            check(helper, held(cask, 0, fluid(Liquid.WHISKY)) == amounts[1], amounts[0] + " mB of new make: " + cask.tanks().get(0).amount() + " mB of whisky");
        }
        helper.succeed();
    }

    private static void filter(GameTestHelper helper) {
        CharcoalFilterBlockEntity filter = place(helper, new BlockPos(3, 1, 3), DrinkMachines.CHARCOAL_FILTER.get(), CharcoalFilterBlockEntity.class);
        fill(filter, 0, fluid(Liquid.NEW_MAKE), 1_250);
        run(helper, filter, 400);
        check(helper, filter.tanks().get(1).amount() == 0, "with no charcoal it filters nothing");
        check(helper, filter.high() == 0 && !filter.filters(), "nothing behind its window");
        check(helper, filter.canPlaceItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL))
                && !filter.canPlaceItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.COAL)), "charcoal goes in, coal does not");
        filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL, 1));
        check(helper, filter.high() == 1 && !filter.filters(), "charcoal behind its window, before a tick no drop on its way");
        run(helper, filter, 20);
        check(helper, filter.high() == 1 && filter.filters(), "at work, drops seen on their way down: " + filter.high());
        run(helper, filter, 200 * 4 - 20);
        check(helper, held(filter, 1, fluid(Liquid.VODKA)) == 1_000, "a bucket of new make through a piece of charcoal: vodka");
        run(helper, filter, 400);
        check(helper, held(filter, 1, fluid(Liquid.VODKA)) == 1_000, "the charcoal spent, it stops");
        check(helper, filter.high() == 0 && !filter.filters(), "its window empty again, and no drops");
        helper.succeed();
    }

    /** A datapack's batch larger than a piece of charcoal or a handful of hops does for: it waits for as many as it takes (a review, 2026-12-26). */
    private static void largeBatch(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        var vodka = new DrinkRecipes.Process(fluid(Liquid.VODKA).builtInRegistryHolder(), 1_500, 1_500, 200, java.util.Optional.empty(), 1_000);
        DrinkGameTests.withEntry(BuiltInRegistries.FLUID, DrinkRecipes.FILTERING, fluid(Liquid.NEW_MAKE), vodka, () -> {
            CharcoalFilterBlockEntity filter = place(helper, at, DrinkMachines.CHARCOAL_FILTER.get(), CharcoalFilterBlockEntity.class);
            fill(filter, 0, fluid(Liquid.NEW_MAKE), 1_500);
            filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL));
            run(helper, filter, 300);
            check(helper, filter.tanks().get(1).amount() == 0 && key(filter.said()).equals("nookcask.charcoal_filter.no_charcoal"),
                    "a piece of charcoal filters no bucket and a half: " + filter.tanks().get(1).amount() + ", " + key(filter.said()));
            filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL, 2));
            run(helper, filter, 200);
            check(helper, held(filter, 1, fluid(Liquid.VODKA)) == 1_500 && filter.getItem(CharcoalFilterBlockEntity.CHARCOAL).isEmpty(), "two do");
            fill(filter, 1, fluid(Liquid.VODKA), 0);
            fill(filter, 0, fluid(Liquid.NEW_MAKE), 1_500);
            run(helper, filter, 300);
            check(helper, filter.tanks().get(1).amount() == 0, "what is left of them does not");
            filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL));
            run(helper, filter, 200);
            check(helper, held(filter, 1, fluid(Liquid.VODKA)) == 1_500 && filter.getItem(CharcoalFilterBlockEntity.CHARCOAL).isEmpty() && filter.high() == 0,
                    "but with one more, and then the bed is spent: " + filter.high());
        });
        ItemStack grist = new ItemStack(DrinkMachines.MALT_GRIST.get());
        var usual = DrinkRecipes.of(DrinkRecipes.MASHING, grist);
        var large = new DrinkRecipes.Mashing(usual.result(), usual.hopped(), 2_000, 2_000, 100, 50);
        DrinkGameTests.withEntry(BuiltInRegistries.ITEM, DrinkRecipes.MASHING, grist.getItem(), large, () -> {
            BrewKettleBlockEntity kettle = place(helper, at, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
            fill(kettle, 0, Fluids.WATER, 2_000);
            kettle.setItem(BrewKettleBlockEntity.GRAIN, grist.copyWithCount(2));
            kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get()));
            run(helper, kettle, 300);
            check(helper, kettle.tanks().get(1).amount() == 0 && key(kettle.said()).equals("nookcask.brew_kettle.no_hops"),
                    "a handful of hops seasons no two buckets: " + kettle.tanks().get(1).amount() + ", " + key(kettle.said()));
            kettle.setItem(BrewKettleBlockEntity.HOPS, new ItemStack(DrinkCrops.HOPS.get(), 3));
            run(helper, kettle, 150);
            check(helper, held(kettle, 1, fluid(Liquid.HOPPED_WORT)) == 2_000 && kettle.getItem(BrewKettleBlockEntity.HOPS).getCount() == 1, "two do: "
                    + kettle.getItem(BrewKettleBlockEntity.HOPS));
        });
        check(helper, DrinkRecipes.of(DrinkRecipes.MASHING, grist) == usual, "and the usual numbers are back");
        helper.succeed();
    }

    private static void byHand(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        BlockPos abs = helper.absolutePos(at);
        // a bucket of must poured in by hand, clicked on the upper half
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkLiquids.of(Liquid.RED_MUST).bucket().get()));
        use(helper, player, abs.above());
        check(helper, held(tank, 0, fluid(Liquid.RED_MUST)) == 1_000 && player.getMainHandItem().is(Items.BUCKET),
                "the bucket poured in, the empty bucket in hand");
        // a bucket of water does not go in
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        use(helper, player, abs);
        check(helper, player.getMainHandItem().is(Items.WATER_BUCKET), "water is refused, the bucket kept");
        // what was made is drawn first; with nothing made, what was given comes back
        fill(tank, 1, fluid(Liquid.RED_WINE), 1_000);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        use(helper, player, abs);
        check(helper, player.getMainHandItem().is(DrinkLiquids.of(Liquid.RED_WINE).bucket().get()), "an empty bucket draws the wine");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        use(helper, player, abs);
        check(helper, player.getMainHandItem().is(Items.GLASS_BOTTLE),
                "with nothing made, a bottle does not draw must (it has no bottle)");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        use(helper, player, abs);
        check(helper, player.getMainHandItem().is(DrinkLiquids.of(Liquid.RED_MUST).bucket().get()) && tank.tanks().get(0).amount() == 0,
                "the must taken back with a bucket");
        // pipes reach the tank at both halves
        ResourceHandler<FluidResource> top = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, abs.above(), Direction.UP);
        ResourceHandler<FluidResource> foot = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, abs, Direction.NORTH);
        check(helper, top != null && foot != null, "a fluid handler at the top and the foot");
        check(helper, dev.nookworks.experience.Move.insert(top, FluidResource.of(fluid(Liquid.GRAPE_JUICE)), 500) == 500,
                "juice piped in at the top");
        fill(tank, 1, fluid(Liquid.WHITE_WINE), 500);
        check(helper, dev.nookworks.experience.Move.extract(foot, FluidResource.of(fluid(Liquid.WHITE_WINE)), 500) == 500
                && dev.nookworks.experience.Move.extract(foot, FluidResource.of(fluid(Liquid.GRAPE_JUICE)), 250) == 0,
                "the wine drawn at the foot; the juice it was given is not let out to a pipe");
        helper.succeed();
    }

    /**
     * A glass bottle at a tank of must is told that must has no bottle - not that there is too little of it, which was
     * said whatever the amount; a bottle at too little wine (beside the must) is still told there is too little.
     */
    private static void noBottle(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        BlockPos abs = helper.absolutePos(at);
        player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        fill(tank, 0, fluid(Liquid.RED_MUST), 1_000);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        use(helper, player, abs);
        check(helper, player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getMainHandItem().getCount() == 1
                && held(tank, 0, fluid(Liquid.RED_MUST)) == 1_000, "the bottle stays empty, the must in the tank");
        check(helper, said.size() == 1 && said.getFirst().getContents() instanceof TranslatableContents line
                && line.getKey().equals("nookcask.machine.no_bottle") && line.getArgs().length == 1
                && line.getArgs()[0] instanceof Component liquid && liquid.getContents() instanceof TranslatableContents name
                && name.getKey().equals("block.nookcask.red_must"), "it says red must cannot be bottled: " + said);
        said.clear();
        fill(tank, 1, fluid(Liquid.RED_WINE), 100);
        use(helper, player, abs);
        check(helper, said.size() == 1 && said.getFirst().getContents() instanceof TranslatableContents line
                && line.getKey().equals("nookcask.machine.too_little_for") && line.getArgs()[0].equals(Decimals.grouped(100)) && line.getArgs()[1].equals(Decimals.grouped(250)), "with a little wine made, it is too little: " + said);
        // wort beside the water it is made with, which does go into a bottle: the wort is why, not "0 of 250 mB" (2026-12-22)
        BlockPos beside = new BlockPos(5, 1, 3);
        BrewKettleBlockEntity kettle = place(helper, beside, DrinkMachines.BREW_KETTLE.get(), BrewKettleBlockEntity.class);
        fill(kettle, 0, Fluids.WATER, 1_000);
        for (int wort : new int[] {1_000, 500}) { // half a bucket of it: nor is a bucket the answer (a newcomer went from one to the other, 2026-12-25)
            fill(kettle, 1, fluid(Liquid.WORT), wort);
            said.clear();
            use(helper, player, helper.absolutePos(beside));
            check(helper, player.getMainHandItem().is(Items.GLASS_BOTTLE) && held(kettle, 0, Fluids.WATER) == 1_000 && said.size() == 1
                    && said.getFirst().getContents() instanceof TranslatableContents line
                    && line.getKey().equals(wort == 1_000 ? "nookcask.machine.no_bottle" : "nookcask.machine.no_bottle_nor_bucket"),
                    "a kettle of " + wort + " mB of wort says that wort goes in no bottle: " + said);
        }
        helper.succeed();
    }

    /**
     * Every drink machine is in Nookworks' #nookworks:wrench_pickup, as its own and Nook Technology's machines are: the
     * Wrench's Recover mode takes it up into a survival player's inventory once, with what it holds.
     * <p>
     * The two tall ones (the Fermentation Tank, the Pot Still) come up whole by either half: broken at the top,
     * {@link TallMachineBlock} once dropped the machine below only for the right tool in hand, which the Wrench is not,
     * so one taken up by its top was lost whole, liquid and all.
     */
    private static void wrench(GameTestHelper helper) {
        List<String> machines = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (id.getNamespace().equals(NookCask.MODID) && block instanceof DrinkMachineBlock) {
                machines.add(id.getPath());
                if (!block.defaultBlockState().is(WrenchRecovery.PICKUP)) {
                    missing.add(id.getPath());
                }
            }
        }
        check(helper, machines.size() >= 13, "the drink machines are found: " + machines);
        check(helper, missing.isEmpty(), "not in #nookworks:wrench_pickup: " + missing);

        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 0.5)));
        OakCaskBlockEntity cask = place(helper, new BlockPos(1, 1, 3), DrinkMachines.OAK_CASK.get(), OakCaskBlockEntity.class);
        fill(cask, 0, fluid(Liquid.NEW_MAKE), 500);
        takeUp(helper, player, new BlockPos(1, 1, 3), DrinkMachines.OAK_CASK.get());
        BottlerBlockEntity bottler = place(helper, new BlockPos(3, 1, 1), DrinkBottling.BOTTLER.get(), BottlerBlockEntity.class);
        fill(bottler, 0, fluid(Liquid.BEER), 500);
        takeUp(helper, player, new BlockPos(3, 1, 1), DrinkBottling.BOTTLER.get());

        Block tall = DrinkMachines.FERMENTATION_TANK.get();
        FermentationTankBlockEntity foot = place(helper, new BlockPos(3, 1, 3), tall, FermentationTankBlockEntity.class);
        fill(foot, 1, fluid(Liquid.RED_WINE), 750);
        FermentationTankBlockEntity top = place(helper, new BlockPos(5, 1, 3), tall, FermentationTankBlockEntity.class);
        fill(top, 1, fluid(Liquid.RED_WINE), 750);
        takeUp(helper, player, new BlockPos(3, 1, 3), tall);
        takeUp(helper, player, new BlockPos(5, 2, 3), tall);
        helper.succeed();
    }

    private static ItemStack recoverWrench() {
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        WrenchItem.setMode(wrench, WrenchMode.RECOVER);
        return wrench;
    }

    /**
     * The Wrench in Recover mode used on {@code at}, as a player's click: the machine all gone, and one of it in the
     * inventory keeping its liquid.
     */
    private static void takeUp(GameTestHelper helper, ServerPlayer player, BlockPos at, Block machine) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(at);
        BlockPos base = helper.absolutePos(new BlockPos(at.getX(), 1, at.getZ()));
        String name = BuiltInRegistries.BLOCK.getKey(machine).getPath() + (at.getY() > 1 ? " by its top" : "");
        player.getInventory().clearContent();
        ItemStack wrench = recoverWrench();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
        InteractionResult result = player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, hit);
        check(helper, result.consumesAction(), name + ": the Wrench takes it up, " + result);
        check(helper, level.getBlockState(base).isAir() && level.getBlockState(base.above()).isAir(), name + ": nothing of it left standing");
        int count = 0;
        boolean keeps = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(machine.asItem())) {
                count += stack.getCount();
                keeps = stack.get(ModDataComponents.HELD_FLUIDS.get()) != null;
            }
        }
        check(helper, count == 1 && keeps, name + ": once into the inventory (" + count + "), keeping its liquid: " + keeps);
        check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(3)).isEmpty(), name + ": nothing dropped");
    }

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos abs) {
        BlockState state = helper.getLevel().getBlockState(abs);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(helper, helper.getLevel().getBlockState(abs).getBlock() == state.getBlock(), "the machine still stands");
    }

    private static void tallBreak(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        BlockPos at = new BlockPos(3, 1, 3);
        FermentationTankBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), FermentationTankBlockEntity.class);
        fill(tank, 1, fluid(Liquid.RED_WINE), 750);
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.destroyBlock(abs.above());
        check(helper, helper.getLevel().getBlockState(abs).isAir() && helper.getLevel().getBlockState(abs.above()).isAir(),
                "broken at the top, the whole tank goes");
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(abs).inflate(2),
                e -> e.getItem().is(DrinkMachines.FERMENTATION_TANK_ITEM.get()));
        check(helper, drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "it drops once: " + drops.size());
        check(helper, drops.get(0).getItem().get(dev.nookworks.registry.ModDataComponents.HELD_FLUIDS.get()) != null,
                "keeping its wine in it");
        helper.succeed();
    }
}
