package dev.nookcask.crops;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A cork oak's log, thick in its pale, deeply furrowed cork bark. An axe strips the cork off (the transform is
 * neoforge:transformables' {@code minecraft:axe} entry, its cork the loot table {@code nookcask:strip/cork_oak}, dropped
 * from the face struck, as a hoe's roots are from rooted dirt), leaving the {@link StrippedCorkOakLogBlock}.
 * <p>
 * {@link #LIVING} marks a log a sapling grew - part of a living tree - and the stripped log keeps it, so only a standing
 * tree grows its bark back, as a cork oak is harvested every few years without being felled; a log cut down and set
 * again is wood, stripped once. Logs, wood and their stripped kinds burn as vanilla's do.
 */
public class CorkOakLogBlock extends RotatedPillarBlock {
    public static final BooleanProperty LIVING = BooleanProperty.create("living");

    public CorkOakLogBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LIVING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIVING);
    }
}
