package dev.nookcask.crops;

import java.util.function.Supplier;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A coffee shrub (Coffea arabica): a seedling that grows into a shrub two blocks tall, its glossy leaves in pairs along
 * branches held out in tiers. Ages: 0 a seedling, 1 a young shrub, 2 grown into its upper block (where picking leaves
 * it), 3 in white flower, 4 the cherries set green along the branches, 5 ripe - most of them red, a few still yellow,
 * as coffee ripens unevenly.
 */
public class CoffeeShrubBlock extends TallPerennialBlock {
    private static final VoxelShape[] LOWER = {Block.column(8.0, 0.0, 8.0), Block.column(10.0, 0.0, 16.0), Block.column(14.0, 0.0, 16.0)};
    private static final VoxelShape UPPER = Block.column(14.0, 0.0, 15.0);

    public CoffeeShrubBlock(BlockBehaviour.Properties properties, Growth growth, Supplier<? extends ItemLike> seedling,
            ResourceKey<LootTable> harvest) {
        super(properties, growth, seedling, harvest);
    }

    @Override
    protected VoxelShape outline(int age, boolean upper) {
        return upper ? UPPER : LOWER[Math.min(age, 2)];
    }
}
