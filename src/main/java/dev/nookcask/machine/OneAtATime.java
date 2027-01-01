package dev.nookcask.machine;

import dev.nookcask.NookCask;
import dev.nookcask.bar.BeerTapBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Sneaking with something in hand, the game does not ask a block first: here a drink machine is, for what it takes, and
 * takes one of it (the machine's own click: {@link DrinkMachineBlock}). Not for a block that would be set down against it
 * - planks, which are fuel to a Samovar and a Malt Kiln too: sneaking, they are built with, as everywhere; a seed sets nothing there.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class OneAtATime {
    private OneAtATime() {}

    @SubscribeEvent
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (!player.isSecondaryUseActive() || !event.getUseBlock().isDefault() || builds(held)) {
            return; // (a protection that said no to the block's use is not overruled)
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (held.isEmpty()) {
            if (event.getHand() == InteractionHand.MAIN_HAND
                    && (state.getBlock() instanceof DrinkMachineBlock || state.getBlock() instanceof BeerTapBlock)) {
                event.setUseBlock(TriState.TRUE);
            }
        } else if (state.getBlock() instanceof DrinkMachineBlock block) {
            DrinkMachineBlockEntity machine = block.machine(level, pos, state);
            if (machine != null && machine.takes(held)) {
                event.setUseBlock(TriState.TRUE);
            }
        }
    }

    /** Whether {@code stack} is a block that stands where it is set. */
    private static boolean builds(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item
                && !item.getBlock().defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }
}
