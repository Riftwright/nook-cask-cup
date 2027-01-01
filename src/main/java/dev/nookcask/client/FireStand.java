package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookcask.machine.Heat;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * The iron stand astride a campfire that what is heated over it stands on - a kettle, a still, a kiln, a roaster, a Cocoa Pot, a Teapot -
 * a grate on four legs, as Nookworks' Grill (the user, 2026-12-25: they had hung in the air over the fire). It is a part of how they are
 * drawn, there while the campfire is ({@link Heat#overCampfire}); no block of its own.
 */
public final class FireStand {
    /** tools/models/gen_machines.py, fire_stand. */
    static final StandaloneModelKey<BlockStateModelPart> MODEL = MachineRenderer.key("fire_stand");
    private static final MachineRenderer.Placed WHERE = new MachineRenderer.Placed();
    private static final int[] NO_TINTS = new int[0];

    private FireStand() {}

    /** Whether there is one under what stands at {@code pos}. */
    public static boolean under(@Nullable Level level, BlockPos pos) {
        return level != null && Heat.overCampfire(level, pos);
    }

    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
        MachineRenderer.part(MODEL, WHERE, Direction.NORTH, NO_TINTS, pose, collector, light);
    }

    /** {@code box} and the stand under it. */
    public static AABB reaching(AABB box, BlockPos pos) {
        return box.minmax(new AABB(pos.below()));
    }
}
