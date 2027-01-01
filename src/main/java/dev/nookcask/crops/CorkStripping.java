package dev.nookcask.crops;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.registry.DrinkCrops;
import dev.nookworks.feature.Permission;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * Asks the protections before an axe strips a cork oak: the game drops the cork, then sets the bare log, and only then is a
 * claim asked - which put the bark back on and left the cork lying, for as many clicks as one liked.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class CorkStripping {
    private CorkStripping() {}

    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || event.getPlayer() == null
                || !(event.getLevel() instanceof ServerLevel level) || !event.getItemStack().has(DataComponents.BLOCK_TRANSFORMER)) {
            return;
        }
        BlockState bare = bare(level.getBlockState(event.getPos()));
        if (bare != null && !Permission.mayPlace(level, event.getPos(), event.getFace(), event.getPlayer(), bare)) {
            event.cancelWithResult(InteractionResult.FAIL);
        }
    }

    /** What an axe makes of {@code state}, a cork oak's log or wood with its bark on; else null. */
    private static @Nullable BlockState bare(BlockState state) {
        BlockState bare = state.is(DrinkCrops.CORK_OAK_LOG.get()) ? DrinkCrops.STRIPPED_CORK_OAK_LOG.get().defaultBlockState()
                : state.is(DrinkCrops.CORK_OAK_WOOD.get()) ? DrinkCrops.STRIPPED_CORK_OAK_WOOD.get().defaultBlockState() : null;
        return bare == null ? null : bare.setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS));
    }
}
