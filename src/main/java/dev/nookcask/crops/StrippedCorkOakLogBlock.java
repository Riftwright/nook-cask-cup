package dev.nookcask.crops;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * A cork oak log with its cork stripped: the trunk under it bright brick-red when fresh, darkening, then a thin new
 * cork closing over it ({@link #REGROWTH} 0 to 2), until it is a {@link CorkOakLogBlock} in full bark again - on a living
 * tree ({@link CorkOakLogBlock#LIVING}) only, one random tick in {@link #CHANCE} a step: about three in-game days in all.
 * A log stripped after it was cut keeps its fresh colour and never regrows.
 */
public class StrippedCorkOakLogBlock extends RotatedPillarBlock {
    public static final IntegerProperty REGROWTH = IntegerProperty.create("regrowth", 0, 2);
    public static final int CHANCE = 20;

    private final Supplier<? extends Block> barked;

    public StrippedCorkOakLogBlock(BlockBehaviour.Properties properties, Supplier<? extends Block> barked) {
        super(properties);
        this.barked = barked;
        this.registerDefaultState(this.defaultBlockState().setValue(CorkOakLogBlock.LIVING, false).setValue(REGROWTH, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CorkOakLogBlock.LIVING, REGROWTH);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(CorkOakLogBlock.LIVING);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(CHANCE) == 0) {
            this.regrow(level, pos, state);
        }
    }

    /** One step of the bark's regrowth; the last gives the log its bark back. */
    public void regrow(ServerLevel level, BlockPos pos, BlockState state) {
        int step = state.getValue(REGROWTH);
        BlockState next = step < 2 ? state.setValue(REGROWTH, step + 1) : this.barked.get().withPropertiesOf(state);
        level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(next));
    }
}
