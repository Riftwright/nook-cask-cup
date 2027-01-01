package dev.nookcask.machine;

import dev.nookcask.bar.TeapotBlock;
import dev.nookworks.cooking.ElectricStoveBlockEntity;
import dev.nookworks.cooking.IronPotBlock;
import dev.nookworks.cooking.IronPotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Heat under a kettle, a still or a kiln: what heats Nookworks' Iron Pot ({@code #nookworks:heats_pots} lit - a furnace,
 * a smoker, fire, magma, lava, Nookworks' Electric Stove and Generator; or a hopper over a lit one), or a lit campfire
 * right under it, as a still stands over its fire.
 */
public final class Heat {
    private Heat() {}

    public static boolean under(Level level, BlockPos pos) {
        return IronPotBlock.heated(level, pos) || CampfireBlock.isLitCampfire(level.getBlockState(pos.below()));
    }

    /**
     * Whether there is heat under it, or will be as soon as it is asked for: an Electric Stove with power in it is cold until what
     * stands on it has work ({@link HeatUser}).
     */
    public static boolean coming(Level level, BlockPos pos) {
        ElectricStoveBlockEntity stove = IronPotBlockEntity.stoveUnder(level, pos);
        return stove != null && stove.ready() || under(level, pos);
    }

    /**
     * Whether what is at {@code pos} is right over a campfire, lit or out: what is heated stands there on an iron stand astride the fire,
     * as Nookworks' Grill does (client/FireStand).
     */
    public static boolean overCampfire(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.CAMPFIRES);
    }

    /** Whether {@code above}, right over a campfire, is a machine of ours or a Teapot: its smoke would come up through it (CampfireSmokeMixin). */
    public static boolean covers(BlockState above) {
        return above.getBlock() instanceof DrinkMachineBlock || above.getBlock() instanceof TeapotBlock;
    }
}
