package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import net.minecraft.world.item.ItemUseAnimation;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Drinks in glasses, mugs and cups (the user, 2026-12-08: the add-on's drinks go in Nookworks' Mug and Wine Glass, and
 * its own new vessels do what Nookworks' do - water, cut flowers): a bottle pours into the one clicked, a bucket into
 * none (the user, 2026-12-08: 「やめる」), a glass bottle takes it back, an empty hand drinks it; the add-on's vessels are
 * Nookworks' tableware, one to four to a block, and drop as many.
 */
final class VesselTests {
    private VesselTests() {}

    static void register() {
        test("vessels_drinks_pour_and_are_drunk", VesselTests::pourAndDrink);
        test("vessels_ours_hold_water_and_flowers_as_nookworks_do", VesselTests::ourVessels);
        test("vessels_stand_four_to_a_block_and_drop_them", VesselTests::fourToABlock);
        test("vessels_taken_up_full_go_on_a_tray", VesselTests::takenUpFull);
    }

    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, BlockPos at, int place, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        double[] spot = TablewareBlock.spots(helper.getBlockState(at))[place];
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + spot[0] / 16, abs.getY() + 0.1, abs.getZ() + spot[1] / 16), Direction.NORTH, abs, false));
    }

    private static void pourAndDrink(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos table = new BlockPos(2, 1, 2);
        BlockPos at = table.above();
        helper.setBlock(table, Blocks.STONE);
        for (Block vessels : new Block[] {ModBlocks.MUG.get(), ModBlocks.WINE_GLASS.get(), DrinkVessels.BEER_MUG.get()}) {
            helper.setBlock(at, vessels.defaultBlockState().setValue(TablewareBlock.COUNT, 2));
            player.removeAllEffects();
            DrinkLiquids.Set beer = DrinkLiquids.of(Liquid.BEER);
            use(helper, player, at, 1, new ItemStack(beer.bottle().get()));
            check(helper, TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 1) == beer.source().get()
                    && player.getMainHandItem().is(Items.GLASS_BOTTLE), vessels + ": a bottle of beer pours into the one clicked");
            use(helper, player, at, 1, ItemStack.EMPTY);
            ItemStack full = player.getMainHandItem();
            check(helper, HandDrinks.in(full) == beer.source().get() && full.is(vessels.asItem()) && !player.hasEffect(DrinkEffects.TIPSY)
                    && helper.getBlockState(at).getValue(TablewareBlock.COUNT) == 1, vessels + ": an empty hand takes it up, full: " + full);
            check(helper, full.getUseAnimation() == ItemUseAnimation.DRINK && full.getUseDuration(player) == HandDrinks.TICKS,
                    vessels + ": it is raised and drunk as a potion is");
            // aimed at the table, not sneaking: not set down, but drunk
            BlockPos under = helper.absolutePos(table);
            BlockHitResult onTable = new BlockHitResult(Vec3.atCenterOf(under).add(0, 0.5, 0), Direction.UP, under, false);
            InteractionResult aimed = player.gameMode.useItemOn(player, helper.getLevel(), full, InteractionHand.MAIN_HAND, onTable);
            check(helper, !aimed.consumesAction() && HandDrinks.in(player.getMainHandItem()) != null, vessels + ": the table takes no full one: " + aimed);
            drinkUp(helper, player, vessels + "");
            check(helper, player.hasEffect(DrinkEffects.TIPSY) && player.getMainHandItem().is(vessels.asItem())
                    && HandDrinks.in(player.getMainHandItem()) == null, vessels + ": drunk, the empty one in the hand: " + player.getMainHandItem());
            // and the empty one goes back beside the other
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, onTable);
            check(helper, helper.getBlockState(at).getValue(TablewareBlock.COUNT) == 2 && player.getMainHandItem().isEmpty(),
                    vessels + ": set down again beside the other: " + helper.getBlockState(at));
            DrinkLiquids.Set coffee = DrinkLiquids.of(Liquid.COFFEE);
            use(helper, player, at, 0, new ItemStack(coffee.bucket().get()));
            check(helper, TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 0) == null
                    && TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 1) == null
                    && player.getMainHandItem().is(coffee.bucket().get()), vessels + ": a bucket pours into none of them");
            use(helper, player, at, 0, new ItemStack(coffee.bottle().get()));
            use(helper, player, at, 1, new ItemStack(coffee.bottle().get()));
            check(helper, TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 0) == DrinkLiquids.fluid(Liquid.COFFEE)
                    && TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 1) == DrinkLiquids.fluid(Liquid.COFFEE),
                    vessels + ": a bottle of coffee into each");
            use(helper, player, at, 0, new ItemStack(Items.GLASS_BOTTLE));
            check(helper, player.getMainHandItem().is(coffee.bottle().get())
                    && TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 0) == null, vessels + ": a glass bottle takes it back");
            use(helper, player, at, 1, ItemStack.EMPTY);
            // sneaking, a full one is set down again beside the other, with what it holds
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, onTable);
            player.setShiftKeyDown(false);
            check(helper, helper.getBlockState(at).getValue(TablewareBlock.COUNT) == 2
                    && TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 1) == DrinkLiquids.fluid(Liquid.COFFEE),
                    vessels + ": set down full, sneaking: " + helper.getBlockState(at));
            use(helper, player, at, 1, ItemStack.EMPTY);
            drinkUp(helper, player, vessels + "");
            check(helper, player.hasEffect(net.minecraft.world.effect.MobEffects.HASTE), vessels + ": the coffee is drunk");
        }
        helper.succeed();
    }

    /** {@code player} drinks what is in the hand, as holding the button down does: the use begun, then finished as the game does. */
    private static void drinkUp(GameTestHelper helper, ServerPlayer player, String what) {
        InteractionResult begun = player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        check(helper, begun.consumesAction() && player.isUsingItem(), what + ": the use begins: " + begun);
        ItemStack copy = player.getUseItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, net.neoforged.neoforge.event.EventHooks.onItemUseFinish(player, copy, 0,
                player.getUseItem().finishUsingItem(helper.getLevel(), player)));
        player.stopUsingItem();
    }

    private static void ourVessels(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos table = new BlockPos(2, 1, 2);
        BlockPos at = table.above();
        helper.setBlock(table, Blocks.STONE);
        for (var vessel : DrinkVessels.all()) {
            helper.setBlock(at, vessel.get().defaultBlockState().setValue(TablewareBlock.COUNT, 3));
            check(helper, helper.getBlockEntity(at, TablewareBlockEntity.class) != null, vessel.getId() + ": Nookworks' tableware block entity");
            use(helper, player, at, 2, PotionContents.createItemStack(Items.POTION, Potions.WATER));
            check(helper, helper.getBlockState(at).getValue(TablewareBlock.DRINK.get(2)) == TablewareBlock.Drink.WATER,
                    vessel.getId() + ": water poured in");
            var vessels = helper.getBlockEntity(at, TablewareBlockEntity.class);
            use(helper, player, at, 2, dev.nookworks.decor.CutFlowers.of(Items.POPPY));
            check(helper, !vessels.flower(2).isEmpty() && vessels.water(2) == dev.nookworks.decor.Vases.Water.WATER,
                    vessel.getId() + ": a cut flower stands in it, in water: " + vessels.flower(2));
            use(helper, player, at, 2, ItemStack.EMPTY);
            check(helper, vessels.flower(2).isEmpty(), vessel.getId() + ": an empty hand takes the flower back out");
        }
        helper.succeed();
    }

    /**
     * Each vessel of ours, full of a drink, is taken up with it by a sneaking empty hand (Nookworks' tableware), set down
     * again sneaking, holding it, and goes on Nookworks' Wooden Tray (the user: 「NWのトレイに乗せたり」).
     */
    private static void takenUpFull(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
        player.snapTo(near.x, near.y, near.z);
        BlockPos table = new BlockPos(2, 1, 2);
        BlockPos at = table.above();
        helper.setBlock(table, Blocks.STONE);
        var poured = dev.nookworks.registry.ModDataComponents.POURED.get();
        for (var vessel : DrinkVessels.all()) {
            helper.setBlock(at, vessel.get().defaultBlockState());
            use(helper, player, at, 0, new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bottle().get()));
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            use(helper, player, at, 0, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            ItemStack taken = player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(vessel.get().asItem())).findFirst()
                    .orElse(ItemStack.EMPTY);
            check(helper, helper.getBlockState(at).isAir() && taken.get(poured) != null
                    && taken.get(poured).value() == DrinkLiquids.fluid(Liquid.RED_WINE), vessel.getId() + ": taken up with its wine: " + taken);
            check(helper, dev.nookworks.cooking.TrayBlockEntity.fits(taken), vessel.getId() + ": it goes on a tray");
            helper.setBlock(at, Blocks.AIR);
            player.setItemInHand(InteractionHand.MAIN_HAND, taken.copy());
            BlockPos abs = helper.absolutePos(table);
            player.setShiftKeyDown(true); // not sneaking, it is raised and drunk
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
            player.setShiftKeyDown(false);
            check(helper, TablewareBlock.liquid(helper.getLevel(), helper.absolutePos(at), 0) == DrinkLiquids.fluid(Liquid.RED_WINE),
                    vessel.getId() + ": set down again, it holds its wine: " + helper.getBlockState(at));
        }
        helper.succeed();
    }

    private static void fourToABlock(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.OAK_PLANKS);
        for (var vessel : DrinkVessels.all()) {
            helper.setBlock(at, vessel.get().defaultBlockState().setValue(TablewareBlock.COUNT, 4));
            var drops = Block.getDrops(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), null, null, ItemStack.EMPTY);
            check(helper, drops.size() == 1 && drops.getFirst().getCount() == 4 && drops.getFirst().is(vessel.get().asItem()),
                    vessel.getId() + ": four drop from four: " + drops);
            check(helper, TablewareBlock.spots(helper.getBlockState(at)).length == 4, vessel.getId() + ": four spots");
        }
        helper.succeed();
    }
}
