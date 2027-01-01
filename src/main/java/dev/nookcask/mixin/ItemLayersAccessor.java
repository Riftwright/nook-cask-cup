package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.item.ItemStackRenderState;

/** The layers an item is drawn in ({@link ItemLayerAccessor}). */
@Mixin(ItemStackRenderState.class)
public interface ItemLayersAccessor {
    @Accessor("layers")
    ItemStackRenderState.LayerRenderState[] nookcask$layers();
}
