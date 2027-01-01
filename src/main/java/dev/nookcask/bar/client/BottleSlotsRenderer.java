package dev.nookcask.bar.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nookcask.bar.BackBarShelfBlock;
import dev.nookcask.bar.ShownSlotsBlockEntity;
import dev.nookcask.bottling.StandingBottleItem;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/**
 * The bottles on a Back Bar Shelf, standing up ({@link #standing}), or in a Wine Rack, lying in their cubbies with their
 * necks to the front ({@link #lying}): each drawn as it stands set down ({@link BarBottles}), at its place's spot - a
 * bottle of the bottling line's ({@link StandingBottleItem}) as its own model: at its own size in a cubby, made smaller
 * on a shelf where it would not stand under the board over its tier ({@link BackBarShelfBlock#headroom}).
 */
public class BottleSlotsRenderer<T extends ShownSlotsBlockEntity> implements BlockEntityRenderer<T, BottleSlotsRenderer.State> {
    /** In a wine rack: a bottle a little larger than one on a table, to fill a cubby as a wine bottle does. */
    private static final float LYING_SCALE = 1.25F;
    /** How far into its cubby a lying bottle's cork is, in pixels. */
    private static final float SET_BACK = 0.5F;

    /** A bottling line's bottle lying in a cubby: its length to the top of its cork, in pixels (a wine bottle's). */
    private static final float OURS_LONG = 11.5F;

    public static final class State extends BlockEntityRenderState {
        ItemStack[] bottles = new ItemStack[0];
        double[][] spots = new double[0][];
        Direction facing = Direction.NORTH;
        ItemStackRenderState[] ours = new ItemStackRenderState[0];
        float[] scale = new float[0];
    }

    private final boolean lying;
    private final ItemModelResolver itemModels;

    private BottleSlotsRenderer(boolean lying, ItemModelResolver itemModels) {
        this.lying = lying;
        this.itemModels = itemModels;
    }

    public static <T extends ShownSlotsBlockEntity> BottleSlotsRenderer<T> standing(BlockEntityRendererProvider.Context context) {
        return new BottleSlotsRenderer<>(false, context.itemModelResolver());
    }

    public static <T extends ShownSlotsBlockEntity> BottleSlotsRenderer<T> lying(BlockEntityRendererProvider.Context context) {
        return new BottleSlotsRenderer<>(true, context.itemModelResolver());
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T slots, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(slots, state, partialTicks, camera, breakProgress);
        int size = slots.size();
        if (state.bottles.length != size) {
            state.bottles = new ItemStack[size];
            state.spots = new double[size][];
            state.ours = new ItemStackRenderState[size];
            state.scale = new float[size];
        }
        int seed = (int) slots.getBlockPos().asLong();
        for (int place = 0; place < size; place++) {
            state.bottles[place] = slots.item(place);
            state.spots[place] = slots.spot(place);
            if (state.bottles[place].getItem() instanceof StandingBottleItem) {
                if (state.ours[place] == null) {
                    state.ours[place] = new ItemStackRenderState();
                }
                this.itemModels.updateForTopItem(state.ours[place], state.bottles[place], ItemDisplayContext.NONE, slots.getLevel(), null,
                        seed + place);
                // standing: as tall as the tier lets it be (a wine bottle is nearly twice a tier's height)
                double tall = this.lying ? 0 : state.ours[place].getModelBoundingBox().getYsize() * 16;
                state.scale[place] = tall <= 0 ? 1.0F
                        : (float) Math.min(1.0, BackBarShelfBlock.headroom(state.spots[place][1]) / tall);
            }
        }
        var block = slots.getBlockState();
        state.facing = block.hasProperty(HorizontalDirectionalBlock.FACING) ? block.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int place = 0; place < state.bottles.length; place++) {
            ItemStack bottle = state.bottles[place];
            if (bottle == null || bottle.isEmpty()) {
                continue;
            }
            double[] at = state.spots[place];
            pose.pushPose();
            pose.translate(at[0] / 16, at[1] / 16, at[2] / 16);
            if (bottle.getItem() instanceof StandingBottleItem) {
                // its own model, its label to the front; lying, its cork just inside the cubby's mouth
                pose.rotate(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
                if (this.lying) {
                    pose.translate(0.0F, 0.0F, (SET_BACK + OURS_LONG) / 16);
                    pose.rotate(Axis.XP.rotationDegrees(-90));
                }
                pose.scale(state.scale[place], state.scale[place], state.scale[place]);
                pose.translate(0.0F, 0.5F, 0.0F);
                state.ours[place].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
                continue;
            }
            if (this.lying) {
                // the spot is the cubby's mouth: turned to the way it faces as if north, the bottle laid on its side
                // with its cork just inside, its foot towards the back
                pose.rotate(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
                pose.translate(0.0F, 0.0F, (SET_BACK + BarBottles.HEIGHT * LYING_SCALE) / 16);
                pose.rotate(Axis.XP.rotationDegrees(-90));
                pose.scale(LYING_SCALE, LYING_SCALE, LYING_SCALE);
            }
            BarBottles.draw(bottle, state.lightCoords, pose, collector);
            pose.popPose();
        }
    }
}
