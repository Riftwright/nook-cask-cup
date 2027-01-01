package dev.nookcask.bar;

import java.util.Map;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Back Bar Shelf: the shelves behind a bar, two tiers of bottles in front of a plain wooden back, three to a tier - any bottle
 * that can be set down (Nookworks' set-down bottles: potions, honey, oil, the drinks' bottles; data map
 * {@code nookworks:placed_bottle}), each shown as it stands set down, in its colour, by BackBarShelfRenderer. A bottle is
 * put in the place it is aimed at, and nowhere else; an empty hand takes back the one aimed at. Shelves side by
 * side facing the same way are one long shelf: no side panels stand between them and the back runs on ({@link #LEFT},
 * {@link #RIGHT}: joined on that side, as someone in front of it sees it).
 * <p>
 * Geometry (tools/models/gen_bar.py, facing north, its back to the south): a back of upright boards, a
 * floor board, a middle shelf at 8 and a crown at the top, from z 8 to the back; bottles at x 8 and 16/3 either side of
 * it, standing at y 1 and 9.
 */
public class BackBarShelfBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final int PLACES = 6;
    /** Each tier's floor, in pixels up. */
    public static final double[] TIERS = {1, 9};
    /** The board over each tier: the middle shelf's underside, the crown's (tools/models/gen_bar.py). */
    private static final double[] OVER = {8, 15};
    /** The bottles across a tier: evenly, so a row of shelves is one even row. */
    private static final double[] ACROSS = {8 - 16 / 3.0, 8, 8 + 16 / 3.0};
    /** How far out from the back the bottles stand, in pixels, facing north. */
    private static final double DEPTH = 11.5;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 7, 16, 16, 16));

    public BackBarShelfBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT, RIGHT);
    }

    /** The height, in pixels, a bottle standing at {@code y} (a tier's floor, {@link #TIERS}) has under the board over it. */
    public static double headroom(double y) {
        int tier = y < TIERS[1] ? 0 : 1;
        return OVER[tier] - TIERS[tier] - 0.25;
    }

    /** Where bottle {@code place} stands, in pixels: three on the lower tier, then three on the upper, turned with it. */
    public static double[] spot(Direction facing, int place) {
        double x = ACROSS[place % 3];
        double y = TIERS[place / 3];
        return switch (facing) {
            case SOUTH -> new double[] {16 - x, y, 16 - DEPTH};
            case EAST -> new double[] {16 - DEPTH, y, x};
            case WEST -> new double[] {DEPTH, y, 16 - x};
            default -> new double[] {x, y, DEPTH};
        };
    }

    /** The room a bottle at {@code place} stands in: a third of a tier, under the board over it. */
    public static AABB room(Direction facing, int place) {
        double x = ACROSS[place % 3];
        int tier = place / 3;
        return dev.nookcask.machine.Shapes.turn(Block.box(x - 2.6, TIERS[tier], 8.5, x + 2.6, OVER[tier], 14), facing).bounds();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return joined(state, context.getLevel(), context.getClickedPos());
    }

    static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return state.setValue(LEFT, facesAs(level, pos.relative(facing.getClockWise()), facing))
                .setValue(RIGHT, facesAs(level, pos.relative(facing.getCounterClockWise()), facing));
    }

    private static boolean facesAs(BlockGetter level, BlockPos at, Direction facing) {
        BlockState there = level.getBlockState(at);
        return there.getBlock() instanceof BackBarShelfBlock && there.getValue(FACING) == facing;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side.getAxis() != state.getValue(FACING).getAxis() && side.getAxis().isHorizontal() ? joined(state, level, pos) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** A bottle put in the place aimed at; one of the stack, in creative none. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BackBarShelfBlockEntity shelf)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!shelf.holds(stack)) {
            if (hit.getDirection() == state.getValue(FACING)) { // (on its top or beside it a glass may stand)
                ShownSlotsBlockEntity.notHere(player, stack, "message.nookcask.rack.bottles_only");
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        int place = shelf.at(hit.getLocation(), false);
        if (place < 0) {
            return InteractionResult.CONSUME; // taken: the end of the click, not the bottle drunk or set down
        }
        if (!level.isClientSide()) {
            shelf.put(place, stack);
            stack.consume(1, player);
            level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.6F, 1.3F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** An empty hand takes back the bottle aimed at. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof BackBarShelfBlockEntity shelf)) {
            return InteractionResult.PASS;
        }
        int place = shelf.at(hit.getLocation(), true);
        if (place < 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (HeldClick.emptied(player)) {
                return InteractionResult.SUCCESS; // the press that put the last one in, held on
            }
            ShownSlotsBlockEntity.give(player, shelf.take(place));
            level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.5F, 1.5F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state
                : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BackBarShelfBlockEntity(pos, state);
    }

    /**
     * It stands in its block's space without filling it: no way through to mobs' pathfinding, as Nookworks' own such
     * blocks (its DECISIONS, "Mobs' way through"), or they plan their way through it and walk into it.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
