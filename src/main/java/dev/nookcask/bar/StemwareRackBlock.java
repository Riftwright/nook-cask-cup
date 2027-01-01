package dev.nookcask.bar;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkBar;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Stemware Rack (the user, 2026-12-08: 「ワイングラス逆さまにしてはめるレール」): black iron hangers on a board hung under a ceiling or
 * anything a lantern hangs from, Wine Glasses slid in upside down between them by their feet - two slots, three glasses
 * down each, six to a block - and taken back out with an empty hand. The hangers run the way the player looked as they
 * hung it ({@link #AXIS}), so the glasses slide in away from them; racks in a row along that way are one long rack, the
 * lips turned down only where the row ends ({@link #CAP_MIN}, {@link #CAP_MAX}), and racks side by side are one wide one. What slides in is {@link DrinkBar#STEMWARE}; the glasses are drawn by
 * StemwareRackRenderer, each its own block model turned over.
 * <p>
 * Geometry (tools/models/gen_bar.py, axis z; the user, 2026-12-09, with a photograph: black iron hangers under a shelf):
 * a board of the wood from y 15 to the ceiling, four black iron T-hangers under it along the axis at x 2, 6, 10 and 14,
 * their lips at y 12 to 13 the feet rest on, a slot at x 4 and at x 12 (the stem through a gap two pixels wide), glasses at z 3, 8 and 13, each
 * hanging from its foot at y 13 down to its rim at 6.
 */
public class StemwareRackBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** An end board where the row ends: at the low end of the axis (north or west), and at the high end. */
    public static final BooleanProperty CAP_MIN = BooleanProperty.create("cap_min");
    public static final BooleanProperty CAP_MAX = BooleanProperty.create("cap_max");
    public static final int PLACES = 6;
    /** Where a glass's foot sits, in pixels up: on the lips, and its rim. */
    public static final double FOOT_TOP = 13;
    public static final double RIM = 6;
    private static final double[] SLOTS = {4, 12};
    private static final double[] ALONG = {3, 8, 13};
    private static final VoxelShape RACK = Block.box(0, 12, 0, 16, 16, 16);

    public StemwareRackBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(CAP_MIN, true).setValue(CAP_MAX, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, CAP_MIN, CAP_MAX);
    }

    /** Where glass {@code place} hangs, in pixels: x, its foot's top, z. Two slots across the axis, three down each. */
    public static double[] spot(Direction.Axis axis, int place) {
        double across = SLOTS[place / 3];
        double along = ALONG[place % 3];
        return axis == Direction.Axis.X ? new double[] {along, FOOT_TOP, across} : new double[] {across, FOOT_TOP, along};
    }

    /** The room the glass at {@code place} hangs in, from its rim to the lips over its foot. */
    public static AABB room(Direction.Axis axis, int place) {
        double[] at = spot(axis, place);
        return Block.box(at[0] - 2.25, RIM, at[2] - 2.25, at[0] + 2.25, FOOT_TOP, at[2] + 2.25).bounds();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
        return capped(state, context.getLevel(), context.getClickedPos());
    }

    /** The end boards as the racks along its axis have them: none where another runs on the same way. */
    static BlockState capped(BlockState state, LevelReader level, BlockPos pos) {
        Direction.Axis axis = state.getValue(AXIS);
        Direction min = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE);
        return state.setValue(CAP_MIN, !runsOn(level.getBlockState(pos.relative(min)), axis))
                .setValue(CAP_MAX, !runsOn(level.getBlockState(pos.relative(min.getOpposite())), axis));
    }

    private static boolean runsOn(BlockState other, Direction.Axis axis) {
        return other.getBlock() instanceof StemwareRackBlock && other.getValue(AXIS) == axis;
    }

    /** Hung from a ceiling, the underside of a block a lantern hangs from, or a chain. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return Block.canSupportCenter(level, pos.above(), Direction.DOWN) || above.getBlock() instanceof ChainBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (side == Direction.UP && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return side.getAxis() == state.getValue(AXIS) ? capped(state, level, pos) : state;
    }

    /** Aimed at: the hangers, and each glass hanging. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int hung = 0;
        if (level.getBlockEntity(pos) instanceof StemwareRackBlockEntity rack) {
            for (int place = 0; place < PLACES; place++) {
                hung |= rack.item(place).isEmpty() ? 0 : 1 << place;
            }
        }
        VoxelShape[] known = HUNG[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1];
        if (known[hung] == null) {
            VoxelShape shape = RACK;
            for (int place = 0; place < PLACES; place++) {
                if ((hung & 1 << place) != 0) {
                    double[] at = spot(state.getValue(AXIS), place);
                    shape = Shapes.or(shape, Block.box(at[0] - 1.5, RIM, at[2] - 1.5, at[0] + 1.5, 12, at[2] + 1.5));
                }
            }
            known[hung] = shape;
        }
        return known[hung];
    }

    /** What is aimed at, by the axis and which places have a glass: asked for several times a frame, so each made once. */
    private static final VoxelShape[][] HUNG = new VoxelShape[2][1 << PLACES];

    /** Walked against: the hangers; the glasses hang over a head without stopping it. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RACK;
    }

    /** A glass slid in where it is aimed; one of the stack, in creative none. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        // a glass with a drink in it (one taken up from the table) is not hung upside down: it is set down as any glass
        if (!(level.getBlockEntity(pos) instanceof StemwareRackBlockEntity rack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!rack.holds(stack)) {
            ShownSlotsBlockEntity.notHere(player, stack, "message.nookcask.rack.wine_glasses_only");
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        int place = rack.at(hit.getLocation(), false);
        if (place < 0) {
            return InteractionResult.CONSUME; // taken: the end of the click, not a glass set down beside it
        }
        if (!level.isClientSide()) {
            rack.put(place, stack);
            stack.consume(1, player);
            level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.6F, 1.4F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** An empty hand takes back the glass aimed at. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof StemwareRackBlockEntity rack)) {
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
            level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.5F, 1.6F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            boolean min = state.getValue(CAP_MIN);
            boolean max = state.getValue(CAP_MAX);
            Direction.Axis turned = state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            // a quarter turn clockwise takes north (z's low end) to east (x's high end) and east to south (x's high end to
            // z's): the ends change over for a rack along z turned clockwise, or along x turned the other way
            boolean swap = (state.getValue(AXIS) == Direction.Axis.Z) == (rotation == Rotation.CLOCKWISE_90);
            return state.setValue(AXIS, turned).setValue(CAP_MIN, swap ? max : min).setValue(CAP_MAX, swap ? min : max);
        }
        if (rotation == Rotation.CLOCKWISE_180) {
            return state.setValue(CAP_MIN, state.getValue(CAP_MAX)).setValue(CAP_MAX, state.getValue(CAP_MIN));
        }
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        boolean flips = mirror == Mirror.FRONT_BACK && state.getValue(AXIS) == Direction.Axis.X
                || mirror == Mirror.LEFT_RIGHT && state.getValue(AXIS) == Direction.Axis.Z;
        return flips ? state.setValue(CAP_MIN, state.getValue(CAP_MAX)).setValue(CAP_MAX, state.getValue(CAP_MIN)) : state;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.AIR;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StemwareRackBlockEntity(pos, state);
    }
}
