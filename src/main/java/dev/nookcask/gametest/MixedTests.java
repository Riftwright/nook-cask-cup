package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Our bottles and cups among Nookworks' small things on one block (its 1.16.0): set down, poured, drunk and taken as on their own. */
final class MixedTests {
    private static final BlockPos TABLE = new BlockPos(3, 1, 3);
    private static final BlockPos AT = TABLE.above();

    private MixedTests() {}

    static void register() {
        test("mixed_a_bottle_stands_beside_a_candle_and_comes_back_whole", MixedTests::bottleAndCandle);
        test("mixed_a_bottle_pours_into_the_glass_aimed_at", MixedTests::poured);
        test("mixed_a_teapot_pours_into_cups_among_other_things", MixedTests::teapot);
        test("mixed_a_drink_is_taken_up_into_the_hand", MixedTests::takenUp);
        test("mixed_no_more_than_three_bottles_of_ours", MixedTests::three);
    }

    /** Two glasses left in it, among a candle and a mug; broken they all drop; the others gone, its own block has it as it was. */
    private static void bottleAndCandle(GameTestHelper helper) {
        ServerPlayer player = player(helper, new ArrayList<>());
        for (boolean candleFirst : new boolean[] {true, false}) {
            table(helper);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3)).forEach(ItemEntity::discard); // the round before's
            ItemStack wine = new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get());
            wine.set(DrinkBottling.SERVINGS.get(), 2);
            if (candleFirst) {
                use(helper, player, TABLE, top(helper), new ItemStack(Items.CANDLE), false);
                use(helper, player, AT, over(helper, 8, 8), wine, true);
            } else {
                use(helper, player, TABLE, top(helper), wine, true);
                check(helper, state(helper).getBlock() instanceof StandingBottlesBlock, "alone it has its own block: " + state(helper));
                use(helper, player, AT, over(helper, 8, 8), new ItemStack(Items.CANDLE), false);
            }
            check(helper, player.getMainHandItem().isEmpty(), "it left the hand: " + player.getMainHandItem());
            SmallThingsBlockEntity set = set(helper);
            check(helper, set.count() == 2 && count(set, Items.CANDLE) == 1 && servings(set) == 2, "both on one block, the bottle as it was: " + set.things());
            use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.BEER_MUG_ITEM.get()), false);
            check(helper, set(helper).count() == 3, "and a mug");
            // the candle and the mug taken away again
            take(helper, player, Items.CANDLE);
            take(helper, player, DrinkVessels.BEER_MUG_ITEM.get());
            check(helper, state(helper).getBlock() instanceof StandingBottlesBlock
                    && helper.getLevel().getBlockEntity(helper.absolutePos(AT)) instanceof StandingBottlesBlockEntity left && left.count() == 1
                    && DrinkBottling.BOTTLED_RED_WINE.get().left(left.bottle(0)) == 2, "alone again, in its own block, two glasses left");
        }
        List<ItemEntity> lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3));
        check(helper, lying.isEmpty(), "nothing dropped on the way: " + lying);
        // broken, everything drops, once
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(Items.CANDLE), false);
        helper.getLevel().destroyBlock(helper.absolutePos(AT), true);
        lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3));
        check(helper, lying.size() == 2 && lying.stream().allMatch(e -> e.getItem().getCount() == 1), "a bottle and a candle on the floor: " + lying);
        lying.forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static void poured(GameTestHelper helper) {
        ServerPlayer player = player(helper, new ArrayList<>());
        table(helper);
        use(helper, player, TABLE, top(helper), new ItemStack(Items.CANDLE), false);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.WHISKY_GLASS_ITEM.get()), false);
        ItemStack bottle = new ItemStack(DrinkBottling.BOTTLED_WHISKY.get());
        use(helper, player, AT, aim(helper, Items.CANDLE), bottle, false);
        check(helper, glasses(player) == 3 && liquid(helper, DrinkVessels.WHISKY_GLASS_ITEM.get()) == null, "aimed at the candle it pours nothing");
        use(helper, player, AT, aim(helper, DrinkVessels.WHISKY_GLASS_ITEM.get()), player.getMainHandItem(), false);
        check(helper, glasses(player) == 2 && liquid(helper, DrinkVessels.WHISKY_GLASS_ITEM.get()) == fluid(Liquid.WHISKY), "aimed at the glass, a glass of it");
        use(helper, player, AT, aim(helper, DrinkVessels.WHISKY_GLASS_ITEM.get()), player.getMainHandItem(), false);
        check(helper, glasses(player) == 2, "the glass full, nothing more is poured");
        use(helper, player, AT, aim(helper, DrinkVessels.WHISKY_GLASS_ITEM.get()), player.getMainHandItem(), true);
        check(helper, set(helper).count() == 3 && player.getMainHandItem().isEmpty(), "sneaking, the bottle is set down beside them");
        helper.succeed();
    }

    private static void teapot(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = player(helper, said);
        table(helper);
        use(helper, player, TABLE, top(helper), new ItemStack(Items.CANDLE), false);
        ItemStack teapot = new ItemStack(DrinkBar.TEAPOT.get());
        teapot.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(new FluidStack(fluid(Liquid.BLACK_TEA), 1_000)));
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkBottling.BOTTLED_BEER.get()), true);
        use(helper, player, AT, over(helper, 8, 8), teapot, false); // a candle and a bottle: no cup, and nothing falls over
        check(helper, tea(player) == 1_000, "no cup there, nothing poured");
        ItemStack held = player.getMainHandItem();
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), false);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()), false);
        check(helper, set(helper).count() == 4, "four on one block: " + set(helper).things());
        for (Item cup : List.of(DrinkVessels.COFFEE_CUP_ITEM.get(), DrinkVessels.TEA_CUP_ITEM.get())) {
            use(helper, player, AT, aim(helper, cup), held, false);
            held = player.getMainHandItem();
            check(helper, liquid(helper, cup) == fluid(Liquid.BLACK_TEA), "the cup aimed at first: " + cup);
        }
        check(helper, tea(player) == 500, "two cups gone: " + tea(player));
        said.clear();
        use(helper, player, AT, aim(helper, Items.CANDLE), held, false);
        check(helper, tea(player) == 500 && said.size() == 1, "both full: it says so, and pours nothing: " + said);
        helper.succeed();
    }

    /** A full mug among other things goes into the empty hand, as from a table of its own; an empty one is Nookworks' to answer. */
    private static void takenUp(GameTestHelper helper) {
        ServerPlayer player = player(helper, new ArrayList<>());
        table(helper);
        use(helper, player, TABLE, top(helper), new ItemStack(Items.CANDLE), false);
        use(helper, player, AT, over(helper, 8, 8), HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG_ITEM.get()), fluid(Liquid.BEER)), true);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), false);
        check(helper, set(helper).count() == 3 && liquid(helper, DrinkVessels.BEER_MUG_ITEM.get()) == fluid(Liquid.BEER), "a full mug, a cup and a candle: "
                + set(helper).things());
        use(helper, player, AT, aim(helper, DrinkVessels.BEER_MUG_ITEM.get()), ItemStack.EMPTY, false);
        check(helper, player.getMainHandItem().is(DrinkVessels.BEER_MUG_ITEM.get()) && HandDrinks.in(player.getMainHandItem()) == fluid(Liquid.BEER)
                && set(helper).count() == 2, "in the hand, the beer in it: " + player.getMainHandItem());
        ItemStack drunk = ItemStack.EMPTY;
        player.setItemInHand(InteractionHand.MAIN_HAND, drunk);
        use(helper, player, AT, aim(helper, DrinkVessels.TEA_CUP_ITEM.get()), ItemStack.EMPTY, false);
        check(helper, set(helper).count() == 2, "the empty cup stays, not sneaking");
        helper.succeed();
    }

    private static void three(GameTestHelper helper) {
        ServerPlayer player = player(helper, new ArrayList<>());
        table(helper);
        for (int i = 0; i < 4; i++) {
            use(helper, player, i == 0 ? TABLE : AT, i == 0 ? top(helper) : over(helper, 8, 8), new ItemStack(DrinkBottling.BOTTLED_BEER.get()), true);
        }
        check(helper, state(helper).getBlock() instanceof StandingBottlesBlock && state(helper).getValue(StandingBottlesBlock.COUNT) == 3
                && player.getMainHandItem().is(DrinkBottling.BOTTLED_BEER.get()), "three on their own block, the fourth in the hand: " + state(helper));
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(Items.CANDLE), false);
        check(helper, set(helper).count() == 4, "a candle fits beside three");
        take(helper, player, Items.CANDLE);
        check(helper, state(helper).getBlock() instanceof StandingBottlesBlock && state(helper).getValue(StandingBottlesBlock.COUNT) == 3, "and gone, the three stand as they did");
        helper.succeed();
    }

    // ---- helpers ----

    private static ServerPlayer player(GameTestHelper helper, List<Component> said) {
        return DrinkGameTests.survivalPlayer(helper, said);
    }

    private static void table(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
    }

    private static net.minecraft.world.level.block.state.BlockState state(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(AT));
    }

    private static SmallThingsBlockEntity set(GameTestHelper helper) {
        check(helper, state(helper).is(ModBlocks.SMALL_THINGS.get()), "a mixed set stands there: " + state(helper));
        return (SmallThingsBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(AT));
    }

    private static int count(SmallThingsBlockEntity set, Item item) {
        return (int) set.things().stream().filter(thing -> thing.is(item)).count();
    }

    private static int servings(SmallThingsBlockEntity set) {
        return set.things().stream().filter(thing -> thing.getItem() instanceof BottledDrinkItem).mapToInt(thing -> ((BottledDrinkItem) thing.getItem()).left(thing)).sum();
    }

    private static int glasses(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        return held.getItem() instanceof BottledDrinkItem bottle ? bottle.left(held) : 0;
    }

    private static int tea(ServerPlayer player) {
        return player.getMainHandItem().getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY).copy().getAmount();
    }

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }

    private static Fluid liquid(GameTestHelper helper, Item vessel) {
        return TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(AT), place(helper, vessel));
    }

    private static int place(GameTestHelper helper, Item item) {
        List<ItemStack> things = set(helper).things();
        for (int i = 0; i < things.size(); i++) {
            if (things.get(i).is(item)) {
                return i;
            }
        }
        check(helper, false, "no " + item + " among " + things);
        return -1;
    }

    /** The top of the table's block. */
    static Vec3 top(GameTestHelper helper) {
        return Vec3.atBottomCenterOf(helper.absolutePos(AT));
    }

    /** Over the things on it, {@code x} and {@code z} pixels in. */
    static Vec3 over(GameTestHelper helper, double x, double z) {
        return Vec3.atLowerCornerOf(helper.absolutePos(AT)).add(x / 16, 0.1, z / 16);
    }

    /** At the thing that is {@code item}, low down on it. */
    private static Vec3 aim(GameTestHelper helper, Item item) {
        double[] spot = set(helper).spots()[place(helper, item)];
        return over(helper, spot[0], spot[1]);
    }

    /** {@code item}'s place aimed at by a sneaking empty hand: it comes away. */
    private static void take(GameTestHelper helper, ServerPlayer player, Item item) {
        use(helper, player, AT, aim(helper, item), ItemStack.EMPTY, true);
        player.getInventory().clearContent();
    }

    static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, Vec3 where, ItemStack held, boolean sneaking) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 2.5, 180, 30);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, Direction.UP, abs, false));
        player.setShiftKeyDown(false);
    }
}
