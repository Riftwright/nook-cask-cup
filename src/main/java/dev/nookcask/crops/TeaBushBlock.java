package dev.nookcask.crops;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * A tea bush (Camellia sinensis) kept as a tea garden keeps it: pruned low and flat-topped, small dark glossy leaves,
 * and grown bushes beside each other joined into one hedge. Ages: 0 a seedling, 1 a young bush, 2 grown (where plucking
 * leaves it), 3 flushing - the pale new shoots standing up over its top, ready to pluck by hand ("two leaves and a
 * bud"); the harvest is {@code nookcask:harvest/tea_bush}. Broken grown, it gives two seeds (a grown bush flowers and
 * sets seed), and its flush if flushing.
 */
public class TeaBushBlock extends VegetationBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final int FLUSHING = 3;
    public static final int GROWN = 2;
    private static final VoxelShape[] YOUNG = {Block.column(6.0, 0.0, 6.0), Block.column(10.0, 0.0, 10.0)};
    /** The grown bush's body (core and the arms toward joined neighbours), as the model draws it. */
    private static final VoxelShape CORE = Block.box(1.0, 0.0, 1.0, 15.0, 13.0, 15.0);
    private static final java.util.Map<Direction, VoxelShape> ARMS = java.util.Map.of(
            Direction.NORTH, Block.box(1.0, 0.0, 0.0, 15.0, 13.0, 1.0), Direction.SOUTH, Block.box(1.0, 0.0, 15.0, 15.0, 13.0, 16.0),
            Direction.WEST, Block.box(0.0, 0.0, 1.0, 1.0, 13.0, 15.0), Direction.EAST, Block.box(15.0, 0.0, 1.0, 16.0, 13.0, 15.0));
    /**
     * The corner between two joined arms - north-east, south-east, south-west, north-west - which the model fills, so a
     * field is one mound with no pit (tools/models/gen_crop_models.py, tea_bush_corner).
     */
    private static final VoxelShape[] CORNERS = {Block.box(15.0, 0.0, 0.0, 16.0, 13.0, 1.0), Block.box(15.0, 0.0, 15.0, 16.0, 13.0, 16.0),
            Block.box(0.0, 0.0, 15.0, 1.0, 13.0, 16.0), Block.box(0.0, 0.0, 0.0, 1.0, 13.0, 1.0)};

    private final int chance;
    private final java.util.function.Function<BlockState, VoxelShape> shapes;
    private final TagKey<Block> soil;
    private final Supplier<? extends ItemLike> seed;
    private final ResourceKey<LootTable> harvest;

    public TeaBushBlock(BlockBehaviour.Properties properties, int chance, TagKey<Block> soil, Supplier<? extends ItemLike> seed,
            ResourceKey<LootTable> harvest) {
        super(properties);
        this.chance = chance;
        this.soil = soil;
        this.seed = seed;
        this.harvest = harvest;
        this.registerDefaultState(Ties.untied(this.stateDefinition.any().setValue(AGE, 0)));
        this.shapes = this.getShapeForEachState(TeaBushBlock::shapeOf);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, Ties.NORTH, Ties.EAST, Ties.SOUTH, Ties.WEST);
    }

    /** Grown bushes side by side grow into one hedge; a young one stands apart until it is grown. */
    private BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(AGE) < GROWN) {
            return Ties.untied(state);
        }
        return Ties.tie(state, level, pos, (beside, side) -> beside.getBlock() instanceof TeaBushBlock && beside.getValue(AGE) >= GROWN);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.connect(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(this.soil);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
        return updated.is(this) && side.getAxis().isHorizontal() ? this.connect(updated, level, pos) : updated;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Ties.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return Ties.mirror(state, mirror);
    }

    // ---- growing ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < FLUSHING;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos.above(), 0) >= 9
                && CommonHooks.canCropGrow(level, pos, state, random.nextInt(this.chance) == 0)) {
            this.setAge(level, pos, state, state.getValue(AGE) + 1);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    private void setAge(Level level, BlockPos pos, BlockState state, int age) {
        BlockState grown = this.connect(state.setValue(AGE, age), level, pos);
        level.setBlock(pos, grown, Block.UPDATE_ALL);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(grown));
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(AGE) < FLUSHING;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        this.setAge(level, pos, state, Math.min(FLUSHING, state.getValue(AGE) + 1));
    }

    // ---- plucking ----

    @Override
    protected InteractionResult useItemOn(ItemStack itemStack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        return state.getValue(AGE) < FLUSHING && itemStack.is(Items.BONE_MEAL) ? InteractionResult.PASS
                : super.useItemOn(itemStack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (state.getValue(AGE) < FLUSHING) {
            return super.useWithoutItem(state, level, pos, player, hitResult);
        }
        if (level instanceof ServerLevel serverLevel) {
            this.pluck(serverLevel, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Plucks a flushing bush: its shoots dropped, the bush back to grown. */
    public void pluck(ServerLevel level, BlockPos pos, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        Block.dropFromBlockInteractLootTable(level, this.harvest, pos, state, null, null, player,
                (server, stack) -> Block.popResource(server, pos, stack));
        level.playSound(null, pos, DrinkSounds.CROP_PICK.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.2F);
        BlockState plucked = state.setValue(AGE, GROWN);
        level.setBlock(pos, plucked, Block.UPDATE_CLIENTS);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, plucked));
    }

    // ---- shape ----

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    private static VoxelShape shapeOf(BlockState state) {
        int age = state.getValue(AGE);
        if (age < GROWN) {
            return YOUNG[age];
        }
        VoxelShape shape = CORE;
        for (var side : Ties.BY_DIRECTION.entrySet()) {
            if (state.getValue(side.getValue())) {
                shape = Shapes.or(shape, ARMS.get(side.getKey()));
            }
        }
        Direction side = Direction.NORTH;
        for (VoxelShape corner : CORNERS) {
            Direction next = side.getClockWise();
            if (state.getValue(Ties.BY_DIRECTION.get(side)) && state.getValue(Ties.BY_DIRECTION.get(next))) {
                shape = Shapes.or(shape, corner);
            }
            side = next;
        }
        return shape;
    }

    /** A grown hedge is walked round, as a hedge is; a young bush is stepped over. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AGE) < GROWN ? Shapes.empty() : this.getShape(state, level, pos, context);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(this.seed.get());
    }

    /** Grown, a hedge in the way (its collision): no way through for mobs walking, which go round or over a tea field. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        if (type == PathComputationType.LAND && state.getValue(AGE) >= GROWN) {
            return false;
        }
        return super.isPathfindable(state, type);
    }
}
