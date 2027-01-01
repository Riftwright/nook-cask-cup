package dev.nookcask.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.fluid.CopperPipeBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Nookworks' Copper Pipe carries the add-on's liquids, beside its water and oils: must to the fermenters, wine to a tank,
 * and milk (NeoForge's, which the add-on turns on, or any mod's in {@code #c:milk}) to a Cocoa Pot.
 */
@Mixin(CopperPipeBlockEntity.class)
abstract class CopperPipeMixin {
    @ModifyReturnValue(method = "carries(Lnet/neoforged/neoforge/transfer/fluid/FluidResource;)Z", at = @At("RETURN"))
    private boolean nookcask$carriesDrinks(boolean carries, FluidResource resource) {
        return carries || DrinkLiquids.liquidOf(resource.getFluid()) != null || CocoaPotBlockEntity.milk(resource.getFluid());
    }

    @ModifyReturnValue(method = "candidates()Ljava/util/List;", at = @At("RETURN"))
    private List<Fluid> nookcask$drinkCandidates(List<Fluid> fluids) {
        List<Fluid> all = new ArrayList<>(fluids);
        DrinkLiquids.all().forEach(set -> all.add(set.source().get()));
        BuiltInRegistries.FLUID.getTagOrEmpty(Tags.Fluids.MILK).forEach(milk -> {
            if (milk.value().isSource(milk.value().defaultFluidState())) {
                all.add(milk.value());
            }
        });
        return List.copyOf(all);
    }
}
