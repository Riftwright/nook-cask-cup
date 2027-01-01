package dev.nookcask.bar.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.bar.StemwareRackBlock;
import dev.nookcask.bar.StemwareRackBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The glasses in a Stemware Rack: each its own block model as it stands on a table (a Wine Glass alone), turned upside
 * down and hung by its foot on the rack's lips, its stem down through the slot.
 */
public class StemwareRackRenderer implements BlockEntityRenderer<StemwareRackBlockEntity, StemwareRackRenderer.State> {
    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();

    public static final class State extends BlockEntityRenderState {
        final BlockModelRenderState[] glasses = new BlockModelRenderState[StemwareRackBlock.PLACES];
        final double[][] spots = new double[StemwareRackBlock.PLACES][];
        final boolean[] shown = new boolean[StemwareRackBlock.PLACES];

        State() {
            for (int i = 0; i < this.glasses.length; i++) {
                this.glasses[i] = new BlockModelRenderState();
            }
        }
    }

    private final BlockModelResolver blockModels;

    public StemwareRackRenderer(BlockEntityRendererProvider.Context context) {
        this.blockModels = context.blockModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StemwareRackBlockEntity rack, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(rack, state, partialTicks, camera, breakProgress);
        for (int place = 0; place < StemwareRackBlock.PLACES; place++) {
            ItemStack glass = rack.item(place);
            state.shown[place] = glass.getItem() instanceof BlockItem;
            if (state.shown[place]) {
                this.blockModels.update(state.glasses[place], ((BlockItem) glass.getItem()).getBlock().defaultBlockState(), DISPLAY);
                state.spots[place] = rack.spot(place);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int place = 0; place < StemwareRackBlock.PLACES; place++) {
            if (!state.shown[place]) {
                continue;
            }
            double[] at = state.spots[place];
            pose.pushPose();
            pose.translate(at[0] / 16, at[1] / 16, at[2] / 16);
            pose.rotate(Axis.ZP.rotationDegrees(180)); // upside down, its foot at the top
            pose.translate(-0.5F, 0.0F, -0.5F);
            state.glasses[place].submitMultiLayer(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
