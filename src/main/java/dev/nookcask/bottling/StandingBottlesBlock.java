package dev.nookcask.bottling;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import dev.nookcask.bar.ShownSlotsBlockEntity;
import dev.nookcask.registry.DrinkBottling;
import dev.nookworks.registry.ModSounds;
import dev.nookworks.rope.HeldClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Bottles of ours set down on a table, a counter or a shelf (the drinks add-on: a wine bottle among the glasses), one to
 * three to a block, each standing as its own model shows it ({@link dev.nookcask.client.StandingBottlesRenderer}).
 * A bottle is set down by a sneaking use on the top of a block, or by a use on bottles already standing; an empty hand
 * takes back the one aimed at, as it was (what is left in it, too); broken, they drop. Not in adventure mode.
 */
public class StandingBottlesBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final int MOST = 3;
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 1, MOST);
    /** Where each stands by how many there are, facing north, in pixels. */
    public static final double[][][] SPOTS = {{{8, 8}}, {{5.5, 8}, {10.5, 8.5}}, {{4.5, 6.5}, {11, 6}, {8, 11}}};
    /** Half a bottle's width, and its height, in pixels: the box round each. */
    static final double HALF = 2.5;
    static final double TALL = 11.5;
    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public StandingBottlesBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COUNT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COUNT);
    }

    /** Where each bottle of {@code state} stands, in pixels, turned with the block. */
    public static double[][] spots(BlockState state) {
        double[][] north = SPOTS[state.getValue(COUNT) - 1];
        double[][] turned = new double[north.length][];
        for (int i = 0; i < north.length; i++) {
            double x = north[i][0];
            double z = north[i][1];
            turned[i] = switch (state.getValue(FACING)) {
                case EAST -> new double[] {16 - z, x};
                case SOUTH -> new double[] {16 - x, 16 - z};
                case WEST -> new double[] {z, 16 - x};
                default -> new double[] {x, z};
            };
        }
        return turned;
    }

    /**
     * {@code context}'s bottle set down: on bottles standing there, else on the top of the block clicked, facing whoever
     * sets it down. PASS when there is no room or nothing to stand on.
     */
    public static InteractionResult setDown(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player != null && !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = context.getClickedPos();
        if (level.getBlockState(clicked).getBlock() instanceof StandingBottlesBlock) {
            return addTo(level, clicked, player, context.getItemInHand());
        }
        BlockPos at = clicked.above();
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        if (level.getBlockState(at).getBlock() instanceof StandingBottlesBlock) {
            return addTo(level, at, player, context.getItemInHand());
        }
        if (!level.getBlockState(at).canBeReplaced() || !Block.canSupportCenter(level, clicked, Direction.UP)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockState state = DrinkBottling.STANDING_BOTTLES.get().defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
        level.setBlock(at, state, Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof StandingBottlesBlockEntity bottles) {
            bottles.add(context.getItemInHand());
            context.getItemInHand().consume(1, player);
        }
        set(level, at, player);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult addTo(Level level, BlockPos pos, @Nullable Player player, ItemStack held) {
        BlockState state = level.getBlockState(pos);
        if (state.getValue(COUNT) >= MOST || !(level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles) || bottles.count() >= MOST) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // the state first: the block entity's update is drawn with the spots of the count it goes to
        level.setBlock(pos, state.setValue(COUNT, bottles.count() + 1), Block.UPDATE_ALL);
        bottles.add(held);
        held.consume(1, player);
        set(level, pos, player);
        return InteractionResult.SUCCESS;
    }

    private static void set(Level level, BlockPos pos, @Nullable Player player) {
        level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
    }

    /**
     * Another bottle of ours used on them is set down beside them; with no room, the click ends there (it is not drunk
     * from).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof StandingBottleItem) {
            if (!player.mayBuild()) {
                return InteractionResult.CONSUME; // it could not be taken back
            }
            InteractionResult added = addTo(level, pos, player, stack);
            return added == InteractionResult.PASS ? InteractionResult.CONSUME : added;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** An empty hand takes back the bottle aimed at; the last one taken, the block goes. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild()
                || !(level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles) || bottles.count() == 0) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (HeldClick.emptied(player)) {
            return InteractionResult.SUCCESS; // the press that set the last one down, held on
        }
        ItemStack taken = bottles.take(placeAt(state, pos, hit));
        int left = bottles.count();
        if (left == 0) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, state.setValue(COUNT, left), Block.UPDATE_ALL);
        }
        ShownSlotsBlockEntity.give(player, taken);
        level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        return InteractionResult.SUCCESS;
    }

    /** The bottle nearest where {@code hit} landed. */
    static int placeAt(BlockState state, BlockPos pos, BlockHitResult hit) {
        double[][] spots = spots(state);
        double x = (hit.getLocation().x - pos.getX()) * 16;
        double z = (hit.getLocation().z - pos.getZ()) * 16;
        int best = 0;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < spots.length; i++) {
            double d = (spots[i][0] - x) * (spots[i][0] - x) + (spots[i][1] - z) * (spots[i][1] - z);
            if (d < nearest) {
                nearest = d;
                best = i;
            }
        }
        return best;
    }

    /** With a player aiming at it, the pick-block key gives the bottle aimed at, as it is. */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        if (level.getBlockEntity(pos) instanceof StandingBottlesBlockEntity bottles
                && player.pick(player.blockInteractionRange(), 1.0F, false) instanceof BlockHitResult hit && hit.getBlockPos().equals(pos)) {
            ItemStack bottle = bottles.bottle(placeAt(state, pos, hit));
            if (!bottle.isEmpty()) {
                return bottle.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, s -> {
            VoxelShape shape = Shapes.empty();
            for (double[] spot : spots(s)) {
                shape = Shapes.or(shape, Block.box(Math.max(0, spot[0] - HALF), 0, Math.max(0, spot[1] - HALF),
                        Math.min(16, spot[0] + HALF), TALL, Math.min(16, spot[1] + HALF)));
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

    /** Drawn by its renderer alone: the block has no model but its breaking bits. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StandingBottlesBlockEntity(pos, state);
    }
}
