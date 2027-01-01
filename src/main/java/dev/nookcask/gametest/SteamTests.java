package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import dev.nookcask.NookCask;
import dev.nookcask.bar.TeapotBlock;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.Steaming;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.cooking.PlacedBowlsBlock;
import dev.nookworks.cooking.PlacedBowlsBlockEntity;
import dev.nookworks.cooking.PlateBlock;
import dev.nookworks.cooking.PlateBlockEntity;
import dev.nookworks.cooking.Plating;
import dev.nookworks.cooking.TrayBlock;
import dev.nookworks.cooking.TrayBlockEntity;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.registry.ModCooking;
import dev.nookworks.registry.ModKitchen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The steam off what is hot ({@link Steaming}): what steams and what does not, and that it rises over the very bowl, plate or
 * cup that is hot, whichever way the block is turned - by Nookworks' own answer to which of them a click there is on. (How it
 * looks is seen in the client.)
 */
final class SteamTests {
    private static final BlockPos TABLE = new BlockPos(3, 1, 3);
    private static final BlockPos AT = TABLE.above();

    private SteamTests() {}

    static void register() {
        test("steam_has_its_particles_and_their_pictures", SteamTests::pictures);
        test("steam_every_hot_dish_is_there_and_no_cold_one", SteamTests::dishes);
        test("steam_rises_from_the_cup_it_is_in", SteamTests::cups);
        test("steam_rises_from_the_spout_of_a_teapot_with_tea_in_it", SteamTests::teapot);
        test("steam_rises_over_the_bowl_that_is_hot", SteamTests::bowls);
        test("steam_rises_over_a_plate", SteamTests::plate);
        test("steam_rises_over_what_is_hot_on_a_tray", SteamTests::tray);
        test("steam_rises_among_small_things", SteamTests::mixed);
    }

    private static void pictures(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        int here = 0;
        for (var type : BuiltInRegistries.PARTICLE_TYPE.entrySet()) {
            Identifier id = type.getKey().identifier();
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            here++;
            String file = AssetTests.read("/assets/nookcask/particles/" + id.getPath() + ".json");
            JsonArray pictures = file == null ? new JsonArray() : JsonParser.parseString(file).getAsJsonObject().getAsJsonArray("textures");
            if (pictures.isEmpty()) {
                missing.add(id + "'s file");
            }
            for (JsonElement picture : pictures) {
                Identifier at = Identifier.parse(picture.getAsString());
                if (at.getNamespace().equals(NookCask.MODID) // vanilla's drip, which a server has no picture of
                        && !AssetTests.exists("/assets/" + at.getNamespace() + "/textures/particle/" + at.getPath() + ".png")) {
                    missing.add(at.toString());
                }
            }
        }
        check(helper, here == 3 && missing.isEmpty(), here + " particles, missing: " + missing);
        helper.succeed();
    }

