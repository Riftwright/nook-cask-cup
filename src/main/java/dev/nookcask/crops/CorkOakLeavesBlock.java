package dev.nookcask.crops;

import java.util.Optional;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Cork oak leaves: an evergreen's small leathery leaves, dark above and felted grey-white beneath, their colour drawn
 * into the texture rather than taken from the biome (the tree keeps it wherever it is grown), so the leaves that fall
 * are given that same green. They decay as an oak's do, and burn as leaves do.
 */
public class CorkOakLeavesBlock extends UntintedParticleLeavesBlock {
    public static final int LEAF_GREEN = 0xFF4E6A38;

    public CorkOakLeavesBlock(BlockBehaviour.Properties properties) {
        super(0.01F, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, LEAF_GREEN), Optional.empty(), properties);
    }
}
