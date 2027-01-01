package dev.nookcask.kitchen;

import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wheel of cheese, as the Basket Press turns the curd out (something to go with the wine: the user, 2026-12-22, 「ワインのおつまみに
 * チーズも作りたいよね」). Set down anywhere it ripens by itself, white to straw to gold in about two in-game days; taken up whole it is
 * as ripe as it was. An empty hand cuts a quarter off it: fresh cheese until it is ripe, aged cheese then.
 */
public class CheeseWheelBlock extends Block {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final int RIPE = 3;
    /** The quarters left of it. */
    public static final IntegerProperty SLICES = IntegerProperty.create("slices", 1, 4);
    public static final int WHOLE = 4;
    /** One random tick in so many brings it on a stage: a random tick comes every 1,365 ticks or so, and it has three to go in two days. */
    public static final int CHANCE = 12;
    /** Its quarters in the order they stay: the last one left is to the north-west. */
    private static final VoxelShape[] QUARTERS = {Block.box(2, 0, 2, 8, 6, 8), Block.box(8, 0, 2, 14, 6, 8), Block.box(2, 0, 8, 8, 6, 14),
            Block.box(8, 0, 8, 14, 6, 14)};
    private static final VoxelShape[] SHAPES = new VoxelShape[WHOLE + 1];

    static {
        VoxelShape shape = Shapes.empty();
        for (int slices = 1; slices <= WHOLE; slices++) {
            shape = Shapes.or(shape, QUARTERS[slices - 1]);
            SHAPES[slices] = shape.optimize();
        }
    }

    public CheeseWheelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0).setValue(SLICES, WHOLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, SLICES);
    }

    /** A quarter of it, as ripe as it is. */
    public static ItemStack slice(BlockState state) {
        return new ItemStack(state.getValue(AGE) >= RIPE ? DrinkKitchen.AGED_CHEESE.get() : DrinkKitchen.CHEESE.get());
    }

    // ---- ripening ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < RIPE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) < RIPE && random.nextInt(CHANCE) == 0) {
            level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), Block.UPDATE_ALL);
        }
    }

    /** How far it is, as a cask tells of its whisky: read where Jade shows it (nothing is seen of it for ten minutes and more). */
    public static Component ripening(BlockState state) {
        int age = state.getValue(AGE);
        return age >= RIPE ? Component.translatable("nookcask.cheese_wheel.ripe")
                : Component.translatable("nookcask.cheese_wheel.ripening", Math.round(age * 100.0F / RIPE));
    }

    // ---- cut ----

    /** The slice cut last in the hand, the next one is laid to it. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        ItemStack slice = slice(state);
        if (hand == InteractionHand.MAIN_HAND && ItemStack.isSameItemSameComponents(stack, slice) && stack.getCount() < stack.getMaxStackSize()) {
            if (!level.isClientSide()) {
                stack.grow(1);
                this.cut(state, level, pos, player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, slice(state));
            this.cut(state, level, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    private void cut(BlockState state, Level level, BlockPos pos, Player player) {
        int left = state.getValue(SLICES) - 1;
        if (left <= 0) {
            level.removeBlock(pos, false);
            level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        } else {
            level.setBlock(pos, state.setValue(SLICES, left), Block.UPDATE_ALL);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        level.playSound(null, pos, DrinkSounds.CHEESE_CUT.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    // ---- as it stands ----

    /** Picked, it is as ripe as it stands there, as when it is broken; and so Jade draws it. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack wheel = super.getCloneItemStack(level, pos, state, includeData);
        if (state.getValue(AGE) > 0) {
            wheel.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(AGE, state));
        }
        return wheel;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SLICES)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP) || Block.canSupportRigidBlock(level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }
}
