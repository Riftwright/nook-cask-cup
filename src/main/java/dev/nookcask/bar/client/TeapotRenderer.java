package dev.nookcask.bar.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.client.FireStand;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a Teapot over a campfire stands on ({@link FireStand}); the pot itself is its block's model. */
public final class TeapotRenderer implements BlockEntityRenderer<TeapotBlockEntity, TeapotRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        boolean overFire;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TeapotBlockEntity pot, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pot, state, partialTicks, camera, breakProgress);
        state.overFire = FireStand.under(pot.getLevel(), pot.getBlockPos());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.overFire) {
            FireStand.submit(pose, collector, state.lightCoords);
        }
    }

    @Override
    public AABB getRenderBoundingBox(TeapotBlockEntity pot) {
        return FireStand.reaching(new AABB(pot.getBlockPos()), pot.getBlockPos());
    }
}
