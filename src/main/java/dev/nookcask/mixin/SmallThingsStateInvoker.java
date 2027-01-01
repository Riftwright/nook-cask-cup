package dev.nookcask.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import dev.nookworks.decor.SmallThingsBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The block Nookworks' mixed small things stand in, by what they are ({@link dev.nookcask.drink.Saucers}). */
@Mixin(SmallThingsBlock.class)
public interface SmallThingsStateInvoker {
    @Invoker("state")
    static BlockState nookcask$state(List<ItemStack> things, Direction facing, boolean lit) {
        throw new AssertionError();
    }
}
