package dev.nookcask.drink;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.cooking.TrayBlock;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.registry.ModSounds;
import dev.nookworks.rope.HeldClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Saucers with no cup on them ({@link Saucers}), one to four to a block where the cups' own are, set down and taken up as the cups:
 * one more beside the last with a plain use, up again into a sneaking player's empty hand.
 */
public class SaucerBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty COUNT = TablewareBlock.COUNT;
    public static final int MOST = 4;
    /** Half a saucer's width, and how high a cup stands on it, in pixels (tools/models/gen_vessels.py). */
    public static final double HALF = 3;
    public static final double TOP = 0.5;

    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public SaucerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COUNT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COUNT);
    }

    /** Another clicked onto them joins them; else a new one, facing whoever sets it down. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        return there.is(this) ? there.setValue(COUNT, Math.min(MOST, there.getValue(COUNT) + 1))
                : this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return !context.isSecondaryUseActive() && context.getItemInHand().is(this.asItem()) && state.getValue(COUNT) < MOST
                || super.canBeReplaced(state, context);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, saucers -> {
            VoxelShape shape = Shapes.empty();
            for (double[] at : Saucers.spots(saucers.getValue(COUNT), saucers.getValue(FACING))) {
                shape = Shapes.or(shape, Block.box(at[0] - HALF, 0, at[1] - HALF, at[0] + HALF, TOP, at[1] + HALF));
            }
            return shape;
        });
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    /** One is taken up, as a cup is: a plain click with an empty hand is for a drink. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || HeldClick.emptied(player)) {
            return InteractionResult.SUCCESS; // on the server: the press that put the last one there, held on
        }
        int left = state.getValue(COUNT) - 1;
        level.setBlock(pos, left == 0 ? Blocks.AIR.defaultBlockState() : state.setValue(COUNT, left), Block.UPDATE_ALL);
        ItemStack taken = new ItemStack(DrinkVessels.SAUCER.get());
        if (!player.getInventory().add(taken)) {
            player.drop(taken, false, Prediction.PREDICTED);
        }
        TrayBlock.keepHandEmpty(player.getInventory());
        level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        return InteractionResult.SUCCESS;
    }
}
