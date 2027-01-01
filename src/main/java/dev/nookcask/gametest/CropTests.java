package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import dev.nookcask.NookCask;
import dev.nookcask.crops.CorkOakLogBlock;
import dev.nookcask.crops.GrapevineBlock;
import dev.nookcask.crops.StrippedCorkOakLogBlock;
import dev.nookcask.crops.TallPerennialBlock;
import dev.nookcask.crops.TeaBushBlock;
import dev.nookcask.crops.Ties;
import dev.nookcask.crops.TrellisPostBlock;
import dev.nookcask.crops.TrellisWiresBlock;
import dev.nookcask.registry.DrinkCrops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The plants: each grows to ripe (random ticks and bone meal), is picked by hand and stays, and drops what it should
 * broken; a trellis is put up by hand and holds its vines; the hop yard's wires and the tea hedge join their neighbours; the cork oak's sapling grows a
 * tree of its logs and leaves (and nothing places that tree in the world), its cork strips with an axe and grows back
 * on a living tree; every sifting table we add to turns up our finds while Nookworks' own still come; the tags hold
 * what the machines look for; peat burns and the plants compost; the Wandering Trader now and then has one.
 */
final class CropTests {
    private CropTests() {}

    static void register() {
        test("crops_vines_taken_together_keep_their_wires", CropTests::vinesTogether);
        test("crops_two_bines_gone_with_their_soil_give_poles_and_wire", CropTests::binesTogether);
        test("crops_a_rhizome_planted_as_the_next_pole_goes_gives_one_wire", CropTests::plantedAsThePoleGoes);
        test("crops_hop_wire_between_two_poles_felled_together_falls", CropTests::polesTogether);
        test("crops_barley_grows_ripe_and_drops_as_wheat", CropTests::barley);
        test("crops_hops_are_planted_at_a_pole_set_up_by_hand_climb_and_are_picked", CropTests::hops);
        test("crops_hop_yard_wire_is_strung_by_hand_and_stays_when_a_bine_goes", CropTests::hopYard);
        test("crops_hop_wire_says_what_is_wanting_at_a_gap", CropTests::hopWireAtAGap);
        test("crops_grapevines_each_bear_their_own_bunches", 200, CropTests::grapevines);
        test("crops_a_trellis_is_put_up_by_hand_and_vines_planted_on_it", CropTests::vineyardRow);
        test("crops_trellis_wires_stay_when_a_vine_goes_and_fall_with_their_post", CropTests::trellisComesDown);
        test("crops_tea_bushes_flush_are_plucked_and_grow_into_a_hedge", CropTests::tea);
        test("crops_a_seedling_set_by_a_machine_is_one_block_tall", CropTests::plantedByMachine);
        test("crops_coffee_grows_into_its_upper_block_and_ripens_red", CropTests::coffee);
        test("crops_perennials_give_back_what_they_were_planted_from", CropTests::perennialDrops);
        test("crops_cork_oak_sapling_grows_a_cork_oak", 200, CropTests::corkOakTree);
        test("crops_cork_strips_off_and_grows_back_on_a_living_tree", CropTests::corkStrip);
        test("crops_cork_oak_leaves_decay_away_from_their_tree", CropTests::leaves);
        test("crops_sifting_turns_up_the_plants_beside_nookworks_finds", 200, CropTests::sifting);
        test("crops_tags_hold_what_the_machines_look_for", CropTests::tags);
        test("crops_farmers_pick_up_and_replant_barley", CropTests::farmersReplant);
        test("crops_peat_burns_and_the_plants_compost", CropTests::fuelAndCompost);
        test("crops_the_wandering_trader_now_and_then_has_a_plant", CropTests::trader);
        test("crops_the_wire_of_a_vine_with_a_post_gone_falls", CropTests::looseVine);
        test("crops_a_hop_pole_falls_with_its_soil", CropTests::poleWithItsSoil);
    }

