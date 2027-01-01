package dev.nookcask.bottling;

import dev.nookcask.NookCask;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;

/**
 * The bottles a belt holds back for a Bottler ({@link BottlerBlockEntity#holdsBack}) do not despawn while they wait,
 * however long that is. Nook Technology gives what lies on its belts five minutes more whenever its time is up, but an
 * item's life stops growing at 32,766 ticks, some twenty-seven minutes - and a cask takes three days: a whisky line's
 * bottles were gone before its first whisky (a line built and run, 2026-12-21). So its age is set back instead.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class WaitingBottles {
    private WaitingBottles() {}

    @SubscribeEvent
    static void onExpire(ItemExpireEvent event) {
        ItemEntity item = event.getEntity();
        if (waits(item)) {
            item.setExtendedLifetime();
        }
    }

    /** Whether {@code item} lies on a belt that keeps it for the Bottler over the next. */
    public static boolean waits(ItemEntity item) {
        Level level = item.level();
        BlockPos at = item.blockPosition();
        if (!(level.getBlockEntity(at) instanceof BeltOnward belt)) {
            return false;
        }
        BlockPos next = belt.nookcask$carriesTo(level);
        return next != null && level.isLoaded(next.above()) && level.getBlockEntity(next.above()) instanceof BottlerBlockEntity bottler
                && bottler.holdsBack(item.getItem());
    }
}
