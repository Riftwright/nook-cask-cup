package dev.nookcask.bottling;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkBottling;
import dev.nookworks.decor.SmallThing;
import dev.nookworks.decor.VaseSlots;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Our corked and capped bottles among Nookworks' small things: a wine bottle beside the glasses and a candle on one block (Nookworks
 * 1.16.0's mixed small things; the user, 2026-12-22). Alone, or with others like it, a bottle keeps its own block
 * ({@link StandingBottlesBlock}), three at most there and here.
 */
public final class BottlesTogether implements SmallThing {
    public static final BottlesTogether KIND = new BottlesTogether();

    private BottlesTogether() {}

    @Override
    public boolean is(ItemStack stack) {
        return stack.getItem() instanceof StandingBottleItem;
    }

    @Override
    public double half(ItemStack stack) {
        return StandingBottlesBlock.HALF;
    }

    @Override
    public double top(ItemStack stack) {
        return StandingBottlesBlock.TALL;
    }

    /** A plain use drinks from it, or pours. */
    @Override
    public boolean bySneaking() {
        return true;
    }

    @Override
    public boolean lifts() {
        return true;
    }

    @Override
    public int most() {
        return StandingBottlesBlock.MOST;
    }

    @Override
    public @Nullable List<ItemStack> standing(LevelReader level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof StandingBottlesBlock) || !(level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles)) {
            return null;
        }
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < bottles.count(); i++) {
            all.add(bottles.bottle(i).copy());
        }
        return all;
    }

    /** What stood there stands in the set now: nothing is left here to drop. */
    @Override
    public void lift(Level level, BlockPos pos, VaseSlots vases) {
        if (level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles) {
            bottles.leave();
        }
    }

    @Override
    public @Nullable BlockState alone(List<ItemStack> things, Direction facing, boolean lit) {
        return things.isEmpty() || things.size() > StandingBottlesBlock.MOST ? null : DrinkBottling.STANDING_BOTTLES.get().defaultBlockState()
                .setValue(StandingBottlesBlock.FACING, facing).setValue(StandingBottlesBlock.COUNT, things.size());
    }

    @Override
    public void settle(Level level, BlockPos pos, List<ItemStack> things, VaseSlots vases) {
        if (level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles) {
            things.forEach(bottles::add);
        }
    }

    /** Drawn as its item's model, the bottle standing, as its own block's renderer draws it. */
    @Override
    public @Nullable BlockState look(ItemStack stack, Direction facing, boolean lit, boolean flower) {
        return null;
    }

    @Override
    public boolean asItem() {
        return true;
    }

    @Override
    public void sound(Level level, BlockPos pos, ItemStack stack) {
        level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }
}