    // ---- helpers ----

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 5.5));
        player.snapTo(near.x, near.y, near.z);
        return player;
    }

    /** The player uses {@code held} on the top of the block at {@code at} (or its side for a plant). */
    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
    }

    /** How many of {@code item} lie anywhere in the test: what falls inside a pole is pushed out of it, as far as the test's wall (one time in five). */
    private static int dropped(GameTestHelper helper, ItemLike item) {
        int n = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds())) {
            if (entity.getItem().is(item.asItem())) {
                n += entity.getItem().getCount();
            }
        }
        return n;
    }

    private static void clearDrops(GameTestHelper helper) {
        helper.killAllEntitiesOfClass(ItemEntity.class);
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockPos at) {
        return Block.getDrops(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), null, null, ItemStack.EMPTY);
    }

    private static int count(List<ItemStack> stacks, ItemLike item) {
        return stacks.stream().filter(s -> s.is(item.asItem())).mapToInt(ItemStack::getCount).sum();
    }

    private static int age(GameTestHelper helper, BlockPos at) {
        return helper.getBlockState(at).getValue(TallPerennialBlock.AGE);
    }

    /** Bone meal on {@code at} until it takes no more, as a player gives it; how many it took. */
    private static int boneMeal(GameTestHelper helper, BlockPos at) {
        int given = 0;
        while (given < 40 && BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), helper.getLevel(), helper.absolutePos(at), null)) {
            given++;
        }
        return given;
    }

    // ---- barley ----

    private static void barley(GameTestHelper helper) {
        BlockPos soil = new BlockPos(1, 1, 1);
        BlockPos crop = soil.above();
        helper.setBlock(soil, Blocks.FARMLAND);
        ServerPlayer player = player(helper);
        use(helper, player, soil, new ItemStack(DrinkCrops.BARLEY_SEEDS.get()));
        check(helper, helper.getBlockState(crop).is(DrinkCrops.BARLEY.get()), "barley seeds sow barley in farmland");
        check(helper, count(drops(helper, crop), DrinkCrops.BARLEY_SEEDS.get()) == 1 && count(drops(helper, crop), DrinkCrops.BARLEY_GRAIN.get()) == 0,
                "broken young, a seed back and no grain");
        // random ticks in daylight: wheat's pace
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 3000 && !DrinkCrops.BARLEY.get().isMaxAge(helper.getBlockState(crop)); i++) {
            helper.getBlockState(crop).randomTick(helper.getLevel(), helper.absolutePos(crop), random);
        }
        check(helper, DrinkCrops.BARLEY.get().isMaxAge(helper.getBlockState(crop)), "random ticks grow it ripe");
        List<ItemStack> ripe = drops(helper, crop);
        check(helper, count(ripe, DrinkCrops.BARLEY_GRAIN.get()) == 1 && count(ripe, DrinkCrops.BARLEY_SEEDS.get()) >= 1,
                "ripe, its grain and seeds, as wheat: " + ripe);
        // bone meal too
        helper.setBlock(crop, DrinkCrops.BARLEY.get().defaultBlockState());
        check(helper, boneMeal(helper, crop) >= 1 && DrinkCrops.BARLEY.get().isMaxAge(helper.getBlockState(crop)), "bone meal grows it ripe");
        // not on plain dirt
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.DIRT);
        check(helper, !DrinkCrops.BARLEY.get().defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 1))),
                "it needs farmland, as wheat");
        helper.succeed();
    }

    // ---- hops ----

    private static void hops(GameTestHelper helper) {
        BlockPos soil = new BlockPos(2, 1, 2);
        BlockPos lower = soil.above();
        BlockPos upper = lower.above();
        helper.setBlock(soil, Blocks.FARMLAND);
        ServerPlayer player = player(helper);
        use(helper, player, soil, new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(lower).isAir(), "a rhizome wants a pole: it brings none of its own");
        use(helper, player, soil, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        check(helper, helper.getBlockState(lower).is(DrinkCrops.HOP_POLE.get()) && helper.getBlockState(upper).is(DrinkCrops.HOP_POLE.get())
                && helper.getBlockState(soil).is(Blocks.FARMLAND), "a pole is set up two blocks tall, and the farmland stays");
        use(helper, player, upper, new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        BlockState planted = helper.getBlockState(lower);
        check(helper, planted.is(DrinkCrops.HOP_BINE.get()) && planted.getValue(TallPerennialBlock.HALF) == DoubleBlockHalf.LOWER
                && helper.getBlockState(upper).is(DrinkCrops.HOP_BINE.get()), "the rhizome, used on the pole, plants a bine at its foot");
        check(helper, age(helper, lower) == 0 && age(helper, upper) == 0, "a young bine");
        check(helper, !helper.getBlockState(lower).getCollisionShape(helper.getLevel(), helper.absolutePos(lower)).isEmpty(),
                "the pole stands in the way");
        // random ticks to ripe
        RandomSource random = RandomSource.create(11);
        for (int i = 0; i < 2000 && age(helper, lower) < TallPerennialBlock.RIPE; i++) {
            helper.getBlockState(lower).randomTick(helper.getLevel(), helper.absolutePos(lower), random);
        }
        check(helper, age(helper, lower) == TallPerennialBlock.RIPE && age(helper, upper) == TallPerennialBlock.RIPE,
                "random ticks ripen its cones, both halves at the same age");
        // picked by hand from the upper half: cones, and the bine stays in leaf
        clearDrops(helper);
        use(helper, player, upper, ItemStack.EMPTY);
        int cones = dropped(helper, DrinkCrops.HOPS.get());
        check(helper, cones >= 2 && cones <= 4, "picking gives two to four hop cones: " + cones);
        check(helper, age(helper, lower) == DrinkCrops.HOP_GROWTH.restAge() && helper.getBlockState(upper).is(DrinkCrops.HOP_BINE.get()),
                "and the bine stays, in leaf");
        // bone meal brings the next cones; holding something else still picks
        check(helper, boneMeal(helper, upper) == 2 && age(helper, lower) == TallPerennialBlock.RIPE, "bone meal brings the cones again");
        clearDrops(helper);
        use(helper, player, lower, new ItemStack(Items.STICK));
        check(helper, dropped(helper, DrinkCrops.HOPS.get()) >= 2, "something else in hand picks too");
        // only farmland: a pole on grass takes no rhizome
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.GRASS_BLOCK);
        use(helper, player, new BlockPos(5, 1, 5), new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        use(helper, player, new BlockPos(5, 2, 5), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(new BlockPos(5, 2, 5)).is(DrinkCrops.HOP_POLE.get()), "hops want farmland: a pole on grass stays bare");
        helper.succeed();
    }

    private static void hopYard(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int x = 1; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), Blocks.FARMLAND);
            use(helper, player, new BlockPos(x, 1, 2), new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        }
        check(helper, !helper.getBlockState(new BlockPos(2, 3, 2)).getValue(Ties.EAST), "poles set up side by side stand bare");
        ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), 5);
        use(helper, player, new BlockPos(1, 3, 2), wire);
        BlockState middleTop = helper.getBlockState(new BlockPos(2, 3, 2));
        check(helper, middleTop.getValue(Ties.EAST) && middleTop.getValue(Ties.WEST) && !middleTop.getValue(Ties.NORTH),
                "wire used on the end pole runs over the row from pole to pole: " + middleTop);
        BlockState endTop = helper.getBlockState(new BlockPos(1, 3, 2));
        check(helper, endTop.getValue(Ties.EAST) && !endTop.getValue(Ties.WEST), "and ends at the last pole");
        check(helper, wire.getCount() == 2, "a length for each gap: " + wire.getCount() + " left of 5");
        use(helper, player, new BlockPos(3, 3, 2), wire);
        check(helper, wire.getCount() == 2, "strung once, not again");
        use(helper, player, new BlockPos(2, 3, 2), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        BlockState bineTop = helper.getBlockState(new BlockPos(2, 3, 2));
        check(helper, bineTop.is(DrinkCrops.HOP_BINE.get()) && bineTop.getValue(Ties.EAST) && bineTop.getValue(Ties.WEST),
                "a bine planted on a pole keeps its wire: " + bineTop);
        clearDrops(helper);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 3, 2))); // the bine, by its top
        helper.startSequence().thenExecuteAfter(12, () -> {
            BlockState pole = helper.getBlockState(new BlockPos(2, 3, 2));
            check(helper, pole.is(DrinkCrops.HOP_POLE.get()) && pole.getValue(Ties.EAST) && pole.getValue(Ties.WEST)
                    && helper.getBlockState(new BlockPos(2, 2, 2)).is(DrinkCrops.HOP_POLE.get()), "the bine gone, its pole stands, wired: " + pole);
            check(helper, helper.getBlockState(new BlockPos(1, 3, 2)).getValue(Ties.EAST)
                    && helper.getBlockState(new BlockPos(3, 3, 2)).getValue(Ties.WEST), "and the poles beside it hold their wire");
            check(helper, dropped(helper, DrinkCrops.HOP_RHIZOME.get()) == 1
                    && dropped(helper, DrinkCrops.TRELLIS_WIRE.get()) == 0, "the rhizome comes back, no wire falls");
            clearDrops(helper);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 2))); // the end pole, by its foot
        }).thenExecuteAfter(12, () -> {
            check(helper, helper.getBlockState(new BlockPos(4, 3, 2)).isAir(), "the pole goes whole");
            check(helper, dropped(helper, DrinkCrops.HOP_POLE_ITEM.get()) == 1, "and comes back once");
            check(helper, !helper.getBlockState(new BlockPos(3, 3, 2)).getValue(Ties.EAST)
                    && helper.getBlockState(new BlockPos(3, 3, 2)).getValue(Ties.WEST), "its wire is let go, the rest kept");
            check(helper, dropped(helper, DrinkCrops.TRELLIS_WIRE.get()) == 1, "a length of wire falls");
        }).thenSucceed();
    }

    /** At the end of a strung row, one more pole past a gap: that none stands beside it is said, not that the wire is up already. */
    private static void hopWireAtAGap(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        ServerPlayer player = DrinkGameTests.survivalPlayer(helper, said);
        for (int x : new int[] {1, 2, 3, 5}) {
            helper.setBlock(new BlockPos(x, 1, 2), Blocks.FARMLAND);
            use(helper, player, new BlockPos(x, 1, 2), new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        }
        ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), 5);
        for (int[] click : new int[][] {{1, 3, 0}, {1, 3, 1}, {2, 3, 1}, {3, 3, 2}, {5, 3, 2}}) { // the pole, the wire left, what is said
            said.clear();
            use(helper, player, new BlockPos(click[0], 3, 2), wire);
            String word = said.isEmpty() || !(said.getFirst().getContents() instanceof TranslatableContents line) ? "" : line.getKey();
            check(helper, wire.getCount() == click[1] && word.equals(List.of("", "message.nookcask.trellis.strung", "message.nookcask.hops.no_pole").get(click[2])),
                    "at the pole " + click[0] + ": " + said + ", " + wire.getCount() + " left");
        }
        helper.succeed();
    }

    // ---- grapes ----

    private static Block wires() {
        return DrinkCrops.TRELLIS_WIRES.get();
    }

    /** Two posts set on {@code soil} and the one {@code between} blocks past it going {@code way}, and wire strung from the first. */
    private static void trellis(GameTestHelper helper, ServerPlayer player, BlockPos soil, Direction way, int between) {
        for (BlockPos foot : List.of(soil, soil.relative(way, between + 1))) {
            helper.setBlock(foot, Blocks.GRASS_BLOCK);
            use(helper, player, foot, new ItemStack(DrinkCrops.TRELLIS_POST_ITEM.get()));
            check(helper, helper.getBlockState(foot.above()).is(DrinkCrops.TRELLIS_POST.get())
                    && helper.getBlockState(foot.above(2)).getOptionalValue(TrellisPostBlock.HALF).orElse(null) == DoubleBlockHalf.UPPER,
                    "a post stands two blocks tall at " + foot);
        }
        ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), between);
        use(helper, player, soil.above(), wire);
        check(helper, wire.isEmpty(), "a length of wire to each block: " + wire.getCount() + " left of " + between);
        for (int i = 1; i <= between; i++) {
            for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
                BlockState there = helper.getBlockState(soil.relative(way, i).above(half == DoubleBlockHalf.LOWER ? 1 : 2));
                check(helper, there.is(wires()) && there.getValue(TrellisWiresBlock.HALF) == half
                        && there.getValue(TrellisWiresBlock.AXIS) == way.getAxis(), "wires strung between the posts, at " + i + ": " + there);
            }
        }
    }

    private static void grapevines(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Block[] soils = {Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.FARMLAND};
        trellis(helper, player, new BlockPos(0, 1, 2), Direction.EAST, 5);
        int x = 1;
        Set<Item> picked = new HashSet<>();
        for (DrinkCrops.Variety variety : DrinkCrops.varieties()) {
            BlockPos soil = new BlockPos(x, 1, 2);
            BlockPos lower = soil.above();
            helper.setBlock(soil, soils[x / 2]);
            use(helper, player, soil, new ItemStack(variety.cutting().get()));
            check(helper, helper.getBlockState(lower).is(variety.vine().get()) && helper.getBlockState(lower.above()).is(variety.vine().get()),
                    variety.id() + ": a cutting plants a vine under the wires on " + soils[x / 2]);
            check(helper, helper.getBlockState(lower.above()).getValue(GrapevineBlock.AXIS) == Direction.Axis.X
                    && helper.getBlockState(lower).getValue(GrapevineBlock.AXIS) == Direction.Axis.X, variety.id() + ": along the wires");
            RandomSource random = RandomSource.create(x);
            for (int i = 0; i < 3000 && age(helper, lower) < TallPerennialBlock.RIPE; i++) {
                helper.getBlockState(lower).randomTick(helper.getLevel(), helper.absolutePos(lower), random);
            }
            check(helper, age(helper, lower) == TallPerennialBlock.RIPE, variety.id() + ": random ticks ripen its bunches");
            clearDrops(helper);
            use(helper, player, lower, ItemStack.EMPTY);
            int bunches = dropped(helper, variety.grapes().get());
            check(helper, bunches >= 2 && bunches <= 3, variety.id() + ": picked by hand, two or three bunches of its own: " + bunches);
            for (var other : DrinkCrops.varieties()) {
                check(helper, other == variety || dropped(helper, other.grapes().get()) == 0, variety.id() + ": none of another's");
            }
            picked.add(variety.grapes().get());
            check(helper, age(helper, lower) == DrinkCrops.VINE_GROWTH.restAge() && helper.getBlockState(lower.above()).is(variety.vine().get()),
                    variety.id() + ": the vine stays, in leaf");
            x += 2;
        }
        check(helper, picked.size() == 3, "three kinds of bunch");
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.STONE);
        check(helper, !DrinkCrops.MERLOT.vine().get().defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(5, 2, 5))),
                "not in stone");
        // grapes are eaten a little
        var food = new ItemStack(DrinkCrops.MERLOT.grapes().get()).get(DataComponents.FOOD);
        check(helper, food != null && food.nutrition() == 2, "grapes are food, a little");
        helper.succeed();
    }

    private static void vineyardRow(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Vec3 aside = helper.absoluteVec(new Vec3(5.5, 1, 3.5)); // out of the row's way
        player.snapTo(aside.x, aside.y, aside.z);
        BlockPos soil = new BlockPos(3, 1, 1);
        for (int z = 1; z <= 5; z++) {
            helper.setBlock(new BlockPos(3, 1, z), Blocks.GRASS_BLOCK);
        }
        // a cutting is planted nowhere but under wire
        ItemStack cutting = new ItemStack(DrinkCrops.MERLOT.cutting().get());
        use(helper, player, new BlockPos(3, 1, 3), cutting);
        check(helper, helper.getBlockState(new BlockPos(3, 2, 3)).isAir() && cutting.getCount() == 1, "no vine without a trellis");
        // posts, and wire that is not enough, then enough
        ItemStack posts = new ItemStack(DrinkCrops.TRELLIS_POST_ITEM.get(), 2);
        use(helper, player, soil, posts);
        ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), 2);
        use(helper, player, soil.above(), wire);
        check(helper, wire.getCount() == 2 && helper.getBlockState(new BlockPos(3, 2, 2)).isAir(), "no other post, nothing strung");
        use(helper, player, new BlockPos(3, 1, 5), posts);
        use(helper, player, soil.above(), wire);
        check(helper, wire.getCount() == 2 && helper.getBlockState(new BlockPos(3, 2, 2)).isAir(), "two lengths do not reach over three blocks");
        wire.setCount(5);
        use(helper, player, soil.above(2), wire); // the post's upper half does as well
        check(helper, wire.getCount() == 2 && helper.getBlockState(new BlockPos(3, 3, 4)).is(wires()), "three lengths strung, two left: " + wire);
        BlockState first = helper.getBlockState(soil.above());
        check(helper, first.getValue(Ties.SOUTH) && !first.getValue(Ties.NORTH) && !first.getValue(Ties.EAST), "the post is tied to them: " + first);
        check(helper, helper.getBlockState(new BlockPos(3, 3, 5)).getValue(Ties.NORTH), "and the other, above too");
        use(helper, player, soil.above(), wire);
        check(helper, wire.getCount() == 2, "strung once, not again");
        // vines of any variety in a row on them, planted by the soil or by the wires
        use(helper, player, new BlockPos(3, 1, 2), new ItemStack(DrinkCrops.CABERNET_SAUVIGNON.cutting().get()));
        use(helper, player, new BlockPos(3, 2, 3), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
        use(helper, player, new BlockPos(3, 3, 4), new ItemStack(DrinkCrops.CHARDONNAY.cutting().get()));
        int z = 2;
        for (DrinkCrops.Variety variety : DrinkCrops.varieties()) {
            BlockState vine = helper.getBlockState(new BlockPos(3, 2, z));
            BlockState top = helper.getBlockState(new BlockPos(3, 3, z));
            check(helper, vine.is(variety.vine().get()) && vine.getValue(GrapevineBlock.AXIS) == Direction.Axis.Z
                    && top.is(variety.vine().get()) && top.getValue(GrapevineBlock.AXIS) == Direction.Axis.Z,
                    variety.id() + " on the wires at " + z + ": " + vine + ", " + top);
            z++;
        }
        check(helper, helper.getBlockState(soil.above()).getValue(Ties.SOUTH), "the post still tied, to the vine on the wires");
        helper.succeed();
    }

    private static void trellisComesDown(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos soil = new BlockPos(1, 1, 3);
        trellis(helper, player, soil, Direction.EAST, 4);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.GRASS_BLOCK);
        use(helper, player, new BlockPos(3, 1, 3), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
        clearDrops(helper);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 3))); // the vine, by its top
        helper.startSequence().thenExecuteAfter(12, () -> {
            check(helper, dropped(helper, DrinkCrops.MERLOT.cutting().get()) == 1, "the cutting comes back");
            for (int x = 2; x <= 5; x++) {
                check(helper, helper.getBlockState(new BlockPos(x, 2, 3)).is(wires()) && helper.getBlockState(new BlockPos(x, 3, 3)).is(wires()),
                        "the wires are there again, all along: " + x);
            }
            check(helper, dropped(helper, DrinkCrops.TRELLIS_WIRE.get()) == 0, "and none fell");
            use(helper, player, new BlockPos(3, 2, 3), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
            clearDrops(helper);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(6, 2, 3))); // the end post, by its foot
        }).thenExecuteAfter(30, () -> {
            check(helper, helper.getBlockState(new BlockPos(6, 3, 3)).isAir(), "the post goes whole");
            check(helper, dropped(helper, DrinkCrops.TRELLIS_POST_ITEM.get()) == 1, "and comes back once");
            check(helper, helper.getBlockState(new BlockPos(5, 2, 3)).isAir() && helper.getBlockState(new BlockPos(4, 3, 3)).isAir(),
                    "its wires come down as far as the vine");
            check(helper, dropped(helper, DrinkCrops.TRELLIS_WIRE.get()) == 2, "a length from each block");
            check(helper, helper.getBlockState(new BlockPos(3, 2, 3)).is(DrinkCrops.MERLOT.vine().get())
                    && helper.getBlockState(new BlockPos(2, 2, 3)).is(wires()), "the vine stands, and the wires behind it");
        }).thenSucceed();
    }

    // ---- tea ----

    private static void tea(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos a = new BlockPos(2, 2, 2);
        BlockPos b = new BlockPos(3, 2, 2);
        helper.setBlock(a.below(), Blocks.PODZOL);
        helper.setBlock(b.below(), Blocks.DIRT);
        use(helper, player, a.below(), new ItemStack(DrinkCrops.TEA_SEEDS.get()));
        use(helper, player, b.below(), new ItemStack(DrinkCrops.TEA_SEEDS.get()));
        check(helper, helper.getBlockState(a).is(DrinkCrops.TEA_BUSH.get()) && helper.getBlockState(b).is(DrinkCrops.TEA_BUSH.get()),
                "tea seeds plant a bush, in podzol or dirt");
        check(helper, !helper.getBlockState(a).getValue(Ties.EAST), "seedlings stand apart");
        check(helper, helper.getBlockState(a).getCollisionShape(helper.getLevel(), helper.absolutePos(a)).isEmpty(), "a seedling is stepped over");
        RandomSource random = RandomSource.create(5);
        for (int i = 0; i < 2000 && helper.getBlockState(a).getValue(TeaBushBlock.AGE) < TeaBushBlock.GROWN; i++) {
            helper.getBlockState(a).randomTick(helper.getLevel(), helper.absolutePos(a), random);
        }
        check(helper, helper.getBlockState(a).getValue(TeaBushBlock.AGE) == TeaBushBlock.GROWN, "random ticks grow it");
        check(helper, !helper.getBlockState(a).getValue(Ties.EAST), "a grown bush beside a young one is not yet a hedge");
        boneMeal(helper, b);
        check(helper, helper.getBlockState(b).getValue(TeaBushBlock.AGE) == TeaBushBlock.FLUSHING, "bone meal brings it to flush");
        check(helper, helper.getBlockState(a).getValue(Ties.EAST) && helper.getBlockState(b).getValue(Ties.WEST),
                "grown side by side, the two are one hedge");
        check(helper, !helper.getBlockState(a).getCollisionShape(helper.getLevel(), helper.absolutePos(a)).isEmpty(), "a grown hedge is walked round");
        var grown = DrinkCrops.TEA_BUSH.get().defaultBlockState().setValue(TeaBushBlock.AGE, TeaBushBlock.GROWN);
        var cornerNE = net.minecraft.world.phys.shapes.Shapes.box(15 / 16.0, 0, 0, 1, 13 / 16.0, 1 / 16.0);
        var and = net.minecraft.world.phys.shapes.BooleanOp.AND;
        check(helper, net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
                        grown.setValue(Ties.NORTH, true).setValue(Ties.EAST, true).getShape(helper.getLevel(), BlockPos.ZERO), cornerNE, and)
                && !net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
                        grown.setValue(Ties.NORTH, true).getShape(helper.getLevel(), BlockPos.ZERO), cornerNE, and),
                "the corner between two joined arms is in the outline, as the model fills it; with one arm it is not");
        clearDrops(helper);
        use(helper, player, b, ItemStack.EMPTY);
        int shoots = dropped(helper, DrinkCrops.TEA_LEAVES.get());
        check(helper, shoots >= 2 && shoots <= 3, "plucking the flush gives two or three tea leaves: " + shoots);
        check(helper, helper.getBlockState(b).getValue(TeaBushBlock.AGE) == TeaBushBlock.GROWN && helper.getBlockState(b).getValue(Ties.WEST),
                "the bush stays, grown, still in its hedge");
        use(helper, player, b, ItemStack.EMPTY);
        check(helper, dropped(helper, DrinkCrops.TEA_LEAVES.get()) == shoots, "nothing more till it flushes again");
        helper.succeed();
    }

    // ---- coffee ----

    /** Set as Nookworks' Planter sets a plant of two halves: a seedling is one block tall all the same, and grows on. */
    private static void plantedByMachine(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.GRASS_BLOCK);
        net.minecraft.world.level.block.DoublePlantBlock.placeAt(helper.getLevel(), DrinkCrops.COFFEE_SHRUB.get().defaultBlockState(), helper.absolutePos(at), 3);
        check(helper, helper.getBlockState(at).is(DrinkCrops.COFFEE_SHRUB.get()) && helper.getBlockState(at.above()).isAir(),
                "a seedling with nothing over it: " + helper.getBlockState(at) + ", " + helper.getBlockState(at.above()));
        for (int i = 0; i < 2; i++) {
            check(helper, DrinkCrops.COFFEE_SHRUB.get().grow(helper.getLevel(), helper.absolutePos(at), helper.getBlockState(at)), "it grows");
        }
        check(helper, helper.getBlockState(at.above()).is(DrinkCrops.COFFEE_SHRUB.get()), "and then its upper half is there: " + helper.getBlockState(at.above()));
        helper.succeed();
    }

    private static void coffee(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos lower = new BlockPos(2, 2, 2);
        BlockPos upper = lower.above();
        helper.setBlock(lower.below(), Blocks.ROOTED_DIRT);
        use(helper, player, lower.below(), new ItemStack(DrinkCrops.COFFEE_SEEDLING.get()));
        check(helper, helper.getBlockState(lower).is(DrinkCrops.COFFEE_SHRUB.get()) && helper.getBlockState(upper).isAir(),
                "a seedling is planted, one block tall");
        RandomSource random = RandomSource.create(3);
        for (int i = 0; i < 2000 && age(helper, lower) < 2; i++) {
            helper.getBlockState(lower).randomTick(helper.getLevel(), helper.absolutePos(lower), random);
        }
        check(helper, age(helper, lower) == 2 && helper.getBlockState(upper).is(DrinkCrops.COFFEE_SHRUB.get())
                && helper.getBlockState(upper).getValue(TallPerennialBlock.HALF) == DoubleBlockHalf.UPPER, "grown, it reaches into the block above");
        // a shrub with no room above waits for it
        BlockPos crowded = new BlockPos(5, 2, 5);
        helper.setBlock(crowded.below(), Blocks.DIRT);
        helper.setBlock(crowded, DrinkCrops.COFFEE_SHRUB.get().defaultBlockState().setValue(TallPerennialBlock.AGE, 1));
        helper.setBlock(crowded.above(), Blocks.STONE);
        check(helper, boneMeal(helper, crowded) == 0 && age(helper, crowded) == 1, "with no room above it does not grow on");
        // a grown shrub whose top half went without it being told (stone set there, no update): it does not grow over it
        BlockPos topless = new BlockPos(5, 2, 2);
        helper.setBlock(topless.below(), Blocks.DIRT);
        helper.setBlock(topless, DrinkCrops.COFFEE_SHRUB.get().defaultBlockState().setValue(TallPerennialBlock.AGE, 2));
        helper.setBlock(topless.above(), DrinkCrops.COFFEE_SHRUB.get().defaultBlockState().setValue(TallPerennialBlock.AGE, 2)
                .setValue(TallPerennialBlock.HALF, DoubleBlockHalf.UPPER));
        helper.getLevel().setBlock(helper.absolutePos(topless.above()), Blocks.STONE.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        ((TallPerennialBlock) DrinkCrops.COFFEE_SHRUB.get()).grow(helper.getLevel(), helper.absolutePos(topless), helper.getBlockState(topless));
        check(helper, helper.getBlockState(topless.above()).is(Blocks.STONE), "the stone where its top was stays: " + helper.getBlockState(topless.above()));
        boneMeal(helper, lower);
        check(helper, age(helper, lower) == TallPerennialBlock.RIPE && age(helper, upper) == TallPerennialBlock.RIPE, "it flowers, sets and ripens");
        clearDrops(helper);
        use(helper, player, upper, ItemStack.EMPTY);
        int cherries = dropped(helper, DrinkCrops.COFFEE_CHERRIES.get());
        check(helper, cherries >= 3 && cherries <= 5, "picked, three to five coffee cherries: " + cherries);
        check(helper, age(helper, lower) == DrinkCrops.COFFEE_GROWTH.restAge() && helper.getBlockState(upper).is(DrinkCrops.COFFEE_SHRUB.get()),
                "the shrub stays, two blocks tall");
        helper.succeed();
    }

    // ---- broken ----

    private static void perennialDrops(GameTestHelper helper) {
        record Case(Block block, ItemLike planting, ItemLike harvest, int grown) {}
        List<Case> cases = new ArrayList<>(List.of(
                new Case(DrinkCrops.HOP_BINE.get(), DrinkCrops.HOP_RHIZOME.get(), DrinkCrops.HOPS.get(), 3),
                new Case(DrinkCrops.COFFEE_SHRUB.get(), DrinkCrops.COFFEE_SEEDLING.get(), DrinkCrops.COFFEE_CHERRIES.get(), 2)));
        for (var v : DrinkCrops.varieties()) {
            cases.add(new Case(v.vine().get(), v.cutting().get(), v.grapes().get(), 3));
        }
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.FARMLAND);
        for (Case c : cases) {
            String name = BuiltInRegistries.BLOCK.getKey(c.block()).getPath();
            for (int age = 0; age <= TallPerennialBlock.RIPE; age++) {
                BlockState lower = c.block().defaultBlockState().setValue(TallPerennialBlock.AGE, age);
                helper.setBlock(at, lower);
                List<ItemStack> drops = drops(helper, at);
                int want = age >= c.grown() ? 2 : 1;
                check(helper, count(drops, c.planting()) == want, name + " age " + age + ": " + want + " of what it was planted from: " + drops);
                check(helper, (count(drops, c.harvest()) > 0) == (age == TallPerennialBlock.RIPE), name + " age " + age + ": its harvest only ripe");
                helper.setBlock(at, lower.setValue(TallPerennialBlock.HALF, DoubleBlockHalf.UPPER));
                check(helper, drops(helper, at).isEmpty(), name + ": the upper half drops nothing of its own");
                helper.setBlock(at, Blocks.AIR);
            }
        }
        // the tea bush
        for (int age = 0; age <= TeaBushBlock.FLUSHING; age++) {
            helper.setBlock(at, DrinkCrops.TEA_BUSH.get().defaultBlockState().setValue(TeaBushBlock.AGE, age));
            List<ItemStack> drops = drops(helper, at);
            check(helper, count(drops, DrinkCrops.TEA_SEEDS.get()) == (age >= TeaBushBlock.GROWN ? 2 : 1)
                    && (count(drops, DrinkCrops.TEA_LEAVES.get()) > 0) == (age == TeaBushBlock.FLUSHING), "tea bush age " + age + ": " + drops);
        }
        // broken from the top by a player, a two-block plant still drops from its lower half
        ServerPlayer player = player(helper);
        helper.setBlock(at, Blocks.AIR);
        use(helper, player, at.below(), new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        use(helper, player, at.below(), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        clearDrops(helper);
        player.gameMode.destroyBlock(helper.absolutePos(at.above()));
        check(helper, helper.getBlockState(at).isAir() && helper.getBlockState(at.above()).isAir(), "broken from the top, both halves go");
        check(helper, dropped(helper, DrinkCrops.HOP_RHIZOME.get()) == 1, "and the rhizome comes back once");
        helper.succeed();
    }

    // ---- the cork oak ----

    private static void corkOakTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        for (var key : List.of(DrinkCrops.CORK_OAK_TREE, DrinkCrops.CORK_OAK_TREE_SPREADING)) {
            check(helper, features.get(key).isPresent(), key.identifier() + " loads");
            check(helper, level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).listElements()
                    .noneMatch(placed -> placed.value().feature().is(key)), "nothing places " + key.identifier() + " in the world");
        }
        BlockPos sapling = new BlockPos(3, 1, 3);
        // the trees each shape grows, written for tools/render_trees.py (the contact sheet of the tree)
        StringBuilder shapes = new StringBuilder();
        int seed = 0;
        for (var key : List.of(DrinkCrops.CORK_OAK_TREE, DrinkCrops.CORK_OAK_TREE_SPREADING)) {
            Feature feature = features.getOrThrow(key).value();
            for (int n = 0; n < 4; n++) {
                helper.setBlock(sapling.below(), Blocks.DIRT);
                helper.setBlock(sapling, Blocks.AIR);
                boolean placed = feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(++seed), helper.absolutePos(sapling));
                check(helper, placed, key.identifier() + " grows in the open (seed " + seed + ")");
                shapes.append("tree ").append(key.identifier().getPath()).append(' ').append(seed).append('\n');
                int[] grown = clearTree(helper, sapling, shapes);
                check(helper, grown[0] >= 6 && grown[1] >= 40, key.identifier() + " grew a whole tree: " + grown[0] + " logs, " + grown[1] + " leaves");
            }
        }
        try {
            Files.writeString(Path.of("nookcask_tree_shapes.txt"), shapes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // and the sapling itself, on dirt: a cork oak of its logs (part of a living tree) and leaves
        helper.setBlock(sapling.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(sapling, DrinkCrops.CORK_OAK_SAPLING.get());
        SaplingBlock block = DrinkCrops.CORK_OAK_SAPLING.get();
        RandomSource random = RandomSource.create(42);
        for (int i = 0; i < 2 && helper.getBlockState(sapling).is(block); i++) {
            block.advanceTree(level, helper.absolutePos(sapling), helper.getBlockState(sapling), random);
        }
        BlockState trunk = helper.getBlockState(sapling);
        check(helper, trunk.is(DrinkCrops.CORK_OAK_LOG.get()) && trunk.getValue(CorkOakLogBlock.LIVING), "the sapling grew into a living cork oak: " + trunk);
        check(helper, helper.getBlockState(sapling.below()).is(Blocks.DIRT), "the grass under its trunk turned to dirt, as under any tree");
        int[] counts = clearTree(helper, sapling, null);
        check(helper, counts[0] >= 4 && counts[1] >= 20, "a tree of its logs and leaves: " + counts[0] + " logs, " + counts[1] + " leaves");
        // a potted sapling, as vanilla's
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.FLOWER_POT);
        ServerPlayer player = player(helper);
        BlockPos pot = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkCrops.CORK_OAK_SAPLING_ITEM.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pot), Direction.UP, pot, false));
        check(helper, helper.getBlockState(new BlockPos(1, 1, 1)).is(DrinkCrops.POTTED_CORK_OAK_SAPLING.get()), "a flower pot takes the sapling");
        helper.succeed();
    }

    /** Takes away the tree grown at {@code base}, noting each block in {@code shapes} if given; its log and leaf counts. */
    private static int[] clearTree(GameTestHelper helper, BlockPos base, StringBuilder shapes) {
        int logs = 0;
        int leaves = 0;
        BlockPos origin = helper.absolutePos(base);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, 0, -8), origin.offset(8, 16, 8))) {
            BlockState state = helper.getLevel().getBlockState(pos);
            boolean log = state.is(DrinkCrops.CORK_OAK_LOG.get());
            boolean leaf = state.is(DrinkCrops.CORK_OAK_LEAVES.get());
            if (!log && !leaf) {
                continue;
            }
            if (shapes != null) {
                shapes.append(log ? "log " : "leaves ").append(pos.getX() - origin.getX()).append(' ').append(pos.getY() - origin.getY())
                        .append(' ').append(pos.getZ() - origin.getZ()).append(log ? " " + state.getValue(RotatedPillarBlock.AXIS).getName() : "")
                        .append('\n');
            }
            logs += log ? 1 : 0;
            leaves += leaf ? 1 : 0;
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return new int[] {logs, leaves};
    }

    private static void corkStrip(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.STONE);
        // a living tree's log, lying east-west
        helper.setBlock(at, DrinkCrops.CORK_OAK_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)
                .setValue(CorkOakLogBlock.LIVING, true));
        clearDrops(helper);
        strip(helper, player, at);
        BlockState stripped = helper.getBlockState(at);
        check(helper, stripped.is(DrinkCrops.STRIPPED_CORK_OAK_LOG.get()) && stripped.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X
                && stripped.getValue(CorkOakLogBlock.LIVING) && stripped.getValue(StrippedCorkOakLogBlock.REGROWTH) == 0,
                "an axe strips the cork, keeping how it lies and that it lives: " + stripped);
        check(helper, dropped(helper, DrinkCrops.CORK_BARK.get()) == 2, "two pieces of cork bark come off");
        check(helper, player.getMainHandItem().getDamageValue() == 1, "the axe wears as for any strip");
        strip(helper, player, at);
        check(helper, dropped(helper, DrinkCrops.CORK_BARK.get()) == 2, "a stripped log has no more to give");
        // the bark grows back, in steps, on random ticks
        check(helper, stripped.isRandomlyTicking(), "a living tree's stripped log grows");
        RandomSource random = RandomSource.create(9);
        Set<Integer> seen = new HashSet<>();
        int ticks = 0;
        while (helper.getBlockState(at).is(DrinkCrops.STRIPPED_CORK_OAK_LOG.get()) && ticks < 1000) {
            seen.add(helper.getBlockState(at).getValue(StrippedCorkOakLogBlock.REGROWTH));
            helper.getBlockState(at).randomTick(helper.getLevel(), helper.absolutePos(at), random);
            ticks++;
        }
        BlockState regrown = helper.getBlockState(at);
        check(helper, regrown.is(DrinkCrops.CORK_OAK_LOG.get()) && regrown.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X
                && regrown.getValue(CorkOakLogBlock.LIVING), "its bark grows back, the log as it was: " + regrown);
        check(helper, seen.size() == 3, "through three looks, fresh red to new cork: " + seen);
        check(helper, ticks > 20, "not at once: " + ticks + " random ticks");
        // a log cut and set again: stripped once, never regrows
        helper.setBlock(at, DrinkCrops.CORK_OAK_LOG.get().defaultBlockState());
        clearDrops(helper);
        strip(helper, player, at);
        check(helper, dropped(helper, DrinkCrops.CORK_BARK.get()) == 2 && !helper.getBlockState(at).isRandomlyTicking(),
                "a felled log gives its cork once and grows none back");
        // the wood too
        helper.setBlock(at, DrinkCrops.CORK_OAK_WOOD.get());
        clearDrops(helper);
        strip(helper, player, at);
        check(helper, helper.getBlockState(at).is(DrinkCrops.STRIPPED_CORK_OAK_WOOD.get()) && dropped(helper, DrinkCrops.CORK_BARK.get()) == 2,
                "cork oak wood strips the same");
        helper.succeed();
    }

    private static void strip(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        if (!player.getMainHandItem().is(Items.IRON_AXE)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        }
        BlockPos abs = helper.absolutePos(at);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0, 0.5), Direction.SOUTH, abs, false)));
    }

    private static void leaves(GameTestHelper helper) {
        BlockPos log = new BlockPos(1, 1, 1);
        helper.setBlock(log, DrinkCrops.CORK_OAK_LOG.get());
        helper.setBlock(log.above(), DrinkCrops.CORK_OAK_LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 7));
        helper.getBlockState(log.above()).tick(helper.getLevel(), helper.absolutePos(log.above()), helper.getLevel().getRandom());
        check(helper, helper.getBlockState(log.above()).getValue(LeavesBlock.DISTANCE) == 1, "leaves by a cork oak log hold on");
        BlockPos alone = new BlockPos(5, 3, 5);
        helper.setBlock(alone, DrinkCrops.CORK_OAK_LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 7));
        helper.getBlockState(alone).randomTick(helper.getLevel(), helper.absolutePos(alone), helper.getLevel().getRandom());
        check(helper, helper.getBlockState(alone).isAir(), "far from any, they decay as an oak's");
        BlockPos placed = new BlockPos(5, 5, 5);
        helper.setBlock(placed, DrinkCrops.CORK_OAK_LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 7)
                .setValue(LeavesBlock.PERSISTENT, true));
        helper.getBlockState(placed).randomTick(helper.getLevel(), helper.absolutePos(placed), helper.getLevel().getRandom());
        check(helper, helper.getBlockState(placed).is(DrinkCrops.CORK_OAK_LEAVES.get()), "a player's leaves stay");
        helper.succeed();
    }

    // ---- the Sifter ----

    /** Each sifting table we add to, rolled through the server (so the loot modifiers apply) with a fixed seed. */
    private static void sifting(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        record Find(String table, Map<Item, double[]> ours) {}
        List<Find> finds = List.of(
                new Find("sifting/minecraft/dirt", Map.of(DrinkCrops.BARLEY_SEEDS.get(), new double[] {0.01, 1.5}, DrinkCrops.HOP_RHIZOME.get(), new double[] {0.005, 1})),
                new Find("sifting_fine/minecraft/dirt", Map.of(DrinkCrops.BARLEY_SEEDS.get(), new double[] {0.015, 1.5}, DrinkCrops.HOP_RHIZOME.get(), new double[] {0.008, 1})),
                new Find("sifting/minecraft/coarse_dirt", Map.of(DrinkCrops.CABERNET_SAUVIGNON.cutting().get(), new double[] {0.012, 1},
                        DrinkCrops.MERLOT.cutting().get(), new double[] {0.012, 1}, DrinkCrops.CHARDONNAY.cutting().get(), new double[] {0.012, 1})),
                new Find("sifting_fine/minecraft/coarse_dirt", Map.of(DrinkCrops.CABERNET_SAUVIGNON.cutting().get(), new double[] {0.018, 1},
                        DrinkCrops.MERLOT.cutting().get(), new double[] {0.018, 1}, DrinkCrops.CHARDONNAY.cutting().get(), new double[] {0.018, 1})),
                new Find("sifting/minecraft/podzol", Map.of(DrinkCrops.TEA_SEEDS.get(), new double[] {0.008, 1.5}, DrinkCrops.CORK_OAK_SAPLING_ITEM.get(), new double[] {0.012, 1})),
                new Find("sifting/minecraft/rooted_dirt", Map.of(DrinkCrops.COFFEE_SEEDLING.get(), new double[] {0.006, 1})),
                new Find("sifting_fine/minecraft/rooted_dirt", Map.of(DrinkCrops.COFFEE_SEEDLING.get(), new double[] {0.009, 1})),
                new Find("sifting/minecraft/mud", Map.of(DrinkCrops.PEAT.get(), new double[] {0.06, 1.5})),
                new Find("sifting_fine/minecraft/mud", Map.of(DrinkCrops.PEAT.get(), new double[] {0.06, 1.5})));
        int rolls = 40_000; // the rarest finds, 5 in 1,000, come some 200 times
        for (Find find : finds) {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("nookworks", find.table()));
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            check(helper, table != LootTable.EMPTY, find.table() + ": Nookworks' table is there");
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(3, 1, 3)))
                    .create(LootContextParamSets.CHEST);
            RandomSource random = RandomSource.create(find.table().hashCode());
            Map<Item, Integer> got = new HashMap<>();
            int theirs = 0;
            for (int i = 0; i < rolls; i++) {
                for (ItemStack stack : table.getRandomItems(params, random)) {
                    if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(NookCask.MODID)) {
                        got.merge(stack.getItem(), stack.getCount(), Integer::sum);
                    } else {
                        theirs += stack.getCount();
                    }
                }
            }
            int ours = 0;
            for (var want : find.ours().entrySet()) {
                double expected = rolls * want.getValue()[0] * want.getValue()[1];
                int n = got.getOrDefault(want.getKey(), 0);
                ours += n;
                check(helper, n > expected * 0.7 && n < expected * 1.3, find.table() + ": about " + (int) expected + " "
                        + BuiltInRegistries.ITEM.getKey(want.getKey()).getPath() + " in " + rolls + " blocks, got " + n);
            }
            check(helper, got.keySet().equals(find.ours().keySet()), find.table() + ": only these of ours: " + got.keySet());
            check(helper, theirs > ours * 3, find.table() + ": Nookworks' own finds still make most of it (" + theirs + " to our " + ours + ")");
        }
        helper.succeed();
    }

    // ---- tags, fuel, compost, the trader ----

    private static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.parse(id));
    }

    private static void tags(GameTestHelper helper) {
        Map<String, List<Supplier<? extends ItemLike>>> expected = new HashMap<>();
        expected.put("c:seeds/barley", List.of(DrinkCrops.BARLEY_SEEDS));
        expected.put("c:seeds", List.of(DrinkCrops.BARLEY_SEEDS));
        expected.put("c:crops/barley", List.of(DrinkCrops.BARLEY_GRAIN));
        expected.put("c:crops/hops", List.of(DrinkCrops.HOPS));
        expected.put("c:crops", List.of(DrinkCrops.BARLEY_GRAIN, DrinkCrops.HOPS, DrinkCrops.CABERNET_SAUVIGNON.grapes(), DrinkCrops.MERLOT.grapes(),
                DrinkCrops.CHARDONNAY.grapes()));
        expected.put("nookcask:red_grapes", List.of(DrinkCrops.CABERNET_SAUVIGNON.grapes(), DrinkCrops.MERLOT.grapes()));
        expected.put("nookcask:white_grapes", List.of(DrinkCrops.CHARDONNAY.grapes()));
        expected.put("nookcask:grapes", List.of(DrinkCrops.CABERNET_SAUVIGNON.grapes(), DrinkCrops.MERLOT.grapes(), DrinkCrops.CHARDONNAY.grapes()));
        expected.put("nookcask:tea_leaves", List.of(DrinkCrops.TEA_LEAVES));
        expected.put("nookcask:coffee_cherries", List.of(DrinkCrops.COFFEE_CHERRIES));
        expected.put("nookcask:cork_bark", List.of(DrinkCrops.CORK_BARK));
        expected.put("nookcask:peat", List.of(DrinkCrops.PEAT));
        expected.put("minecraft:logs_that_burn", List.of(DrinkCrops.CORK_OAK_LOG_ITEM, DrinkCrops.CORK_OAK_WOOD_ITEM,
                DrinkCrops.STRIPPED_CORK_OAK_LOG_ITEM, DrinkCrops.STRIPPED_CORK_OAK_WOOD_ITEM));
        expected.put("minecraft:leaves", List.of(DrinkCrops.CORK_OAK_LEAVES_ITEM));
        expected.put("minecraft:saplings", List.of(DrinkCrops.CORK_OAK_SAPLING_ITEM));
        for (var e : expected.entrySet()) {
            TagKey<Item> tag = itemTag(e.getKey());
            for (var item : e.getValue()) {
                check(helper, new ItemStack(item.get()).is(tag), e.getKey() + " holds " + BuiltInRegistries.ITEM.getKey(item.get().asItem()));
            }
        }
        // exact where the machines rely on it: the reds are the reds and no more
        check(helper, !new ItemStack(DrinkCrops.CHARDONNAY.grapes().get()).is(itemTag("nookcask:red_grapes")), "Chardonnay is no red");
        check(helper, countTag(itemTag("nookcask:grapes")) == 3 && countTag(itemTag("nookcask:red_grapes")) == 2, "three grapes in all, two red");
        // blocks: logs keep leaves alive, the crops keep farmland moist
        check(helper, DrinkCrops.STRIPPED_CORK_OAK_LOG.get().defaultBlockState().is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY), "a stripped log still holds its leaves");
        check(helper, DrinkCrops.BARLEY.get().defaultBlockState().is(BlockTags.CROPS), "barley is a crop");
        check(helper, DrinkCrops.HOP_BINE.get().defaultBlockState().is(BlockTags.MAINTAINS_FARMLAND)
                && DrinkCrops.HOP_POLE.get().defaultBlockState().is(BlockTags.MAINTAINS_FARMLAND), "a hop bine, and its pole, keep their farmland");
        check(helper, new ItemStack(DrinkCrops.BARLEY_SEEDS.get()).is(ItemTags.CHICKEN_FOOD), "chickens eat barley seed");
        helper.succeed();
    }

    /**
     * A farmer harvests ripe barley as it harvests wheat (a CropBlock at its last age), and replants it: barley seeds are
     * in vanilla's #minecraft:villager_plantable_seeds, so a villager picks them up (#minecraft:villager_picks_up holds
     * that tag), counts them as farm seeds, and plants their block - young barley - in empty farmland (HarvestFarmland).
     */
    private static void farmersReplant(GameTestHelper helper) {
        ItemStack seeds = new ItemStack(DrinkCrops.BARLEY_SEEDS.get());
        check(helper, seeds.is(ItemTags.VILLAGER_PLANTABLE_SEEDS), "barley seeds are seeds a villager plants");
        check(helper, seeds.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock crop
                && item.getBlock().defaultBlockState().equals(crop.getStateForAge(0)), "what it plants is young barley");
        check(helper, DrinkCrops.BARLEY.get().isMaxAge(DrinkCrops.BARLEY.get().getStateForAge(DrinkCrops.BARLEY.get().getMaxAge())),
                "and what it harvests is ripe barley");
        Villager farmer = helper.spawn(EntityTypes.VILLAGER, new BlockPos(3, 1, 3));
        check(helper, farmer.wantsToPickUp(helper.getLevel(), seeds), "a villager picks barley seeds up");
        check(helper, !farmer.hasFarmSeeds(), "a villager with nothing has no farm seeds");
        farmer.getInventory().addItem(seeds.copy());
        check(helper, farmer.hasFarmSeeds(), "with barley seeds it has farm seeds to sow");
        helper.succeed();
    }

    private static int countTag(TagKey<Item> tag) {
        int n = 0;
        for (var ignored : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            n++;
        }
        return n;
    }

    private static void fuelAndCompost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, Blocks.FURNACE);
        helper.setBlock(at.east(), Blocks.BLAST_FURNACE);
        int peat = burnTime(helper, at, DrinkCrops.PEAT.get());
        int coal = burnTime(helper, at, Items.COAL);
        check(helper, peat == 1200 && coal == 1600, "peat burns 1,200 ticks in a furnace, coal 1,600: " + peat + ", " + coal);
        check(helper, burnTime(helper, at.east(), DrinkCrops.PEAT.get()) == 600, "half that in a blast furnace, as coal");
        check(helper, burnTime(helper, at, DrinkCrops.CORK_OAK_LOG_ITEM.get()) == 300, "the logs burn as logs");
        for (var item : DrinkCrops.tabItems()) {
            ItemStack stack = new ItemStack(item.get());
            if (item == DrinkCrops.TRELLIS_POST_ITEM || item == DrinkCrops.TRELLIS_WIRE || item == DrinkCrops.HOP_POLE_ITEM) {
                continue; // no plants
            }
            boolean wood = stack.is(itemTag("minecraft:logs_that_burn")) || stack.is(DrinkCrops.CORK_BARK.get()) || stack.is(DrinkCrops.PEAT.get());
            check(helper, wood || stack.has(DataComponents.COMPOSTABLE), BuiltInRegistries.ITEM.getKey(stack.getItem()) + " composts");
        }
        check(helper, !new ItemStack(DrinkCrops.PEAT.get()).has(DataComponents.COMPOSTABLE), "peat is no compost");
        // a time of a mod's own is not known on a client: JEI shows such a fuel no use at all
        for (Item item : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("nookcask") && item.components().get(DataComponents.COOKING_FUEL) instanceof CookingFuel fuel) {
                check(helper, fuel.burnTime() instanceof ResolvableInt.Constant || fuel.burnTime() instanceof ResolvableInt.Reference named
                        && named.key().identifier().getNamespace().equals("minecraft"), BuiltInRegistries.ITEM.getKey(item) + " burns for a time a client knows: " + fuel);
            }
        }
        helper.succeed();
    }

    private static int burnTime(GameTestHelper helper, BlockPos furnace, Item fuel) {
        var entity = helper.getBlockEntity(furnace, AbstractFurnaceBlockEntity.class);
        try {
            var method = AbstractFurnaceBlockEntity.class.getDeclaredMethod("getBurnDuration", ServerLevel.class, ItemStack.class);
            method.setAccessible(true);
            return (int) method.invoke(entity, helper.getLevel(), new ItemStack(fuel));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void trader(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var trades = level.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE);
        var ours = trades.get(ResourceKey.create(Registries.VILLAGER_TRADE, NookCask.id("wandering_trader/drink_plants")));
        check(helper, ours.isPresent(), "the trade loads");
        TagKey<VillagerTrade> uncommon = TagKey.create(Registries.VILLAGER_TRADE, Identifier.withDefaultNamespace("wandering_trader/uncommon"));
        check(helper, ours.get().is(uncommon), "among the trader's uncommon offers, so never more than one");
        var trader = new WanderingTrader(EntityTypes.WANDERING_TRADER, level);
        trader.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        var context = new LootContext.Builder(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, trader.position())
                .withParameter(LootContextParams.THIS_ENTITY, trader)
                .withParameter(LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED, Unit.INSTANCE)
                .create(LootContextParamSets.VILLAGER_TRADE)).create(Optional.empty());
        Set<Item> seen = new HashSet<>();
        for (int i = 0; i < 120; i++) {
            var offer = ours.get().value().getOffer(context);
            check(helper, offer != null, "an offer");
            ItemStack result = offer.getResult();
            check(helper, BuiltInRegistries.ITEM.getKey(result.getItem()).getNamespace().equals(NookCask.MODID), "a plant of ours: " + result);
            check(helper, offer.getBaseCostA().is(Items.EMERALD), "for emeralds");
            seen.add(result.getItem());
        }
        check(helper, seen.size() >= 6, "not always the same: " + seen);
        helper.succeed();
    }

    /** Post, vine, post: one post taken down, then the vine. */
    private static void looseVine(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        trellis(helper, player, new BlockPos(1, 1, 3), Direction.EAST, 1);
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.GRASS_BLOCK);
        use(helper, player, new BlockPos(2, 1, 3), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
        BlockPos vine = new BlockPos(2, 2, 3);
        check(helper, helper.getBlockState(vine).is(DrinkCrops.MERLOT.vine().get()), "a vine under the wire: " + helper.getBlockState(vine));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3))); // the post, by its foot
        helper.startSequence().thenExecuteAfter(12, () -> {
            check(helper, helper.getBlockState(vine).is(DrinkCrops.MERLOT.vine().get()), "the vine stands on: " + helper.getBlockState(vine));
            clearDrops(helper);
            player.gameMode.destroyBlock(helper.absolutePos(vine));
        }).thenExecuteAfter(20, () -> {
            check(helper, helper.getBlockState(vine).isAir() && helper.getBlockState(vine.above()).isAir(), "nothing hangs there with one post");
            int wire = dropped(helper, DrinkCrops.TRELLIS_WIRE.get());
            check(helper, wire == 1, "its length of wire comes back: " + wire);
        }).thenSucceed();
    }

    /** A bine on its pole, and the farmland under them dug away. */
    private static void poleWithItsSoil(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos soil = new BlockPos(2, 1, 2);
        helper.setBlock(soil, Blocks.FARMLAND);
        use(helper, player, soil, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        use(helper, player, soil.above(2), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(soil.above()).is(DrinkCrops.HOP_BINE.get()), "a bine on its pole: " + helper.getBlockState(soil.above()));
        clearDrops(helper);
        player.gameMode.destroyBlock(helper.absolutePos(soil));
        helper.startSequence().thenExecuteAfter(20, () -> {
            check(helper, helper.getBlockState(soil.above()).isAir() && helper.getBlockState(soil.above(2)).isAir(), "with no soil the bine goes");
            int rhizomes = dropped(helper, DrinkCrops.HOP_RHIZOME.get());
            int poles = dropped(helper, DrinkCrops.HOP_POLE_ITEM.get());
            check(helper, rhizomes == 1 && poles == 1, "the rhizome and the pole come back: " + rhizomes + " and " + poles);
        }).thenSucceed();
    }

    /**
     * B4 (S2): two vines side by side between standing posts, the soil under both dug in one tick, as Nookworks' hammer with
     * Earthmover does it, or an explosion: neither finds the other's wires to hold its own, yet no length of wire is lost.
     */
    private static void vinesTogether(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        trellis(helper, player, new BlockPos(1, 1, 3), Direction.EAST, 2);
        for (int x = 2; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 3), Blocks.GRASS_BLOCK);
            use(helper, player, new BlockPos(x, 1, 3), new ItemStack(DrinkCrops.MERLOT.cutting().get()));
            check(helper, helper.getBlockState(new BlockPos(x, 2, 3)).is(DrinkCrops.MERLOT.vine().get()), "a vine at " + x);
        }
        clearDrops(helper);
        for (int x = 2; x <= 3; x++) {
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(x, 1, 3)), true);
        }
        helper.startSequence().thenExecuteAfter(20, () -> {
            int strung = 0;
            for (int x = 2; x <= 3; x++) {
                strung += helper.getBlockState(new BlockPos(x, 2, 3)).is(wires()) ? 1 : 0;
            }
            int fallen = dropped(helper, DrinkCrops.TRELLIS_WIRE.get());
            check(helper, strung + fallen == 2, "two lengths of wire: " + strung + " still strung, " + fallen + " on the ground");
        }).thenSucceed();
    }

    /** Two hop poles side by side on farmland, at x 2 and 3 along z 3, a length of wire strung between them. */
    private static void tiedPoles(GameTestHelper helper, ServerPlayer player) {
        for (int x = 2; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 3), Blocks.FARMLAND);
            use(helper, player, new BlockPos(x, 1, 3), new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
            check(helper, helper.getBlockState(new BlockPos(x, 2, 3)).is(DrinkCrops.HOP_POLE.get()), "a pole at " + x);
        }
        ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get());
        use(helper, player, new BlockPos(2, 3, 3), wire);
        check(helper, wire.isEmpty() && helper.getBlockState(new BlockPos(2, 3, 3)).getValue(Ties.EAST)
                && helper.getBlockState(new BlockPos(3, 3, 3)).getValue(Ties.WEST), "a length of wire strung between them");
    }

    /** B5 and B6 (S2): two bines on tied poles, the farmland under both dug in one tick: both poles come back, and the wire, once. */
    private static void binesTogether(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        tiedPoles(helper, player);
        for (int x = 2; x <= 3; x++) {
            use(helper, player, new BlockPos(x, 3, 3), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
            check(helper, helper.getBlockState(new BlockPos(x, 2, 3)).is(DrinkCrops.HOP_BINE.get()), "a bine at " + x);
        }
        clearDrops(helper);
        for (int x = 2; x <= 3; x++) {
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(x, 1, 3)), true);
        }
        helper.startSequence().thenExecuteAfter(20, () -> {
            int poles = dropped(helper, DrinkCrops.HOP_POLE_ITEM.get());
            int wire = dropped(helper, DrinkCrops.TRELLIS_WIRE.get());
            check(helper, poles == 2 && wire == 1, "two poles and one length of wire were set up; back came " + poles + " and " + wire);
        }).thenSucceed();
    }

    /** A pole felled and a rhizome planted on the one beside it in the same tick: the wire between them falls, once. */
    private static void plantedAsThePoleGoes(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        tiedPoles(helper, player);
        clearDrops(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)), true);
        use(helper, player, new BlockPos(2, 3, 3), new ItemStack(DrinkCrops.HOP_RHIZOME.get()));
        check(helper, helper.getBlockState(new BlockPos(2, 2, 3)).is(DrinkCrops.HOP_BINE.get()), "a bine at the other");
        helper.startSequence().thenExecuteAfter(20, () -> {
            int wire = dropped(helper, DrinkCrops.TRELLIS_WIRE.get());
            check(helper, wire == 1 && !helper.getBlockState(new BlockPos(2, 3, 3)).getValue(Ties.EAST), "one length of wire was strung; back came " + wire);
        }).thenSucceed();
    }

    /** B6 (S3): two tied poles felled in the same tick: the wire between them falls, once. */
    private static void polesTogether(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        tiedPoles(helper, player);
        clearDrops(helper);
        for (int x = 2; x <= 3; x++) {
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(x, 2, 3)), true);
        }
        helper.startSequence().thenExecuteAfter(20, () -> {
            int poles = dropped(helper, DrinkCrops.HOP_POLE_ITEM.get());
            int wire = dropped(helper, DrinkCrops.TRELLIS_WIRE.get());
            check(helper, poles == 2 && wire == 1, "two poles and one length of wire were set up; back came " + poles + " and " + wire);
        }).thenSucceed();
    }
}
