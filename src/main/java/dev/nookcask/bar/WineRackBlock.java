package dev.nookcask.bar;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.rope.HeldClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.util.RandomSource;
import java.util.Map;

/**
 * A Wine Rack, a stacking wooden rack as the user's photograph shows one (2026-12-09): two tiers a block, three bottles a
 * tier lying front to back on a front rail and a scalloped back rail, their necks out over the front, as wine is kept -
 * any bottle that can be set down (data map {@code nookworks:placed_bottle}), drawn by BottleSlotsRenderer. Racks side by
 * side facing the same way are one long rack, an end board only where the row ends ({@link #LEFT}, {@link #RIGHT}:
 * joined on that side, as someone in front sees it - left is east facing north); stacked, one tall one. A bottle goes into
 * the place aimed at, and nowhere else; an empty hand takes back the one aimed at. It is a container too: a
 * hopper under it takes the bottles out, one over it or beside it puts them in, a pipe or a sorter of another mod's as
 * from a chest, and a comparator reads how full it is.
 * <p>
 * Geometry (tools/models/gen_bar.py, facing north): tiers at y 0 and 8, the front rail z 2 to 4, the back rail z 9 to
 * 11; the bottles at x 3, 8 and 13, their middles 4 px over their tier's foot; end boards a pixel thick at x 0 and 15.
 */
public class WineRackBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final int PLACES = 6;
    /** The bottles' places across, and their middles' heights (a tier's foot and four), in pixels. */
    private static final double[] ACROSS = {3, 8, 13};
    private static final double[] UP = {4, 12};
    private static final Map<Direction, VoxelShape> SHAPES = net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(Block.box(0, 0, 1, 16, 16, 12));

    public WineRackBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT, RIGHT);
    }

    /**
     * The middle of place {@code place}'s mouth (where a bottle's cork is), in pixels: three across the lower tier (left
     * to right as one in front sees it), then the upper; z (or x) is the front face.
     */
    public static double[] spot(Direction facing, int place) {
        double across = ACROSS[place % 3];
        double y = UP[place / 3];
        // facing north, one in front looks south: their left is east, so the first cubby is at the east
        double x = 16 - across;
        return switch (facing) {
            case SOUTH -> new double[] {16 - x, y, 16};
            case EAST -> new double[] {16, y, x};
            case WEST -> new double[] {0, y, 16 - x};
            default -> new double[] {x, y, 0};
        };
    }

    /** The room a bottle at {@code place} lies in: a third of a tier, from the corks to the back rail. */
    public static AABB room(Direction facing, int place) {
        double x = 16 - ACROSS[place % 3], y = UP[place / 3];
        return dev.nookcask.machine.Shapes.turn(Block.box(x - 2.5, y - 3.5, 0.5, x + 2.5, y + 3.5, 12), facing).bounds();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()), context.getLevel(),
                context.getClickedPos());
    }

    /** Joined on a side where a rack beside it faces the same way: its end board there is left off. */
    static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return state.setValue(LEFT, facesAs(level, pos.relative(facing.getClockWise()), facing))
                .setValue(RIGHT, facesAs(level, pos.relative(facing.getCounterClockWise()), facing));
    }

    private static boolean facesAs(BlockGetter level, BlockPos at, Direction facing) {
        BlockState there = level.getBlockState(at);
        return there.getBlock() instanceof WineRackBlock && there.getValue(FACING) == facing;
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

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state
                : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    /** A bottle into the cubby aimed at; one of the stack, in creative none. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WineRackBlockEntity rack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!rack.holds(stack)) {
            if (hit.getDirection() == state.getValue(FACING)) { // (on its top or beside it a glass may stand)
                ShownSlotsBlockEntity.notHere(player, stack, "message.nookcask.rack.bottles_only");
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        int place = rack.at(hit.getLocation(), false);
        if (place < 0) {
            return InteractionResult.CONSUME; // taken: the end of the click
        }
        if (!level.isClientSide()) {
            rack.put(place, stack);
            stack.consume(1, player);
            level.playSound(null, pos, DrinkSounds.WINE_RACK_SLIDE.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** An empty hand draws out the bottle aimed at. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof WineRackBlockEntity rack)) {
            return InteractionResult.PASS;
        }
        int place = rack.at(hit.getLocation(), true);
        if (place < 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (HeldClick.emptied(player)) {
                return InteractionResult.SUCCESS; // the press that put the last one in, held on
            }
            ShownSlotsBlockEntity.give(player, rack.take(place));
            level.playSound(null, pos, DrinkSounds.WINE_RACK_SLIDE.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof WineRackBlockEntity rack ? AbstractContainerMenu.getRedstoneSignalFromContainer(rack) : 0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WineRackBlockEntity(pos, state);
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
