package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;

/** How a layer of an item is shown where it is drawn, in the hand say: a glass going to the lips starts out from there. */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface ItemLayerAccessor {
    @Accessor("itemTransform")
    ItemTransform nookcask$shown();
}
