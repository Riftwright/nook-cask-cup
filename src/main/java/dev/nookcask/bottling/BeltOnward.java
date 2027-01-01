package dev.nookcask.bottling;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** What Nook Technology's Conveyor Belt tells a Bottler (dev.nookcask.mixin.ConveyorBeltMixin makes it one of these). */
public interface BeltOnward {
    /** The belt this one carries on to, the way its run goes now; null where none carries on from it. */
    @Nullable BlockPos nookcask$carriesTo(Level level);

    /** Whether its run runs, or stands only because what lies on it is held up: not one with no drive, or its Motor off. */
    boolean nookcask$carries();
}
