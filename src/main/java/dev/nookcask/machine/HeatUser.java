package dev.nookcask.machine;

import java.util.function.BooleanSupplier;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jspecify.annotations.Nullable;

/**
 * What stands over heat and says whether it has work for it. Nookworks' Electric Stove is hot, and uses power, only while
 * what stands on it wants it to be: it asked its own pots alone, so nothing of ours was ever warm on one (the user,
 * 2026-12-29). Since its 1.19.0 it asks anything that answers to {@link #WANTS_HEAT}.
 */
public interface HeatUser {
    /** Nookworks' question, known to both by its name and made of Java's own type: that is what its docs/compat.md promises to keep. */
    BlockCapability<BooleanSupplier, @Nullable Void> WANTS_HEAT =
            BlockCapability.createVoid(Identifier.fromNamespaceAndPath("nookworks", "wants_heat"), BooleanSupplier.class);

    /** Whether it would work now if there were heat under it: all it needs is in it, what it makes has room, no signal holds it. */
    boolean wantsHeat();
}
