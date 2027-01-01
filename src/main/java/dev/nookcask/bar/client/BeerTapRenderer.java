package dev.nookcask.bar.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.client.CupView;
import dev.nookcask.client.MachineRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * A Beer Tap's glass, under its spout ({@link CupView}), and its handle, the clip on it in the colour of what is on tap: drawn
 * back while a glass is pulled. The rest of the tap is its block's model.
 */
public class BeerTapRenderer implements BlockEntityRenderer<BeerTapBlockEntity, BeerTapRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        final CupView.State glass = new CupView.State();
        final MachineRenderer.Placed handle = new MachineRenderer.Placed();
        final int[] clip = {BarTints.BLANK_CLIP};
    }

    static final StandaloneModelKey<BlockStateModelPart> HANDLE = MachineRenderer.key("beer_tap_handle");
    /** How far the handle is drawn back, in degrees, and what it turns about, in pixels, facing north: its foot on the plinth. */
    private static final float DRAWN = 24;
    private static final double FOOT_Y = 3.5;
    private static final double FOOT_Z = 11;

    private final ItemModelResolver itemModels;

    public BeerTapRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModels = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BeerTapBlockEntity tap, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tap, state, partialTicks, camera, breakProgress);
        state.facing = tap.getBlockState().getOptionalValue(BeerTapBlock.FACING).orElse(Direction.NORTH);
        if (tap.getLevel() != null) {
            CupView.extract(tap.glass(), state.glass, this.itemModels, tap.getLevel(), tap.getBlockPos().asLong(), partialTicks, false);
            state.handle.turn(Axis.XP, 8, FOOT_Y, FOOT_Z, DRAWN * tap.glass().open(tap.getLevel().getGameTime() + (double) partialTicks));
        }
        state.clip[0] = BarTints.colour(tap.onTap(), BarTints.BLANK_CLIP);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        MachineRenderer.part(HANDLE, state.handle, state.facing, state.clip, pose, collector, state.lightCoords);
        CupView.submit(state.glass, state.facing, pose, collector, state.lightCoords);
    }

    @Override
    public AABB getRenderBoundingBox(BeerTapBlockEntity tap) {
        return new AABB(tap.getBlockPos()).inflate(0.5);
    }
}
