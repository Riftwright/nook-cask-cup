package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import dev.nookworks.decor.TablewareBlockEntity;

/** The last of a set of vessels moved into the place of one taken away: Nookworks', as its own taking up does. */
@Mixin(TablewareBlockEntity.class)
public interface TablewareVesselsInvoker {
    @Invoker("closeUp")
    void nookcask$closeUp(int place, int last);
}
