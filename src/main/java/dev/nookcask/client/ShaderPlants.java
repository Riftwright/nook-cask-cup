package dev.nookcask.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.nookcask.registry.DrinkCrops;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * What a shader pack takes our plants for. A pack knows a plant from a wall by a table of vanilla's block names: what is
 * on it is lit through and sways, what is not is a solid thing, black on the side away from the sun. So our vines and hops
 * stood dark and stiff in a field of swaying wheat (seen 2026-12-28; the user: 「植物影を見直すのはやっていいよ。」). Here each
 * takes the number its likeness of vanilla's has in the pack's table, state for state where the two share properties. A
 * plant of ours the pack names itself keeps the pack's number, and where the pack does not name the likeness ours gets none.
 * <p>
 * Asked as Iris hands the table over (mixin/iris/WorldRenderingSettingsMixin, in a game with Iris alone). Nothing here is
 * Iris' own or the client's, so the server's tests can look at it.
 */
public final class ShaderPlants {
    private static final Map<Supplier<? extends Block>, Block> LIKE = new LinkedHashMap<>();

    static {
        LIKE.put(DrinkCrops.BARLEY, Blocks.WHEAT);
        // what climbs a pole or wires sways as a vine does: a little, and the wires and the pole drawn with it hardly
        LIKE.put(DrinkCrops.HOP_BINE, Blocks.VINE);
        DrinkCrops.varieties().forEach(variety -> LIKE.put(variety.vine(), Blocks.VINE));
        // a shrub is leaves all through. (As a two-tall flower the coffee lost its shape in the wind: of each leaf and cherry
        // the upper edge is moved then, and the lower one not)
        LIKE.put(DrinkCrops.COFFEE_SHRUB, Blocks.OAK_LEAVES);
        LIKE.put(DrinkCrops.TEA_BUSH, Blocks.OAK_LEAVES);
        LIKE.put(DrinkCrops.CORK_OAK_LEAVES, Blocks.OAK_LEAVES);
        LIKE.put(DrinkCrops.CORK_OAK_SAPLING, Blocks.OAK_SAPLING);
        LIKE.put(DrinkCrops.POTTED_CORK_OAK_SAPLING, Blocks.POTTED_OAK_SAPLING);
    }

    private ShaderPlants() {}

    /** The vanilla block {@code ours} is taken for, or null. */
    public static Block like(Block ours) {
        for (Map.Entry<Supplier<? extends Block>, Block> each : LIKE.entrySet()) {
            if (each.getKey().get() == ours) {
                return each.getValue();
            }
        }
        return null;
    }

    /** {@code table}, a pack's numbers for block states, and our plants in it. */
    public static Object2IntMap<BlockState> added(Object2IntMap<BlockState> table) {
        Object2IntMap<BlockState> all = new Object2IntOpenHashMap<>(table);
        all.defaultReturnValue(table.defaultReturnValue());
        LIKE.forEach((ours, vanilla) -> {
            for (BlockState state : ours.get().getStateDefinition().getPossibleStates()) {
                BlockState like = like(state, vanilla);
                if (!table.containsKey(state) && table.containsKey(like)) {
                    all.put(state, table.getInt(like));
                }
            }
        });
        return all;
    }

    /** {@code vanilla} in the state nearest {@code state}: the same half, age, water and so on, where it has them. */
    private static BlockState like(BlockState state, Block vanilla) {
        BlockState like = vanilla.defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            like = like.hasProperty(property) ? copy(state, like, property) : like;
        }
        return like;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }
}
