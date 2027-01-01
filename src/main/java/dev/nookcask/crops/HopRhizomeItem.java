package dev.nookcask.crops;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * A hop rhizome: planted at the foot of a Hop Pole standing in farmland ({@link HopPoleBlock}), by a click on either half
 * of the pole. Anywhere else it says what it wants.
 */
public class HopRhizomeItem extends DoubleHighBlockItem {
    public HopRhizomeItem(Block bine, Properties properties) {
        super(bine, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos at = context.getClickedPos();
        BlockState there = level.getBlockState(at);
        if (there.getBlock() instanceof HopPoleBlock && there.getValue(HopPoleBlock.HALF) == DoubleBlockHalf.UPPER) {
            at = at.below();
            there = level.getBlockState(at);
        }
        if (there.getBlock() instanceof HopPoleBlock && HopPoleBlock.hopsGrowIn(level, at.below())) {
            return BlockPlaceContext.at(context, at, Direction.UP);
        }
        if (context.getPlayer() != null && !level.isClientSide()) {
            context.getPlayer().sendOverlayMessage(Component.translatable("message.nookcask.hops.needs_pole"));
        }
        return null;
    }
}
