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
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
 * A perennial two blocks tall - hops on their pole, a grapevine on its wires, a coffee shrub - grown through
 * six stages ({@link #AGE} 0 to {@link #RIPE}) and picked by hand when ripe, as sweet berries are: the harvest comes from
 * the loot table {@code nookcask:harvest/<id>} (type block_interact, so a pack can change it) and the plant goes back
 * to {@link Growth#restAge}, to fruit again. Broken, it gives back what it was planted from - two once it is grown, as
 * an old hop crown is divided, a vine's canes cut or a shrub's seed gathered - and its harvest if ripe
 * ({@code nookcask:blocks/<id>}, from the lower half).
 * <p>
 * A staked plant ({@link Growth#doubleFrom} 0) stands two blocks from the day it is planted, a hop's pole being part
 * of it; a shrub grows into its upper block at {@link Growth#doubleFrom}, as Nookworks' corn does. Both halves carry the
 * age, so each is drawn for it. In light of 9 or more a stage comes one random tick in {@link Growth#chance}, asked and
 * told by NeoForge's crop events as vanilla's crops are; bone meal gives a stage.
 */
public abstract class TallPerennialBlock extends DoublePlantBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_5;
    public static final int RIPE = 5;

    /**
     * How a plant grows: from which age it is two blocks tall (0: always), from which it counts as grown (broken, it
     * gives two of what it was planted from), the age picking leaves it at, one random tick in how many grows it, and
     * the blocks it may stand on.
     */
    public record Growth(int doubleFrom, int grownAge, int restAge, int chance, TagKey<Block> soil) {}

    private final Growth growth;
    private final Supplier<? extends ItemLike> planting;
    private final ResourceKey<LootTable> harvest;

    protected TallPerennialBlock(BlockBehaviour.Properties properties, Growth growth, Supplier<? extends ItemLike> planting,
            ResourceKey<LootTable> harvest) {
        super(properties);
        this.growth = growth;
        this.planting = planting;
        this.harvest = harvest;
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AGE);
    }

    public boolean isDouble(int age) {
        return age >= this.growth.doubleFrom;
    }

    public static boolean isRipe(BlockState state) {
        return state.getValue(AGE) >= RIPE;
    }

    // ---- placing and standing ----

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.growth.doubleFrom == 0 ? super.getStateForPlacement(context) : this.defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        if (this.isDouble(state.getValue(AGE))) {
            BlockPos above = pos.above();
            level.setBlockAndUpdate(above, copyWaterloggedFrom(level, above, state.setValue(HALF, DoubleBlockHalf.UPPER)));
        }
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(this.growth.soil);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER && this.isDouble(below.getValue(AGE));
        }
        // the soil has its say first, as it does for any crop (a mod's farmland, Nookworks' Nourished Soil)
        BlockState soil = level.getBlockState(pos.below());
        var decision = soil.canSustainPlant(level, pos.below(), Direction.UP, state);
        if (!decision.isDefault()) {
            return decision.isTrue();
        }
        return this.mayPlaceOn(soil, level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (side.getAxis().isHorizontal()) {
            return state;
        }
        if (this.isDouble(state.getValue(AGE))) {
            return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
        }
        // a young shrub is one block: only its soil holds it
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false;
    }

    /**
     * An upper half set over a plant still one block tall goes again: Nookworks' Planter, and any mover of vanilla's kind
     * ({@link DoublePlantBlock#placeAt}), takes every double plant for two blocks tall from the first.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        BlockState below = level.getBlockState(pos.below());
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER && below.is(this)
                && below.getValue(HALF) == DoubleBlockHalf.LOWER && !this.isDouble(below.getValue(AGE))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    // ---- growing ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(AGE) < RIPE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, 1)) {
            return;
        }
        if (level.getRawBrightness(pos.above(), 0) >= 9
                && CommonHooks.canCropGrow(level, pos, state, random.nextInt(this.growth.chance) == 0)
                && this.grow(level, pos, state)) {
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    /** One stage, reaching into the block above when it becomes two tall - if there is room for it. */
    public boolean grow(ServerLevel level, BlockPos lowerPos, BlockState lower) {
        int age = lower.getValue(AGE) + 1;
        if (age > RIPE || !this.canGrowTo(level, lowerPos, age)) {
            return false;
        }
        this.setAge(level, lowerPos, lower, age);
        level.gameEvent(GameEvent.BLOCK_CHANGE, lowerPos, GameEvent.Context.of(level.getBlockState(lowerPos)));
        return true;
    }

    /** Both halves to {@code age}, the upper half made when the plant becomes two blocks tall at it. */
    protected void setAge(Level level, BlockPos lowerPos, BlockState lower, int age) {
        BlockState grown = lower.setValue(AGE, age);
        level.setBlock(lowerPos, grown, Block.UPDATE_CLIENTS);
        BlockPos upperPos = lowerPos.above();
        BlockState upper = level.getBlockState(upperPos);
        // its own top half, or room for one: a block standing where a lost top half was (taken without the plant being
        // told) is not grown over
        if (this.isDouble(age) && (upper.is(this) || upper.isAir())) {
            BlockState top = upper.is(this) ? upper.setValue(AGE, age)
                    : copyWaterloggedFrom(level, upperPos, grown.setValue(HALF, DoubleBlockHalf.UPPER));
            level.setBlock(upperPos, top, Block.UPDATE_ALL);
        }
    }

    /** Whether it may grow to {@code age}: at two blocks tall, its own top half above it, or room for one. */
    private boolean canGrowTo(LevelReader level, BlockPos lowerPos, int age) {
        if (!this.isDouble(age)) {
            return true;
        }
        BlockState above = level.getBlockState(lowerPos.above());
        return above.is(this) || level.isInsideBuildHeight(lowerPos.above()) && above.isAir();
    }

    /** The lower half's position from either half; null for an upper half that lost its lower. */
    public @Nullable BlockPos lowerOf(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return pos;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.below() : null;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        BlockPos lower = this.lowerOf(level, pos, state);
        if (lower == null) {
            return false;
        }
        int age = level.getBlockState(lower).getValue(AGE);
        return age < RIPE && this.canGrowTo(level, lower, age + 1);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        BlockPos lower = this.lowerOf(level, pos, state);
        if (lower != null) {
            this.grow(level, lower, level.getBlockState(lower));
        }
    }

    // ---- picking ----

    /** Bone meal on an unripe plant is the bone meal's to use; anything else in hand picks a ripe one, as an empty hand. */
    @Override
    protected InteractionResult useItemOn(ItemStack itemStack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        return !isRipe(state) && itemStack.is(Items.BONE_MEAL) ? InteractionResult.PASS
                : super.useItemOn(itemStack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        BlockPos lowerPos = this.lowerOf(level, pos, state);
        if (lowerPos == null || !isRipe(state)) {
            return super.useWithoutItem(state, level, pos, player, hitResult);
        }
        if (level instanceof ServerLevel serverLevel) {
            this.pick(serverLevel, lowerPos, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Picks a ripe plant: its harvest dropped where it was picked ({@code at}), the plant back to its rest age. */
    public void pick(ServerLevel level, BlockPos lowerPos, BlockPos at, @Nullable Player player) {
        BlockState lower = level.getBlockState(lowerPos);
        Block.dropFromBlockInteractLootTable(level, this.harvest, lowerPos, lower, level.getBlockEntity(lowerPos), null, player,
                (server, stack) -> Block.popResource(server, at, stack));
        level.playSound(null, at, DrinkSounds.CROP_PICK.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        this.setAge(level, lowerPos, lower, this.growth.restAge);
        level.gameEvent(GameEvent.BLOCK_CHANGE, lowerPos, GameEvent.Context.of(player, level.getBlockState(lowerPos)));
    }

    // ---- shape ----

    /** The plant's outline at its age, in its own half; the collision is the stake's or none. */
    protected abstract VoxelShape outline(int age, boolean upper);

    protected VoxelShape collision(int age, boolean upper) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.outline(state.getValue(AGE), state.getValue(HALF) == DoubleBlockHalf.UPPER);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.collision(state.getValue(AGE), state.getValue(HALF) == DoubleBlockHalf.UPPER);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(this.planting.get());
    }

    /**
     * Where the stake or pole stands in the way (its collision), no way through for mobs walking, as Nookworks' posts
     * (its DECISIONS, "Mobs' way through"): a sheep or a zombie crossing a row went for the middle of the block and
     * bounced against the stake. Flying, they pass as before.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        if (type == PathComputationType.LAND
                && !this.collision(state.getValue(AGE), state.getValue(HALF) == DoubleBlockHalf.UPPER).isEmpty()) {
            return false;
        }
        return super.isPathfindable(state, type);
    }
}
