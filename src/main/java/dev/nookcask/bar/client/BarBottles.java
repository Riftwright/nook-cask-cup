package dev.nookcask.bar.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nookworks.decor.BottleLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * A bottle drawn as Nookworks draws one set down: its glass, the liquid in it in its colour ({@link BottleLook#liquid})
 * and its cork - Nookworks' own models of the first of its set-down bottles, so a bottle on a shelf or in a rack is the
 * bottle on a table. Drawn with its foot at the pose's origin, centred, upright.
 */
final class BarBottles {
    static final StandaloneModelKey<BlockStateModelPart> GLASS = key("placed_bottle_glass_0");
    static final StandaloneModelKey<BlockStateModelPart> LIQUID = key("placed_bottle_liquid_0");
    static final StandaloneModelKey<BlockStateModelPart> CORK = key("placed_bottle_cork_0");
    /** Where Nookworks' first set-down bottle stands, in pixels: its models are drawn there. */
    private static final float AT = 5.0F / 16;
    /** The bottle's height to the top of its cork, in pixels. */
    static final float HEIGHT = 5.25F;
    private static final int[] NO_TINTS = new int[0];

    private BarBottles() {}

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> "nookworks:" + name + " (nookcask)");
    }

    static void registerModels(ModelEvent.RegisterStandalone event) {
        for (var entry : List.of(java.util.Map.entry(GLASS, "placed_bottle_glass_0"), java.util.Map.entry(LIQUID, "placed_bottle_liquid_0"),
                java.util.Map.entry(CORK, "placed_bottle_cork_0"))) {
            event.register(entry.getKey(), SimpleUnbakedStandaloneModel.simpleModelWrapper(
                    Identifier.fromNamespaceAndPath("nookworks", "block/" + entry.getValue())));
        }
    }

    /** Draws {@code bottle} at the pose's origin, its foot there, as it stands set down. */
    static void draw(ItemStack bottle, int light, PoseStack pose, SubmitNodeCollector collector) {
        var models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart glass = models.getStandaloneModel(GLASS);
        BlockStateModelPart liquid = models.getStandaloneModel(LIQUID);
        BlockStateModelPart cork = models.getStandaloneModel(CORK);
        if (glass == null || cork == null) {
            return;
        }
        pose.pushPose();
        pose.translate(-AT, 0.0F, -AT);
        int colour = BottleLook.liquid(bottle);
        if (colour != -1 && liquid != null) {
            collector.submitMultiLayerBlockModel(pose, List.of(liquid), true, new int[] {colour}, light, OverlayTexture.NO_OVERLAY, 0);
        }
        collector.submitMultiLayerBlockModel(pose, List.of(cork), false, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
        collector.submitMultiLayerBlockModel(pose, List.of(glass), true, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
