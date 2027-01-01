package dev.nookcask.registry;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * What the add-on lets into the air: the steam off a hot drink, a hot dish ({@link dev.nookcask.drink.Steaming}) or out of a
 * spout, a thin curl, and the vapour of a boiling kettle, in puffs ({@code client/SteamParticle}); and
 * drops of a liquid in its own colour, off a press or up from a cup as it is poured ({@code client/DropParticle}).
 */
public final class DrinkParticles {
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEAM = DrinkRegistries.PARTICLES.register("steam",
            () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VAPOUR = DrinkRegistries.PARTICLES.register("vapour",
            () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> DROP = DrinkRegistries.PARTICLES.register("drop",
            DrinkParticles::coloured);

    private DrinkParticles() {}

    static void init() {}

    /** A drop of {@code fluid}: thrown up it falls back and is gone; let fall, it splashes where it lands. */
    public static ParticleOptions drop(Fluid fluid) {
        return ColorParticleOption.create(DROP.get(), DrinkLiquids.colour(fluid));
    }

    /** A few drops thrown up out of the vessel at {@code place} of those on a block, a drink poured into it by hand. */
    public static void splash(ServerLevel level, BlockPos pos, int place, Fluid fluid) {
        Vec3 mouth = mouth(level, pos, place);
        if (mouth == null) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < 3; i++) { // each sent as "none", with the way it goes: one sent as "one" goes any way
            level.sendParticles(drop(fluid), mouth.x, mouth.y - 1.0 / 16, mouth.z, 0, (random.nextDouble() - 0.5) * 0.05,
                    0.09 + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.05, 1);
        }
    }

    /** Drops of {@code fluid} let fall round the machine at {@code pos}, each {@link #before} one of its sides, so many pixels up. */
    public static void drip(ServerLevel level, BlockPos pos, Fluid fluid, int drops, double out, double along, double y) {
        for (int i = 0; i < drops; i++) {
            Vec3 at = before(level.getRandom(), out, along).add(0.5, y / 16, 0.5);
            level.sendParticles(drop(fluid), pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, 1, 0, 0, 0, 0);
        }
    }

    /** A place before one of the four sides of something square, from its middle: {@code out} pixels off, up to {@code along} to either side. */
    public static Vec3 before(RandomSource random, double out, double along) {
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        double by = (random.nextDouble() * 2 - 1) * along;
        return new Vec3(side.getStepX() * out + side.getStepZ() * by, 0, side.getStepZ() * out + side.getStepX() * by).scale(1.0 / 16);
    }

    /** On a client: a wisp of steam off something hot whose middle is there, let go within {@code round} blocks of it. */
    public static void wisp(Level level, Vec3 at, double round, RandomSource random) {
        level.addParticle(STEAM.get(), at.x + (random.nextDouble() * 2 - 1) * round, at.y, at.z + (random.nextDouble() * 2 - 1) * round, 0, 0.012, 0);
    }

    /** The middle of the rim of the vessel at {@code place} of those on a block - ours, Nookworks', a mixed set's -, in the world. */
    public static @Nullable Vec3 mouth(LevelReader level, BlockPos pos, int place) {
        BlockState state = level.getBlockState(pos);
        double[][] spots;
        double rim;
        if (state.getBlock() instanceof TablewareBlock) {
            spots = TablewareBlock.spots(state);
            rim = TablewareBlock.rim(state);
        } else if (level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set && place < set.count()) {
            spots = set.spots();
            rim = set.rims()[place];
        } else {
            return null;
        }
        return place >= spots.length ? null : new Vec3(pos.getX() + spots[place][0] / 16, pos.getY() + rim / 16, pos.getZ() + spots[place][1] / 16);
    }

    private static ParticleType<ColorParticleOption> coloured() {
        return new ParticleType<>(false) {
            private final MapCodec<ColorParticleOption> codec = ColorParticleOption.codec(this);
            private final StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec = ColorParticleOption.streamCodec(this);

            @Override
            public MapCodec<ColorParticleOption> codec() {
                return this.codec;
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return this.streamCodec;
            }
        };
    }
}
