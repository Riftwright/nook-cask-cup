package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.NookCask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Mobs' way through, as Nookworks has it (its DECISIONS, "Mobs' way through", settled by the user 2026-10-18): what
 * stands in a block's space without filling it is no way through to mobs' pathfinding, or they plan their way through
 * it and walk into it. The game takes anything short of a full block for open air unless the block says otherwise.
 * Walked over, as Nookworks' own: what is no higher than a step (a mob steps up 0.6 of a block), and what stands low on a
 * table or floor - bottles set down, glasses, mugs and cups. Hung under a ceiling (the Stemware Rack): no way through
 * on land, open in the air.
 */
final class PathTests {
    /** How high a mob steps up without a jump. */
    private static final double STEP = 0.6;

    private PathTests() {}

    static void register() {
        test("paths_what_stands_in_a_block_is_no_way_through", PathTests::noWayThrough);
    }

    private static void noWayThrough(GameTestHelper helper) {
        java.util.Set<String> open = new java.util.TreeSet<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookCask.MODID)
                    || block instanceof dev.nookcask.bottling.StandingBottlesBlock || block instanceof dev.nookworks.decor.TablewareBlock) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (shape.isEmpty() || Block.isShapeFullBlock(shape) || shape.max(Direction.Axis.Y) <= STEP) {
                    continue;
                }
                checked++;
                if (state.isPathfindable(PathComputationType.LAND)) {
                    open.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + describe(state));
                }
            }
        }
        check(helper, checked > 0, "some block of ours stands in its space without filling it");
        check(helper, open.isEmpty(), "standing in the way and taken for open air: " + String.join(", ", open));
        helper.succeed();
    }

    /** The properties that tell a block's kinds of state apart here (its age, its half), not which way it faces. */
    private static String describe(BlockState state) {
        StringBuilder out = new StringBuilder();
        state.getValues().forEach(value -> {
            String name = value.property().getName();
            if (name.equals("age") || name.equals("half") || name.equals("upper")) {
                out.append(out.isEmpty() ? "[" : ",").append(name).append('=').append(value.valueName());
            }
        });
        return out.isEmpty() ? "" : out.append(']').toString();
    }
}