    /** Each entry of the list is an item (one misspelt would be passed over in silence); every dish in a bowl of Nookworks' is in it. */
    private static void dishes(GameTestHelper helper) {
        String file = AssetTests.read("/data/nookcask/tags/item/steaming.json");
        for (JsonElement entry : JsonParser.parseString(file).getAsJsonObject().getAsJsonArray("values")) {
            Identifier id = Identifier.parse(entry.isJsonObject() ? entry.getAsJsonObject().get("id").getAsString() : entry.getAsString());
            Item dish = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            check(helper, dish != null && Steaming.hot(new ItemStack(dish)), id + " should be a dish, and steam");
        }
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (!stack.isEmpty() && (stack.is(Plating.BOWL_DISHES) || Plating.plated(stack))) {
                check(helper, Steaming.hot(stack), item + ", served in a bowl or on its plate, should steam");
            }
        }
        for (Item cold : List.of(Items.BOWL, Items.APPLE, Items.BREAD, DrinkKitchen.CHEESE.get(), ModKitchen.PLATE_ITEM.get(), ModCooking.SALT_ONIGIRI.get())) {
            check(helper, !Steaming.hot(new ItemStack(cold)), cold + " should not steam");
        }
        check(helper, Steaming.hot(tea()) && Steaming.hot(DrinkLiquids.fluid(Liquid.COFFEE)) && Steaming.hot(DrinkLiquids.fluid(Liquid.HOT_COCOA)),
                "tea, coffee and cocoa steam");
        check(helper, !Steaming.hot(beer()) && !Steaming.hot(net.minecraft.world.level.material.Fluids.WATER)
                && !Steaming.hot((net.minecraft.world.level.material.Fluid) null), "beer, water and an empty cup do not");
        helper.succeed();
    }

    /** Two cups, one hot: over its rim, and only there. A third place, and a block with no cup, have no rim. */
    private static void cups(GameTestHelper helper) {
        table(helper);
        BlockPos abs = helper.absolutePos(AT);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int hot = 0; hot < 2; hot++) {
                helper.setBlock(AT, Blocks.AIR);
                helper.setBlock(AT, DrinkVessels.TEA_CUP.get().defaultBlockState().setValue(TablewareBlock.FACING, facing).setValue(TablewareBlock.COUNT, 2));
                check(helper, on(helper).isEmpty(), "empty cups do not steam");
                TablewareBlock.fill(helper.getLevel(), abs, hot, tea());
                TablewareBlock.fill(helper.getLevel(), abs, 1 - hot, beer());
                Vec3 at = one(helper, facing + ", cup " + hot);
                check(helper, TablewareBlock.placeAt(helper.getLevel(), abs, hit(at)) == hot, facing + ": over the cup of tea, " + hot + ": " + at);
                check(helper, Math.abs(at.y - abs.getY() - DrinkVessels.TEA_CUP_SHAPE.rim() / 16) < 1.0E-6, "at its rim: " + at);
            }
        }
        check(helper, DrinkParticles.mouth(helper.getLevel(), abs, 2) == null && DrinkParticles.mouth(helper.getLevel(), abs.below(), 0) == null,
                "no third cup, and none in the table");
        helper.succeed();
    }

    /** Whichever way it faces, a Teapot steams at its spout, with tea in it only: not empty, not with water; and a client is told. */
    private static void teapot(GameTestHelper helper) {
        table(helper);
        Vec3 middle = Vec3.atBottomCenterOf(helper.absolutePos(AT));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            helper.setBlock(AT, Blocks.AIR);
            helper.setBlock(AT, DrinkBar.TEAPOT.get().defaultBlockState().setValue(TeapotBlock.FACING, facing));
            TeapotBlockEntity pot = helper.getBlockEntity(AT, TeapotBlockEntity.class);
            check(helper, on(helper).isEmpty(), "an empty Teapot does not steam");
            pot.setContents(new FluidStack(Fluids.WATER, 1000));
            check(helper, on(helper).isEmpty(), "nor does water in it");
            pot.setContents(new FluidStack(tea(), 250));
            Vec3 at = one(helper, "a Teapot's last cup of tea").subtract(middle);
            check(helper, at.distanceTo(new Vec3(facing.getStepX() * 0.4, 6 / 16.0, facing.getStepZ() * 0.4)) < 1.0E-6, facing + ": out of its spout: " + at);
            TeapotBlockEntity seen = new TeapotBlockEntity(pot.getBlockPos(), pot.getBlockState());
            var registries = helper.getLevel().registryAccess();
            seen.handleUpdateTag(TagValueInput.create(ProblemReporter.DISCARDING, registries, pot.getUpdateTag(registries)));
            check(helper, Steaming.on(helper.getLevel(), seen).size() == 1, "a client is told of the tea in it");
        }
        helper.succeed();
    }

    /** A bowl alone, then a hot one and an empty one side by side, each way round: clicked where the steam is, it is the hot one that is lifted. */
    private static void bowls(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        table(helper);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int hot = -1; hot < 2; hot++) {
                Item dish = hot == 1 ? ModCooking.COOKED_RICE.get() : ModCooking.VEGETABLE_SOUP.get();
                helper.setBlock(AT, Blocks.AIR);
                helper.setBlock(AT, ModKitchen.PLACED_BOWLS.get().defaultBlockState().setValue(PlacedBowlsBlock.FACING, facing)
                        .setValue(PlacedBowlsBlock.BOWLS, hot < 0 ? 1 : 2));
                PlacedBowlsBlockEntity set = helper.getBlockEntity(AT, PlacedBowlsBlockEntity.class);
                for (int i = 0; i < (hot < 0 ? 1 : 2); i++) {
                    set.add(new ItemStack(i == Math.max(0, hot) ? dish : Items.BOWL));
                }
                Vec3 at = one(helper, facing + ", " + dish + " at " + hot);
                double high = (at.y - helper.absolutePos(AT).getY()) * 16;
                check(helper, high > 3 && high < 5.5, "over the dish: " + high);
                click(helper, player, at);
                // (it goes into the inventory, not the hand that clicked: Nookworks keeps that one empty for the next)
                check(helper, player.getInventory().countItem(dish) == 1 && player.getInventory().countItem(Items.BOWL) == 0, facing + ": the hot one lifted, at " + hot);
                check(helper, on(helper).isEmpty(), "and no steam left");
            }
        }
        // both hot, both steam
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, ModKitchen.PLACED_BOWLS.get().defaultBlockState().setValue(PlacedBowlsBlock.BOWLS, 2));
        PlacedBowlsBlockEntity set = helper.getBlockEntity(AT, PlacedBowlsBlockEntity.class);
        set.add(new ItemStack(ModCooking.COOKED_RICE.get()));
        set.add(new ItemStack(ModCooking.VEGETABLE_SOUP.get()));
        check(helper, on(helper).size() == 2, "rice and soup side by side, both steam: " + on(helper));
        helper.succeed();
    }

    private static void plate(GameTestHelper helper) {
        table(helper);
        helper.setBlock(AT, ModKitchen.PLATE.get().defaultBlockState().setValue(PlateBlock.FACING, Direction.EAST));
        PlateBlockEntity plate = helper.getBlockEntity(AT, PlateBlockEntity.class);
        check(helper, on(helper).isEmpty(), "an empty plate does not steam");
        plate.serve(new ItemStack(ModKitchen.PLATED_FRIED_RICE.get()));
        Vec3 at = one(helper, "fried rice on a plate").subtract(Vec3.atLowerCornerOf(helper.absolutePos(AT))).scale(16);
        check(helper, Math.abs(at.x - 8) < 0.01 && Math.abs(at.z - 8) < 0.01 && at.y > 2 && at.y < 5, "over its middle: " + at);
        plate.takeAll();
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, ModKitchen.PLATE.get().defaultBlockState());
        plate = helper.getBlockEntity(AT, PlateBlockEntity.class);
        plate.serve(new ItemStack(Items.APPLE));
        check(helper, on(helper).isEmpty(), "an apple does not steam");
        helper.succeed();
    }

    /** One hot thing among three cold ones, at each place, each way round: a bowl, a plate with its food, a cup of tea. */
    private static void tray(GameTestHelper helper) {
        table(helper);
        ItemStack served = new ItemStack(ModKitchen.PLATE_ITEM.get());
        Plating.setOnPlate(served, new ItemStack(ModKitchen.PLATED_STIR_FRIED_VEGETABLES.get()));
        List<ItemStack> cold = List.of(new ItemStack(Items.APPLE), new ItemStack(Items.BREAD), new ItemStack(ModCooking.SALT_ONIGIRI.get()));
        for (ItemStack hot : List.of(new ItemStack(ModCooking.VEGETABLE_SOUP.get()), new ItemStack(ModKitchen.PLATED_FRIED_RICE.get()), served,
                HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), tea()))) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (int slot = 0; slot < 4; slot++) {
                    TrayBlockEntity tray = tray(helper, facing);
                    for (int i = 0; i < 4; i++) {
                        ItemStack lot = i == slot ? hot : cold.get(i < slot ? i : i - 1);
                        check(helper, tray.place(helper.getLevel(), null, lot.copy()), lot + " goes on the tray at " + i);
                    }
                    Vec3 at = one(helper, facing + ", " + hot + " at " + slot);
                    double high = (at.y - helper.absolutePos(AT).getY()) * 16;
                    check(helper, high > 2 && high < 8, hot + ": over it: " + high);
                    ItemStack taken = tray.takeAt(at);
                    check(helper, ItemStack.isSameItemSameComponents(taken, hot), facing + ", " + slot + ": over " + hot + ", not " + taken);
                }
            }
            TrayBlockEntity tray = tray(helper, Direction.NORTH);
            tray.place(helper.getLevel(), null, hot.copy());
            Vec3 at = one(helper, hot + " alone").subtract(Vec3.atLowerCornerOf(helper.absolutePos(AT))).scale(16);
            check(helper, Math.abs(at.x - 8) < 0.01 && Math.abs(at.z - 8) < 0.01, "alone, over the middle: " + at);
        }
        TrayBlockEntity meal = tray(helper, Direction.SOUTH);
        for (Item dish : List.of(ModCooking.COOKED_RICE.get(), ModCooking.VEGETABLE_SOUP.get(), ModKitchen.PLATED_STIR_FRIED_VEGETABLES.get())) {
            meal.place(helper.getLevel(), null, new ItemStack(dish));
        }
        check(helper, on(helper).size() == 3, "a meal of three, all hot: " + on(helper));
        helper.succeed();
    }

    /** A candle, a bowl of soup, a cup of tea and an empty mug on one block: steam over the soup and the tea. */
    private static void mixed(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, new ArrayList<>());
        table(helper);
        MixedTests.use(helper, player, TABLE, MixedTests.top(helper), new ItemStack(Items.CANDLE), false);
        MixedTests.use(helper, player, AT, MixedTests.over(helper, 8, 8), new ItemStack(ModCooking.VEGETABLE_SOUP.get()), true);
        MixedTests.use(helper, player, AT, MixedTests.over(helper, 8, 8), HandDrinks.filled(new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()), tea()), true);
        MixedTests.use(helper, player, AT, MixedTests.over(helper, 8, 8), new ItemStack(DrinkVessels.BEER_MUG_ITEM.get()), false);
        SmallThingsBlockEntity set = helper.getBlockEntity(AT, SmallThingsBlockEntity.class);
        check(helper, set.count() == 4, "four on one block: " + set.things());
        List<ItemStack> over = on(helper).stream().map(place -> set.thing(set.placeAt(hit(place.at())))).toList();
        check(helper, over.size() == 2 && over.stream().anyMatch(thing -> thing.is(ModCooking.VEGETABLE_SOUP.get()))
                && over.stream().anyMatch(thing -> thing.is(DrinkVessels.TEA_CUP_ITEM.get())), "over the soup and the tea: " + over);
        // and nothing in what is no table's
        helper.setBlock(AT, DrinkBar.KEG.get());
        check(helper, on(helper).isEmpty(), "a keg does not steam");
        helper.succeed();
    }

    // ---- helpers ----

    private static net.minecraft.world.level.material.Fluid tea() {
        return DrinkLiquids.fluid(Liquid.BLACK_TEA);
    }

    private static net.minecraft.world.level.material.Fluid beer() {
        return DrinkLiquids.fluid(Liquid.BEER);
    }

    private static void table(GameTestHelper helper) {
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
    }

    private static TrayBlockEntity tray(GameTestHelper helper, Direction facing) {
        helper.getLevel().setBlock(helper.absolutePos(AT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        helper.setBlock(AT, ModKitchen.WOODEN_TRAY.get().defaultBlockState().setValue(TrayBlock.FACING, facing));
        return helper.getBlockEntity(AT, TrayBlockEntity.class);
    }

    private static List<Steaming.Place> on(GameTestHelper helper) {
        BlockEntity set = helper.getLevel().getBlockEntity(helper.absolutePos(AT));
        return set == null ? List.of() : Steaming.on(helper.getLevel(), set);
    }

    /** The one place it steams from. */
    private static Vec3 one(GameTestHelper helper, String what) {
        List<Steaming.Place> places = on(helper);
        check(helper, places.size() == 1, what + " should steam, at one place: " + places);
        return places.getFirst().at();
    }

    private static BlockHitResult hit(Vec3 at) {
        return new BlockHitResult(at, Direction.UP, BlockPos.containing(at), false);
    }

    private static void click(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        BlockPos abs = helper.absolutePos(AT);
        player.getInventory().clearContent();
        player.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 2.5, 180, 30);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.UP, abs, false));
    }
}
