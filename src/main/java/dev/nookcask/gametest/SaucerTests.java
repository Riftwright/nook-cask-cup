package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;
import static dev.nookcask.gametest.MixedTests.over;
import static dev.nookcask.gametest.MixedTests.top;
import static dev.nookcask.gametest.MixedTests.use;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.SaucerBlock;
import dev.nookcask.drink.SetDownWords;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.CutFlowers;
import dev.nookworks.decor.SmallThingsBlock;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.VaseHolder;
import dev.nookworks.decor.Vases;
import dev.nookworks.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A cup and its saucer ({@link dev.nookcask.drink.Saucers}; the user, 2026-12-26: 「飲むときはカップだけ持つ　ソーサーはテーブルの上に残る」): what stays
 * on the table and where, what the hand has, and the way back.
 */
final class SaucerTests {
    private static final BlockPos TABLE = new BlockPos(3, 1, 3);
    private static final BlockPos AT = TABLE.above();

    private SaucerTests() {}

    static void register() {
        test("saucer_stays_where_it_was_as_its_cup_is_taken", SaucerTests::stays);
        test("saucer_among_other_things_stays_with_them", SaucerTests::amongOthers);
        test("saucer_comes_along_with_a_cup_taken_up_sneaking", SaucerTests::comesAlong);
        test("saucer_goes_under_a_cup_that_has_none", SaucerTests::under);
        test("saucer_the_nearest_free_one_takes_the_cup", SaucerTests::nearest);
        test("saucers_stand_alone_and_are_taken_up_one_by_one", SaucerTests::alone);
        test("saucer_and_cup_are_put_together_in_the_grid", SaucerTests::grid);
        test("saucer_refused_or_in_adventure_nothing_is_lost", SaucerTests::refused);
        test("saucer_a_held_button_does_one_thing", SaucerTests::heldButton);
        test("saucer_a_full_cup_clicked_on_it_is_told_to_sneak", SaucerTests::told);
        test("saucer_nothing_is_lost_or_made_in_a_thousand_clicks", 400, SaucerTests::thousand);
        test("saucer_the_cup_looks_the_same_with_and_without", SaucerTests::looks);
    }

