package dev.nookcask.crops;

import java.util.function.Supplier;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Barley: sown in farmland and grown as wheat is, through eight stages - a blue-green blade, tillers, the stems drawn
 * up, the heads coming out green under their long awns, and at harvest the heads gold and nodding on straw stems
 * (two-row malting barley, as a maltster wants it). Broken ripe it gives its grain and seed as wheat does.
 */
public class BarleyBlock extends CropBlock {
    private final Supplier<? extends ItemLike> seeds;

    public BarleyBlock(BlockBehaviour.Properties properties, Supplier<? extends ItemLike> seeds) {
        super(properties);
        this.seeds = seeds;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return this.seeds.get();
    }
}
