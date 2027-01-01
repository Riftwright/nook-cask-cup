package dev.nookcask.mixin.iris;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.nookcask.client.ShaderPlants;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Our plants put into a shader pack's table of blocks as Iris hands it to the world's renderer (client/ShaderPlants).
 * Its config is applied in a game with Iris alone (neoforge.mods.toml), and an Iris that has no such method any more only
 * leaves the plants as dark and stiff as they were.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
abstract class WorldRenderingSettingsMixin {
    @ModifyVariable(method = "setBlockStateIds(Lit/unimi/dsi/fastutil/objects/Object2IntMap;)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private Object2IntMap<BlockState> nookcask$ourPlantsToo(Object2IntMap<BlockState> table) {
        return table == null ? null : ShaderPlants.added(table);
    }
}