    /** Each cup out of one to four, whichever way they face: the hand has the cup, and all else is as and where it was; and back. */
    private static void stays(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (boolean tea : new boolean[] {true, false}) {
            TablewareBlock whole = tea ? DrinkVessels.TEA_CUP.get() : DrinkVessels.COFFEE_CUP.get();
            Item cup = tea ? DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get() : DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get();
            Fluid drink = fluid(tea ? Liquid.BLACK_TEA : Liquid.COFFEE);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (int count = 1; count <= 4; count++) {
                    for (int place = 0; place < count; place++) {
                        String what = whole + " " + place + " of " + count + ", " + facing;
                        table(helper);
                        helper.setBlock(AT, whole.defaultBlockState().setValue(TablewareBlock.FACING, facing).setValue(TablewareBlock.COUNT, count));
                        double[][] stood = TablewareBlock.spots(state(helper));
                        TablewareBlock.fill(helper.getLevel(), abs(helper), place, drink);
                        int vase = count == 1 ? -1 : (place + 1) % count;
                        if (vase >= 0) {
                            TablewareBlock.fill(helper.getLevel(), abs(helper), vase, Fluids.WATER);
                            ((VaseHolder) helper.getLevel().getBlockEntity(abs(helper))).putFlower(vase, CutFlowers.of(Items.POPPY), 30);
                        }
                        BlockState was = state(helper);

                        use(helper, player, AT, over(helper, stood[place][0], stood[place][1]), ItemStack.EMPTY, false);
                        ItemStack held = player.getMainHandItem();
                        check(helper, held.is(cup) && held.getCount() == 1 && HandDrinks.in(held) == drink, what + ": the cup alone in the hand, full: " + held);
                        if (count == 1) {
                            check(helper, state(helper).equals(DrinkVessels.SAUCER.get().defaultBlockState().setValue(SaucerBlock.FACING, facing)),
                                    what + ": its saucer on the table: " + state(helper));
                        } else {
                            SmallThingsBlockEntity set = set(helper);
                            check(helper, set.count() == count && state(helper).getValue(SmallThingsBlock.FACING) == facing, what + ": as many as before: " + set.things());
                            for (int i = 0; i < count; i++) {
                                check(helper, set.thing(i).is(i == place ? DrinkVessels.SAUCER_ITEM.get() : whole.asItem()), what + ": at " + i + ": " + set.thing(i));
                            }
                            check(helper, Arrays.deepEquals(set.spots(), stood), what + ": none has moved: " + Arrays.deepToString(set.spots()) + ", stood at "
                                    + Arrays.deepToString(stood));
                            check(helper, set.liquid(vase) == Fluids.WATER && set.flower(vase).is(CutFlowers.of(Items.POPPY).getItem()) && set.turn(vase) == 30,
                                    what + ": the flower beside it as it stood: " + set.flower(vase));
                        }

                        ItemStack drunk = HandDrinks.emptied(held);
                        use(helper, player, AT, over(helper, stood[place][0], stood[place][1]), held, false);
                        check(helper, HandDrinks.in(player.getMainHandItem()) == drink, what + ": full and not sneaking it stays in the hand, to be drunk");
                        use(helper, player, AT, over(helper, stood[place][0], stood[place][1]), drunk, false);
                        check(helper, player.getMainHandItem().isEmpty() && state(helper).equals(was.setValue(TablewareBlock.DRINK.get(place), TablewareBlock.Drink.EMPTY)),
                                what + ": drunk and put back: " + state(helper));
                        TablewareBlock.fill(helper.getLevel(), abs(helper), place, drink);
                        use(helper, player, AT, over(helper, stood[place][0], stood[place][1]), ItemStack.EMPTY, false);
                        use(helper, player, TABLE, over(helper, stood[place][0], stood[place][1]).subtract(0, 0.1, 0), player.getMainHandItem(), true);
                        check(helper, player.getMainHandItem().isEmpty() && state(helper).equals(was) && TablewareBlock.liquid(helper.getLevel(), abs(helper), place) == drink,
                                what + ": full, put back sneaking from the table's top: " + state(helper));
                        check(helper, vase < 0 || helper.getLevel().getBlockEntity(abs(helper)) instanceof VaseHolder vessels && !vessels.flower(vase).isEmpty()
                                && vessels.turn(vase) == 30, what + ": and the flower still there");
                        check(helper, dropped(helper).isEmpty(), what + ": nothing fell on the floor: " + dropped(helper));
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Beside a lit candle, a wine glass and a bottle: the saucer where the cup was, the rest untouched, the cup back again, and back in blocks of their own. */
    private static void amongOthers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        use(helper, player, TABLE, top(helper), HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), fluid(Liquid.BLACK_TEA)), true);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(Items.CANDLE), false);
        use(helper, player, AT, over(helper, 8, 8), HandDrinks.filled(new ItemStack(ModBlocks.WINE_GLASS.get()), fluid(Liquid.RED_WINE)), true);
        helper.getLevel().setBlockAndUpdate(abs(helper), state(helper).setValue(SmallThingsBlock.LIT, true));
        SmallThingsBlockEntity set = set(helper);
        double[][] stood = set.spots();
        List<ItemStack> were = set.things();
        check(helper, set.count() == 3, "a cup, a candle and a glass: " + were);
        use(helper, player, AT, over(helper, stood[0][0], stood[0][1]), ItemStack.EMPTY, false);
        ItemStack cup = player.getMainHandItem();
        set = set(helper);
        check(helper, cup.is(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()) && HandDrinks.in(cup) == fluid(Liquid.BLACK_TEA), "the cup in the hand: " + cup);
        check(helper, set.thing(0).is(DrinkVessels.SAUCER_ITEM.get()) && ItemStack.matches(set.thing(1), were.get(1)) && ItemStack.matches(set.thing(2), were.get(2))
                && Arrays.deepEquals(set.spots(), stood) && state(helper).getValue(SmallThingsBlock.LIT), "the saucer in its place, the candle burning: " + set.things());
        use(helper, player, AT, over(helper, stood[0][0], stood[0][1]), cup, true);
        set = set(helper);
        check(helper, player.getMainHandItem().isEmpty() && ItemStack.matches(set.thing(0), were.get(0)) && set.count() == 3, "on it again: " + set.things());

        use(helper, player, AT, over(helper, stood[2][0], stood[2][1]), ItemStack.EMPTY, false); // a glass has no saucer: it comes away whole
        check(helper, player.getMainHandItem().is(ModBlocks.WINE_GLASS.get().asItem()) && set(helper).count() == 2, "the wine glass: " + player.getMainHandItem());
        use(helper, player, AT, over(helper, set(helper).spots()[1][0], set(helper).spots()[1][1]), ItemStack.EMPTY, true);
        check(helper, state(helper).is(DrinkVessels.TEA_CUP.get()), "the candle gone, the cup in a block of its own: " + state(helper));
        helper.succeed();
    }

