package dev.nookcask.winery;

import java.util.List;

import dev.nookcask.machine.Shapes;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.block.MachineBlock;
import dev.nookworks.machine.WorkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Fermentation Tank's block, two tall: legs, the steel body, in the bay in its front a tap over a plate
 * where a glass is set; a sight glass and a dial up its front, its crown and the airlock above
 * ({@link FermentationTankBlockEntity}). While it works, the airlock bubbles.
 */
public class FermentationTankBlock extends TallMachineBlock {
    public FermentationTankBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockEntity newMachine(BlockPos pos, BlockState state) {
        return new FermentationTankBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape lowerShape() {
        // the bay is open: a glass in it is reached
        return Shapes.or(Shapes.box(2, 0, 0, 14, 1, 14), Shapes.box(2, 1, 7, 14, 3, 14), Shapes.box(1, 3, 7, 15, 16, 15),
                Shapes.box(1, 3, 1, 4, 16, 7), Shapes.box(12, 3, 1, 15, 16, 7), Shapes.box(4, 10, 1, 12, 16, 7),
                Shapes.box(7, 8, 2, 9, 10, 7), Shapes.box(7.5, 9, 0, 8.5, 10, 2), Shapes.box(9, 11, 0, 13, 16, 1));
    }

    @Override
    protected VoxelShape upperShape() {
        return Shapes.or(Shapes.box(1, 0, 1, 15, 12, 15), Shapes.box(2, 12, 2, 14, 13, 14), Shapes.box(4, 13, 4, 12, 14, 12),
                Shapes.box(6, 14, 6, 10, 16, 10), Shapes.box(9, 0, 0, 13, 8, 1), Shapes.box(3, 1, 0, 8, 6, 1));
    }

    /** The glass under its tap. */
    @Override
    protected List<Part> parts() {
        return List.of(cup(7.2));
    }

    @Override
    protected Direction[] portSides() {
        return PIPED;
    }


    /** A bubble out of the airlock, as its cap hops ({@link #hop}); one now and then is heard, at the settings Nookworks' machines are heard by. */
    @Override
    protected void workingTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), HOPS) != 1) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 2.05;
        double z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0, 0.03, 0);
        if (random.nextFloat() < WorkSounds.chance(HEARD) && level.getNearestPlayer(x, y, z, EARSHOT, null) != null && WorkSounds.mayStart(level.getGameTime())) {
            MachineBlock.soundInStep(level, pos.above(), DrinkSounds.FERMENTATION_TANK_BUBBLE.get());
        }
    }

    /** The airlock lets a bubble by once in so many ticks; as many of them as this are heard, so many blocks off. */
    private static final int HOPS = 28;
    private static final float HEARD = 0.2F;
    private static final int EARSHOT = 16;

    /** How high the airlock's cap stands off its seat at {@code now}, 0 to 1, while the must works: up with a bubble, and down again. */
    public static float hop(BlockPos pos, double now) {
        double t = (now + Math.floorMod(pos.asLong(), HOPS)) % HOPS;
        return t < 5 ? (float) Math.sin(Math.PI * t / 5) : t < 8 ? 0.35F * (float) Math.sin(Math.PI * (t - 5) / 3) : 0;
    }
}
