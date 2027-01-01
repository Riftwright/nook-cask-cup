package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nookcask.NookCask;
import dev.nookcask.client.ShaderPlants;
import dev.nookcask.registry.DrinkCrops;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Our plants in a shader pack's table (client/ShaderPlants). How they look under a pack is looked at in a client with Iris. */
final class ShaderTests {
    private static final int NONE = -1;

    private ShaderTests() {}

    static void register() {
        test("shader_packs_know_every_plant_of_ours_by_a_vanilla_one", ShaderTests::everyPlant);
        test("shader_packs_table_gets_our_plants_and_is_else_as_it_was", ShaderTests::table);
    }

    /** None is forgotten: whatever of ours grows, is a leaf or stands in a pot. What is no plant (the poles, the wires, the machines) is left to the pack. */
    private static void everyPlant(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int plants = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            boolean plant = block instanceof VegetationBlock || block instanceof LeavesBlock || block instanceof FlowerPotBlock;
            Block like = ShaderPlants.like(block);
            plants += plant ? 1 : 0;
            if (plant != (like != null) || like != null && !BuiltInRegistries.BLOCK.getKey(like).getNamespace().equals("minecraft")) {
                wrong.add(block + " as " + like);
            }
        }
        check(helper, wrong.isEmpty() && plants == 10, "to a shader pack: " + wrong + "; plants of ours: " + plants);
        helper.succeed();
    }

    /** As a pack's table comes from Iris: some of vanilla's states with a number each, one of ours the pack names itself, no word of anything else. */
    private static void table(GameTestHelper helper) {
        Object2IntMap<BlockState> pack = new Object2IntOpenHashMap<>();
        pack.defaultReturnValue(NONE);
        for (BlockState state : Blocks.WHEAT.getStateDefinition().getPossibleStates()) {
            pack.put(state, 100 + state.getValue(BlockStateProperties.AGE_7));
        }
        for (BlockState state : Blocks.OAK_LEAVES.getStateDefinition().getPossibleStates()) {
            pack.put(state, state.getValue(BlockStateProperties.WATERLOGGED) ? 11 : 9);
        }
        Blocks.VINE.getStateDefinition().getPossibleStates().forEach(state -> pack.put(state, 1009));
        BlockState named = DrinkCrops.MERLOT.vine().get().defaultBlockState();
        pack.put(named, 77);
        Object2IntMap<BlockState> before = new Object2IntOpenHashMap<>(pack);

        Object2IntMap<BlockState> all = ShaderPlants.added(pack);
        check(helper, pack.equals(before) && all.defaultReturnValue() == NONE, "the pack's own table was changed, or what it does not name has a number");
        before.forEach((state, number) -> check(helper, all.getInt(state) == number, state + " is " + all.getInt(state) + ", was " + number));
        for (BlockState state : DrinkCrops.BARLEY.get().getStateDefinition().getPossibleStates()) {
            int wanted = 100 + state.getValue(BlockStateProperties.AGE_7);
            check(helper, all.getInt(state) == wanted, state + " is " + all.getInt(state) + ", not " + wanted);
        }
        for (BlockState state : DrinkCrops.CORK_OAK_LEAVES.get().getStateDefinition().getPossibleStates()) {
            int wanted = state.getValue(BlockStateProperties.WATERLOGGED) ? 11 : 9;
            check(helper, all.getInt(state) == wanted, state + " is " + all.getInt(state) + ", not " + wanted);
        }
        for (BlockState state : DrinkCrops.HOP_BINE.get().getStateDefinition().getPossibleStates()) {
            check(helper, all.getInt(state) == 1009, state + " is " + all.getInt(state) + ", not a vine's number");
        }
        for (Block shrub : List.of(DrinkCrops.TEA_BUSH.get(), DrinkCrops.COFFEE_SHRUB.get())) {
            for (BlockState state : shrub.getStateDefinition().getPossibleStates()) {
                check(helper, all.getInt(state) == 9, state + " is " + all.getInt(state) + ", no leaves'");
            }
        }
        check(helper, all.getInt(DrinkCrops.CORK_OAK_SAPLING.get().defaultBlockState()) == NONE, "a sapling has a number in a table with no oak's");
        check(helper, all.getInt(DrinkCrops.HOP_POLE.get().defaultBlockState()) == NONE, "a bare pole is a plant");
        helper.succeed();
    }
}