    /** As it always was: a sneaking hand takes the whole. */
    private static void comesAlong(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        use(helper, player, TABLE, top(helper), HandDrinks.filled(new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()), fluid(Liquid.COFFEE)), true);
        use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, true);
        check(helper, state(helper).isAir() && player.getInventory().countItem(DrinkVessels.COFFEE_CUP_ITEM.get()) == 1
                && player.getInventory().countItem(DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get()) == 0, "cup, saucer and coffee: " + player.getInventory().getNonEquipmentItems());
        helper.succeed();
    }

    /** A saucer used on a cup standing without one, a flower in it; on a cup that has one it stands beside it. */
    private static void under(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        use(helper, player, TABLE, top(helper), new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), false);
        check(helper, state(helper).is(DrinkVessels.SAUCERLESS_TEA_CUP.get()), "a cup with no saucer stands on the table itself: " + state(helper));
        TablewareBlock.fill(helper.getLevel(), abs(helper), 0, Fluids.WATER);
        ((VaseHolder) helper.getLevel().getBlockEntity(abs(helper))).putFlower(0, CutFlowers.of(Items.POPPY), 0);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCER_ITEM.get(), 2), false);
        check(helper, state(helper).is(DrinkVessels.TEA_CUP.get()) && player.getMainHandItem().getCount() == 1
                && TablewareBlock.liquid(helper.getLevel(), abs(helper), 0) == Fluids.WATER
                && !((VaseHolder) helper.getLevel().getBlockEntity(abs(helper))).flower(0).isEmpty(), "one saucer under it, the flower still in its water: " + state(helper));
        use(helper, player, AT, over(helper, 8, 8), player.getMainHandItem(), false);
        check(helper, set(helper).count() == 2 && set(helper).thing(1).is(DrinkVessels.SAUCER_ITEM.get()), "the next one beside it: " + set(helper).things());
        helper.succeed();
    }

    /** Of two free saucers the one aimed at; and one cup to a saucer. */
    private static void nearest(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int aimed = 0; aimed < 3; aimed++) {
            table(helper);
            helper.setBlock(AT, DrinkVessels.SAUCER.get().defaultBlockState().setValue(SaucerBlock.COUNT, 3));
            double[][] spots = TablewareBlock.spots(DrinkVessels.TEA_CUP.get().defaultBlockState().setValue(TablewareBlock.COUNT, 3));
            ItemStack cups = new ItemStack(DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get(), 5);
            use(helper, player, AT, over(helper, spots[aimed][0], spots[aimed][1]), cups, false);
            check(helper, set(helper).thing(aimed).is(DrinkVessels.COFFEE_CUP_ITEM.get()) && set(helper).count() == 3, "on the one aimed at, " + aimed + ": " + set(helper).things());
            for (int i = 0; i < 2; i++) { // aimed at the cup there now: the others get theirs
                use(helper, player, AT, over(helper, spots[aimed][0], spots[aimed][1]), player.getMainHandItem(), false);
            }
            check(helper, state(helper).equals(DrinkVessels.COFFEE_CUP.get().defaultBlockState().setValue(TablewareBlock.COUNT, 3)) && player.getMainHandItem().getCount() == 2,
                    "each saucer its cup, all alike again: " + state(helper));
            use(helper, player, AT, over(helper, 8, 14), player.getMainHandItem(), false);
            check(helper, set(helper).count() == 4 && set(helper).thing(3).is(DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get()), "no saucer left: beside them: " + set(helper).things());
        }
        helper.succeed();
    }

    private static void alone(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        for (int n = 1; n <= 4; n++) {
            use(helper, player, n == 1 ? TABLE : AT, n == 1 ? top(helper) : over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCER_ITEM.get()), false);
            check(helper, state(helper).is(DrinkVessels.SAUCER.get()) && state(helper).getValue(SaucerBlock.COUNT) == n, n + " on the table: " + state(helper));
            var drops = Block.getDrops(state(helper), helper.getLevel(), abs(helper), null, null, ItemStack.EMPTY);
            check(helper, drops.size() == 1 && drops.getFirst().is(DrinkVessels.SAUCER_ITEM.get()) && drops.getFirst().getCount() == n, n + " drop from it: " + drops);
            var box = state(helper).getShape(helper.getLevel(), abs(helper)).bounds();
            check(helper, box.maxY == 0.5 / 16 && box.minX >= 0 && box.maxX <= 1, "flat, and on its block: " + box);
        }
        player.getInventory().clearContent();
        use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, false);
        check(helper, state(helper).getValue(SaucerBlock.COUNT) == 4, "a plain click is for a drink");
        for (int n = 3; n >= 0; n--) {
            use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, true);
            check(helper, player.getInventory().countItem(DrinkVessels.SAUCER_ITEM.get()) == 4 - n && player.getMainHandItem().isEmpty()
                    && (n == 0 ? state(helper).isAir() : state(helper).getValue(SaucerBlock.COUNT) == n), n + " left: " + state(helper));
        }
        use(helper, player, TABLE, top(helper), new ItemStack(DrinkVessels.SAUCER_ITEM.get()), false);
        helper.setBlock(TABLE, Blocks.AIR);
        check(helper, state(helper).isAir() && dropped(helper).stream().anyMatch(stack -> stack.is(DrinkVessels.SAUCER_ITEM.get())), "with its table gone it falls: " + dropped(helper));
        helper.succeed();
    }

    /** The cup keeps what is in it, and its name. */
    private static void grid(GameTestHelper helper) {
        for (var pair : Map.of(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get(), DrinkVessels.TEA_CUP_ITEM.get(), DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get(),
                DrinkVessels.COFFEE_CUP_ITEM.get()).entrySet()) {
            ItemStack cup = HandDrinks.filled(new ItemStack(pair.getKey()), fluid(Liquid.HOT_COCOA));
            cup.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(DrinkVessels.SAUCER_ITEM.get()), cup));
            ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input))
                    .orElse(ItemStack.EMPTY);
            check(helper, made.is(pair.getValue()) && HandDrinks.in(made) == fluid(Liquid.HOT_COCOA) && made.getHoverName().getString().equals("mine"), pair.getKey() + " on a saucer: " + made);
        }
        helper.succeed();
    }

    /** Refused by a claim, or with a hand that may not build: the cup is in the hand and the saucer on the table. */
    private static void refused(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        helper.setBlock(AT, DrinkVessels.SAUCER.get().defaultBlockState());
        int[] refused = {0};
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
                refused[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        DrinkGameTests.afterTest(helper, () -> NeoForge.EVENT_BUS.unregister(claim));
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), false);
        check(helper, refused[0] == 1 && state(helper).is(DrinkVessels.SAUCER.get()) && player.getMainHandItem().getCount() == 1,
                "refused " + refused[0] + " times: " + state(helper) + ", " + player.getMainHandItem());
        NeoForge.EVENT_BUS.unregister(claim);
        player.setGameMode(GameType.ADVENTURE);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), false);
        check(helper, state(helper).is(DrinkVessels.SAUCER.get()) && player.getMainHandItem().getCount() == 1, "in adventure it stays in the hand: " + state(helper));
        use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, true);
        check(helper, state(helper).is(DrinkVessels.SAUCER.get()), "and the saucer on the table");
        player.setGameMode(GameType.CREATIVE);
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), false);
        check(helper, state(helper).is(DrinkVessels.TEA_CUP.get()) && player.getMainHandItem().getCount() == 1, "in creative it is on it, and still in the hand: " + state(helper));
        helper.succeed();
    }

    /** The press that puts the empty cup on its saucer, held on: it neither takes it up again nor the saucer. */
    private static void heldButton(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        table(helper);
        helper.setBlock(AT, DrinkVessels.SAUCER.get().defaultBlockState());
        use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), false);
        check(helper, state(helper).is(DrinkVessels.TEA_CUP.get()), "put back: " + state(helper));
        helper.runAfterDelay(4, () -> {
            use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, true);
            check(helper, state(helper).is(DrinkVessels.TEA_CUP.get()), "the same press: " + state(helper));
            helper.setBlock(AT, DrinkVessels.SAUCER.get().defaultBlockState());
            use(helper, player, AT, over(helper, 8, 8), new ItemStack(DrinkVessels.SAUCER_ITEM.get()), false);
            check(helper, state(helper).getValue(SaucerBlock.COUNT) == 2, "a second saucer: " + state(helper));
            helper.runAfterDelay(4, () -> {
                use(helper, player, AT, over(helper, 8, 8), ItemStack.EMPTY, true);
                check(helper, state(helper).getValue(SaucerBlock.COUNT) == 2, "the same press again: " + state(helper));
                helper.succeed();
            });
        });
    }

    private static void told(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        table(helper);
        helper.setBlock(AT, DrinkVessels.SAUCER.get().defaultBlockState());
        ItemStack full = HandDrinks.filled(new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), fluid(Liquid.BLACK_TEA));
        for (BlockPos clicked : List.of(AT, TABLE)) {
            said.clear();
            SetDownWords.clicked(player, helper.absolutePos(clicked), Direction.UP, full);
            check(helper, said.size() == 1, "how it is put back: " + said);
        }
        helper.setBlock(AT, DrinkVessels.TEA_CUP.get().defaultBlockState());
        said.clear();
        SetDownWords.clicked(player, helper.absolutePos(AT), Direction.UP, full);
        check(helper, said.isEmpty(), "on a cup there is nothing to put it on: " + said);
        helper.succeed();
    }

    /** Clicks at random, sneaking or not, with cups, saucers, a glass, candles and a flower: as many of each are about as there were, full ones too. */
    private static void thousand(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        RandomSource random = RandomSource.create(26);
        table(helper);
        List<ItemStack> given = List.of(HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), fluid(Liquid.BLACK_TEA)),
                HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), fluid(Liquid.HOT_COCOA)), new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()),
                HandDrinks.filled(new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()), fluid(Liquid.COFFEE)), new ItemStack(DrinkVessels.SAUCER_ITEM.get(), 2),
                new ItemStack(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()), HandDrinks.filled(new ItemStack(ModBlocks.WINE_GLASS.get()), fluid(Liquid.RED_WINE)),
                new ItemStack(Items.CANDLE, 2), CutFlowers.of(Items.POPPY));
        player.getInventory().clearContent();
        given.forEach(stack -> player.getInventory().add(stack.copy()));
        int[] were = counted(helper, player);
        int[] seen = new int[5];
        int[] left = {1_000};
        helper.onEachTick(() -> {
            for (int i = 0; i < 25 && left[0] > 0; i++, left[0]--) {
                int slot = random.nextInt(random.nextBoolean() ? 9 : 36);
                player.getInventory().setSelectedSlot(0);
                ItemStack out = player.getInventory().getItem(slot);
                ItemStack in = player.getInventory().getItem(0);
                player.getInventory().setItem(slot, in);
                boolean onTable = random.nextInt(4) == 0;
                boolean sneaking = random.nextInt(3) == 0;
                Vec3 where = onTable ? over(helper, random.nextInt(17), random.nextInt(17)).subtract(0, 0.1, 0) : over(helper, random.nextInt(17), random.nextInt(17));
                BlockState before = state(helper);
                if (!onTable && before.isAir()) {
                    where = where.subtract(0, 0.1, 0);
                }
                use(helper, player, onTable || before.isAir() ? TABLE : AT, where, out, sneaking);
                player.stopUsingItem();
                items(helper).forEach(item -> {
                    player.getInventory().add(item.getItem().copy());
                    item.discard();
                });
                int[] are = counted(helper, player);
                check(helper, Arrays.equals(were, are), (1_000 - left[0]) + ": " + (sneaking ? "sneaking, " : "") + out + " on " + before + " made it " + state(helper)
                        + ": cups, saucers, glasses, candles, flowers and drinks were " + Arrays.toString(were) + ", are " + Arrays.toString(are));
                BlockState now = state(helper);
                seen[now.isAir() ? 0 : now.is(DrinkVessels.SAUCER.get()) ? 1 : now.is(DrinkVessels.TEA_CUP.get()) ? 2 : now.is(DrinkVessels.SAUCERLESS_TEA_CUP.get()) ? 3 : 4]++;
            }
            if (left[0] == 0) {
                check(helper, Arrays.stream(seen).allMatch(n -> n > 0), "nothing, saucers, cups with them, cups without and all mixed have stood there: " + Arrays.toString(seen));
                helper.succeed();
            }
        });
    }

    /** Cups, saucers, wine glasses, candles, flowers and drinks, wherever they are. */
    private static int[] counted(GameTestHelper helper, ServerPlayer player) {
        List<ItemStack> all = new ArrayList<>();
        player.getInventory().forEach(all::add);
        for (BlockPos pos : BlockPos.betweenClosed(abs(helper).offset(-2, -1, -2), abs(helper).offset(2, 2, 2))) {
            BlockState there = helper.getLevel().getBlockState(pos);
            if (there.getBlock() instanceof SaucerBlock) {
                all.add(new ItemStack(there.getBlock(), there.getValue(SaucerBlock.COUNT)));
            } else if (there.is(Blocks.CANDLE)) {
                all.add(new ItemStack(Items.CANDLE, there.getValue(net.minecraft.world.level.block.CandleBlock.CANDLES)));
            } else if (helper.getLevel().getBlockEntity(pos) instanceof SmallThingsBlockEntity set) {
                all.addAll(set.things());
                for (int place = 0; place < set.count(); place++) {
                    all.add(set.flower(place));
                }
            } else if (there.getBlock() instanceof TablewareBlock) {
                for (int place = 0; place < there.getValue(TablewareBlock.COUNT); place++) {
                    Fluid drink = TablewareBlock.liquid(helper.getLevel(), pos, place);
                    all.add(drink == null ? new ItemStack(there.getBlock()) : HandDrinks.filled(new ItemStack(there.getBlock()), drink));
                    all.add(((VaseHolder) helper.getLevel().getBlockEntity(pos)).flower(place));
                }
            }
        }
        int[] n = new int[6];
        for (ItemStack stack : all) {
            boolean whole = stack.is(DrinkVessels.TEA_CUP_ITEM.get()) || stack.is(DrinkVessels.COFFEE_CUP_ITEM.get());
            n[0] += whole || stack.is(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()) || stack.is(DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get()) ? stack.getCount() : 0;
            n[1] += whole || stack.is(DrinkVessels.SAUCER_ITEM.get()) ? stack.getCount() : 0;
            n[2] += stack.is(ModBlocks.WINE_GLASS.get().asItem()) ? stack.getCount() : 0;
            n[3] += stack.is(Items.CANDLE) ? stack.getCount() : 0;
            n[4] += stack.is(CutFlowers.of(Items.POPPY).getItem()) || stack.is(Vases.twig(CutFlowers.of(Items.POPPY)).getItem()) ? stack.getCount() : 0; // (it wilts in tea)
            n[5] += HandDrinks.in(stack) != null ? stack.getCount() : 0;
        }
        return n;
    }

    /** The cup alone stands on the ground and not in the air, and in a slot, a frame and either hand it is where the one with a saucer is. */
    private static void looks(GameTestHelper helper) {
        for (String cup : List.of("tea_cup", "coffee_cup")) {
            JsonObject whole = JsonParser.parseString(AssetTests.read("/assets/nookcask/models/block/" + cup + "_held.json")).getAsJsonObject();
            JsonObject alone = JsonParser.parseString(AssetTests.read("/assets/nookcask/models/block/saucerless_" + cup + "_1.json")).getAsJsonObject();
            float lowest = 16;
            for (var element : alone.getAsJsonArray("elements")) {
                lowest = Math.min(lowest, element.getAsJsonObject().getAsJsonArray("from").get(1).getAsFloat());
            }
            check(helper, lowest == 0, cup + " stands on the ground: " + lowest);
            check(helper, whole.getAsJsonObject("display").keySet().equals(alone.getAsJsonObject("display").keySet()), cup + " is shown everywhere the other is");
            for (String view : whole.getAsJsonObject("display").keySet()) {
                Vector3f one = placed(whole, view).transformPosition(new Vector3f(10, 3, 8).div(16));
                Vector3f other = placed(alone, view).transformPosition(new Vector3f(10, 2.5F, 8).div(16));
                check(helper, one.distance(other) * 16 < 0.02F, cup + ", " + view + ": in one place with and without its saucer: " + one + ", " + other);
            }
        }
        helper.succeed();
    }

    private static Matrix4f placed(JsonObject model, String view) {
        JsonObject shown = model.getAsJsonObject("display").getAsJsonObject(view);
        Vector3f turn = DrinkingPoseTests.three(shown, "rotation").mul((float) Math.PI / 180);
        return new Matrix4f().translate(DrinkingPoseTests.three(shown, "translation").div(16)).rotate(new Quaternionf().rotationXYZ(turn.x, turn.y, turn.z))
                .scale(DrinkingPoseTests.three(shown, "scale")).translate(-0.5F, -0.5F, -0.5F);
    }

    // ---- helpers ----

    private static ServerPlayer player(GameTestHelper helper) {
        return DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
    }

    private static void table(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.AIR);
        items(helper).forEach(ItemEntity::discard); // the round before's: a flower out of its cup
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
    }

    private static BlockPos abs(GameTestHelper helper) {
        return helper.absolutePos(AT);
    }

    private static BlockState state(GameTestHelper helper) {
        return helper.getLevel().getBlockState(abs(helper));
    }

    private static SmallThingsBlockEntity set(GameTestHelper helper) {
        check(helper, helper.getLevel().getBlockEntity(abs(helper)) instanceof SmallThingsBlockEntity, "a mixed set stands there: " + state(helper));
        return (SmallThingsBlockEntity) helper.getLevel().getBlockEntity(abs(helper));
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs(helper)).inflate(3));
    }

    private static List<ItemStack> dropped(GameTestHelper helper) {
        return items(helper).stream().map(ItemEntity::getItem).toList();
    }

    private static Fluid fluid(Liquid liquid) {
        return DrinkLiquids.fluid(liquid);
    }
}
