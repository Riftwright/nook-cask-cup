package dev.nookcask.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.VaseSlots;
import net.minecraft.world.item.ItemStack;

/** Nookworks' mixed set given other things, and emptied before its block goes: as Nookworks does both itself ({@link dev.nookcask.drink.Saucers}). */
@Mixin(SmallThingsBlockEntity.class)
public interface SmallThingsInvoker {
    @Invoker("set")
    void nookcask$set(List<ItemStack> things, VaseSlots vases);

    @Invoker("clearInto")
    void nookcask$clearInto(VaseSlots vases);
}
