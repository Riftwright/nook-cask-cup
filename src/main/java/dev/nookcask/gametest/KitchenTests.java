package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.drink.Drinks;
import dev.nookcask.drink.Tolerance;
import dev.nookcask.kitchen.CheeseWheelBlock;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.winery.BasketPressBlockEntity;
import dev.nookworks.cooking.IronPotBlockEntity;
import dev.nookworks.cooking.PotRecipe;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModCooking;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What is served beside the drinks: the cheese, from milk to a ripe wheel. */
final class KitchenTests {
    private static final BlockPos AT = new BlockPos(3, 2, 3);

    private KitchenTests() {}

    static void register() {
        test("kitchen_cheese_eases_what_is_drunk_on_it", KitchenTests::lined);
        test("kitchen_cheese_is_eaten_on_a_full_stomach", KitchenTests::full);
        test("kitchen_milk_becomes_a_wheel_of_cheese", KitchenTests::cheese);
        test("kitchen_a_wheel_ripens_is_cut_and_keeps_its_age", KitchenTests::wheel);
        test("kitchen_a_white_wheel_taken_up_stacks_with_a_new_one", KitchenTests::whiteWheelStacks);
    }

    private static int drops(GameTestHelper helper, BlockState state, Item item) {
        return Block.getDrops(state, helper.getLevel(), helper.absolutePos(AT), null, null, ItemStack.EMPTY).stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** On cheese a glass of wine goes to no average head, a whisky to it a level less; a weak one feels the wine; tea clears as ever. */
    private static void lined(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        for (Item cheese : List.of(DrinkKitchen.CHEESE.get(), DrinkKitchen.AGED_CHEESE.get())) {
            player.removeAllEffects();
            new ItemStack(cheese).finishUsingItem(helper.getLevel(), player);
            check(helper, player.hasEffect(DrinkEffects.LINED_STOMACH), cheese + " lines the stomach");
            int lasts = player.getEffect(DrinkEffects.LINED_STOMACH).getDuration();
            check(helper, lasts == (cheese == DrinkKitchen.CHEESE.get() ? 1_200 : 2_400), cheese + " for " + lasts);
            Drinks.sip(player, Liquid.RED_WINE);
            check(helper, tipsy(player) == 0, "a glass of wine on it: " + tipsy(player));
            Drinks.sip(player, Liquid.WHISKY);
            check(helper, tipsy(player) == 1, "a whisky, a level less: " + tipsy(player));
            Drinks.sip(player, Liquid.BLACK_TEA);
            check(helper, tipsy(player) == 0, "tea clears a level as ever");
        }
        new ItemStack(DrinkKitchen.CHEESE.get()).finishUsingItem(helper.getLevel(), player);
        check(helper, player.getEffect(DrinkEffects.LINED_STOMACH).getDuration() == 2_400, "a fresh slice takes nothing off what an aged one gave");
        Tolerance.set(player, Tolerance.WEAK);
        Drinks.sip(player, Liquid.RED_WINE);
        check(helper, tipsy(player) == 1, "a weak head feels a glass even so: " + tipsy(player));
        Tolerance.set(player, Tolerance.AVERAGE);
        player.removeAllEffects();
        Drinks.sip(player, Liquid.RED_WINE);
        check(helper, tipsy(player) == 1, "without cheese, as it always was: " + tipsy(player));
        helper.succeed();
    }

    /** Cheese is had for the drink after it: with nothing hungry about them a player eats it, as they do not bread. */
    private static void full(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        for (Item food : List.of(DrinkKitchen.CHEESE.get(), DrinkKitchen.AGED_CHEESE.get(), Items.BREAD)) {
            player.stopUsingItem();
            player.getFoodData().setFoodLevel(20);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food));
            player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            check(helper, player.isUsingItem() == (food != Items.BREAD), food + " on a full stomach, eaten: " + player.isUsingItem());
        }
        check(helper, food(DrinkKitchen.AGED_CHEESE.get()) > food(DrinkKitchen.CHEESE.get()), "ripe, it fills more");
        helper.succeed();
    }

    private static int tipsy(Player player) {
        var tipsy = player.getEffect(DrinkEffects.TIPSY);
        return tipsy == null ? 0 : tipsy.getAmplifier() + 1;
    }

    private static int food(Item item) {
        return new ItemStack(item).get(DataComponents.FOOD).nutrition();
    }

    /** Milk, white grapes and salt in the pot; the curd through the press, which gives a wheel and no liquid, whatever stands in its tray. */
    private static void cheese(GameTestHelper helper) {
        IronPotBlockEntity pot = pot(helper, new ItemStack(Items.MILK_BUCKET), new ItemStack(DrinkCrops.CHARDONNAY.grapes().get()), new ItemStack(salt(helper)));
        check(helper, pot.dish().is(DrinkKitchen.CURD.get()) && pot.freed().stream().anyMatch(s -> s.is(Items.BUCKET)), "curd: " + pot.dish() + ", the bucket back " + pot.freed());
        helper.setBlock(AT, DrinkMachines.BASKET_PRESS.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        BasketPressBlockEntity press = (BasketPressBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(AT));
        Tanks.set(press.tanks().getFirst().handler(), DrinkLiquids.fluid(Liquid.RED_WINE), BasketPressBlockEntity.CAPACITY);
        press.setItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkKitchen.CURD.get(), 2));
        check(helper, press.canPlaceItem(BasketPressBlockEntity.INPUT, new ItemStack(DrinkKitchen.CURD.get())), "curd goes into the press");
        for (int turn = 0; turn < 8; turn++) {
            check(helper, press.getItem(BasketPressBlockEntity.LEFTOVER).isEmpty(), "not before the last turn");
            press.turn(helper.getLevel());
        }
        check(helper, press.getItem(BasketPressBlockEntity.LEFTOVER).is(DrinkKitchen.CHEESE_WHEEL_ITEM.get()) && press.getItem(BasketPressBlockEntity.INPUT).getCount() == 1
                && press.tanks().getFirst().amount() == BasketPressBlockEntity.CAPACITY, "a wheel, and the wine as it was: " + press.getItem(BasketPressBlockEntity.LEFTOVER));
        helper.succeed();
    }

    private static Item salt(GameTestHelper helper) {
        var salts = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ITEM)
                .getOrThrow(ItemTags.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "dusts/salt")));
        return salts.get(0).value();
    }

    private static void wheel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        BlockPos abs = helper.absolutePos(AT);
        helper.setBlock(AT.below(), Blocks.OAK_PLANKS);
        click(helper, player, AT.below(), Direction.UP, new ItemStack(DrinkKitchen.CHEESE_WHEEL_ITEM.get()), false);
        check(helper, level.getBlockState(abs).is(DrinkKitchen.CHEESE_WHEEL.get()) && age(level, abs) == 0, "set down, white");
        // two days of random ticks, give or take: it goes on to gold and stops there
        RandomSource random = RandomSource.create(5);
        int ticks = 0;
        var told = new java.util.LinkedHashSet<Component>(); // (Jade tells it as it goes)
        while (age(level, abs) < CheeseWheelBlock.RIPE && ticks < 1_000) {
            told.add(CheeseWheelBlock.ripening(level.getBlockState(abs)));
            level.getBlockState(abs).randomTick(level, abs, random);
            ticks++;
        }
        told.add(CheeseWheelBlock.ripening(level.getBlockState(abs)));
        check(helper, List.copyOf(told).equals(List.of(Component.translatable("nookcask.cheese_wheel.ripening", 0),
                Component.translatable("nookcask.cheese_wheel.ripening", 33), Component.translatable("nookcask.cheese_wheel.ripening", 67),
                Component.translatable("nookcask.cheese_wheel.ripe"))), "it tells how far it is: " + told);
        check(helper, ticks > 5 && ticks < 200 && !level.getBlockState(abs).isRandomlyTicking(), "ripe after " + ticks + " random ticks");
        // taken up whole and set down again it is as ripe
        List<ItemStack> whole = Block.getDrops(level.getBlockState(abs), level, abs, null, null, ItemStack.EMPTY);
        check(helper, whole.size() == 1 && whole.getFirst().is(DrinkKitchen.CHEESE_WHEEL_ITEM.get()), "whole it drops whole: " + whole);
        ItemStack picked = level.getBlockState(abs).getCloneItemStack(abs, level, false, player);
        check(helper, ItemStack.isSameItemSameComponents(picked, whole.getFirst()), "picked, and in Jade, as ripe as it is: " + picked.getComponentsPatch());
        helper.setBlock(AT, Blocks.AIR);
        click(helper, player, AT.below(), Direction.UP, whole.getFirst(), false);
        check(helper, age(level, abs) == CheeseWheelBlock.RIPE, "and keeps its age: " + age(level, abs));
        // cut: into an empty hand, and the next slices to the first; then it is gone
        player.getInventory().clearContent();
        for (int slice = 1; slice <= 4; slice++) {
            if (slice == 3) {
                check(helper, drops(helper, level.getBlockState(abs), DrinkKitchen.AGED_CHEESE.get()) == 2
                        && drops(helper, level.getBlockState(abs), DrinkKitchen.CHEESE_WHEEL_ITEM.get()) == 0, "broken half eaten, what is left");
            }
            click(helper, player, AT, Direction.UP, player.getMainHandItem(), false);
            check(helper, player.getMainHandItem().is(DrinkKitchen.AGED_CHEESE.get()) && player.getMainHandItem().getCount() == slice, "slice " + slice + ": " + player.getMainHandItem());
        }
        check(helper, level.isEmptyBlock(abs), "the last one taken, it is gone");
        // white, it is fresh cheese; with something else in hand it is not cut
        BlockState young = DrinkKitchen.CHEESE_WHEEL.get().defaultBlockState();
        check(helper, CheeseWheelBlock.slice(young).is(DrinkKitchen.CHEESE.get()), "white, fresh cheese");
        level.setBlockAndUpdate(abs, young);
        click(helper, player, AT, Direction.UP, new ItemStack(Items.STICK), false);
        check(helper, level.getBlockState(abs).getValue(CheeseWheelBlock.SLICES) == 4, "a stick cuts nothing");
        // nothing under it: it falls to an item, not to nothing
        helper.setBlock(AT.below(), Blocks.AIR);
        List<ItemEntity> fallen = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2), e -> e.getItem().is(DrinkKitchen.CHEESE_WHEEL_ITEM.get()));
        check(helper, level.isEmptyBlock(abs) && fallen.size() == 1, "its table gone, it drops: " + fallen);
        fallen.forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static int age(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(CheeseWheelBlock.AGE);
    }

    // ---- helpers ----

    /** A pot over magma, a bottle of water and these in it, cooked. */
    private static IronPotBlockEntity pot(GameTestHelper helper, ItemStack... in) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(AT, ModCooking.IRON_POT.get());
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(AT);
        IronPotBlockEntity pot = (IronPotBlockEntity) level.getBlockEntity(abs);
        check(helper, pot.addLiquid(PotRecipe.Liquid.WATER, 250), "a bottle of water");
        for (ItemStack one : in) {
            check(helper, pot.addIngredient(one), one + " goes into the pot");
        }
        for (int i = 0; i < 600 && pot.dish().isEmpty(); i++) {
            IronPotBlockEntity.serverTick(level, abs, level.getBlockState(abs), pot);
        }
        return pot;
    }

    private static int holds(Player player, Item item) {
        int all = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            all += stack.is(item) ? stack.getCount() : 0;
        }
        return all;
    }

    /** {@code held} in the main hand, what was there put away, and a click on {@code face} of the block. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos at, Direction face, ItemStack held, boolean sneaking) {
        ItemStack was = player.getMainHandItem();
        if (was != held && !was.isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (int slot = 9; slot < 36; slot++) {
                if (player.getInventory().getItem(slot).isEmpty()) {
                    player.getInventory().setItem(slot, was);
                    break;
                }
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos abs = helper.absolutePos(at);
        player.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 2.5);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(face.getUnitVec3().scale(0.4)), face, abs, false));
        player.setShiftKeyDown(false);
    }

    /** A wheel set down and taken up again before it has ripened at all is as it was: it goes on top of a new one. */
    private static void whiteWheelStacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        BlockPos abs = helper.absolutePos(AT);
        ItemStack fresh = new ItemStack(DrinkKitchen.CHEESE_WHEEL_ITEM.get());
        helper.setBlock(AT.below(), Blocks.OAK_PLANKS);
        click(helper, player, AT.below(), Direction.UP, fresh.copy(), false);
        check(helper, level.getBlockState(abs).is(DrinkKitchen.CHEESE_WHEEL.get()) && age(level, abs) == 0, "set down, white");
        List<ItemStack> taken = Block.getDrops(level.getBlockState(abs), level, abs, null, null, ItemStack.EMPTY);
        check(helper, taken.size() == 1 && ItemStack.isSameItemSameComponents(taken.getFirst(), fresh),
                "taken up, it stacks with a new one: " + taken.stream().map(ItemStack::getComponentsPatch).toList());
        helper.succeed();
    }
}
