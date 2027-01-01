package dev.nookcask.crops;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A grapevine's cutting: planted under a trellis's wires ({@link TrellisWiresBlock}), by a click on the soil there or on
 * the wires themselves. Anywhere else it says what it wants.
 */
public class VineCuttingItem extends DoubleHighBlockItem {
    public VineCuttingItem(Block vine, Properties properties) {
        super(vine, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos at = context.getClickedPos();
        BlockState there = level.getBlockState(at);
        if (there.getBlock() instanceof TrellisWiresBlock && there.getValue(TrellisWiresBlock.HALF) == DoubleBlockHalf.UPPER) {
            at = at.below(); // aimed at the upper wires
            there = level.getBlockState(at);
            context = BlockPlaceContext.at(context, at, Direction.UP);
        }
        boolean wired = there.getBlock() instanceof TrellisWiresBlock;
        if (wired && this.getBlock().defaultBlockState().canSurvive(level, at)) {
            return context;
        }
        if (context.getPlayer() != null && !level.isClientSide()) {
            context.getPlayer().sendOverlayMessage(Component.translatable("message.nookcask.trellis.vine_needs_" + (wired ? "soil" : "one")));
        }
        return null;
    }
}
