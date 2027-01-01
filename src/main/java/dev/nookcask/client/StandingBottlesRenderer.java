package dev.nookcask.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.bottling.StandingBottlesBlock;
import dev.nookcask.bottling.StandingBottlesBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the bottles standing on a block ({@link StandingBottlesBlock}) as their own models, at their own size, each
 * where it stands, its label to the front as whoever set them down faces them, each turned a little its own way.
 */
public class StandingBottlesRenderer implements BlockEntityRenderer<StandingBottlesBlockEntity, StandingBottlesRenderer.State> {
    /** A little turn to each bottle, in degrees, so three do not stand like soldiers. */
    private static final float[] TWIST = {-12, 9, 20};

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        double[][] spots = new double[0][];
        final ItemStackRenderState[] bottles = new ItemStackRenderState[StandingBottlesBlock.MOST];
        int count;

        State() {
            for (int i = 0; i < this.bottles.length; i++) {
                this.bottles[i] = new ItemStackRenderState();
            }
        }
    }

    private final ItemModelResolver itemModels;

    public StandingBottlesRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModels = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StandingBottlesBlockEntity bottles, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(bottles, state, partialTicks, camera, breakProgress);
        var block = bottles.getBlockState();
        if (!(block.getBlock() instanceof StandingBottlesBlock)) {
            state.count = 0;
            return;
        }
        state.facing = block.getValue(StandingBottlesBlock.FACING);
        state.spots = StandingBottlesBlock.spots(block);
        state.count = Math.min(bottles.count(), state.spots.length);
        int seed = (int) bottles.getBlockPos().asLong();
        for (int i = 0; i < state.count; i++) {
            ItemStack bottle = bottles.bottle(i);
            this.itemModels.updateForTopItem(state.bottles[i], bottle, ItemDisplayContext.NONE, bottles.getLevel(), null, seed + i);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.count; i++) {
            pose.pushPose();
            pose.translate(state.spots[i][0] / 16, 0.5F, state.spots[i][1] / 16);
            float twist = state.count == 1 ? 0 : TWIST[i % TWIST.length];
            pose.rotate(Axis.YP.rotationDegrees(-((state.facing.toYRot() + 180) % 360) + twist));
            state.bottles[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
