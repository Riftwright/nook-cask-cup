package dev.nookcask.bar;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nookcask.drink.HandDrinks;
import dev.nookcask.machine.CupStand;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkSounds;
import dev.nookcask.registry.DrinkTags;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * A Beer Tap: a beer engine, as a pub draws its ale with - set on a counter top, a wooden plinth with a tall handle on it
 * (its clip in the colour of what is on tap) and a brass swan neck reaching forward ({@link #FACING}) over its own drip
 * tray, where the glass is set ({@link CupStand}; the user, 2026-12-20: a cup belongs in what pours it, and two taps face to
 * face joined their necks into one arch while they reached over the block in front). It draws from a Keg - or any tank -
 * under the counter it stands on (up to {@link BeerTapBlockEntity#REACH} blocks down).
 * <p>
 * An empty glass, mug or cup in hand is set under the spout; its handle pulled - a click on the tap -, it pours a glass's
 * worth, {@link #GLASS} mB, the handle held back while the stream runs ({@link #POURING}); the full glass is taken up in
 * the hand. With a stack of glasses in hand the same clicks go on: the full one into the inventory, the next one set.
 * Nothing to pour into, or nothing to draw, it says so and pours nothing.
 * <p>
 * Geometry (tools/models/gen_bar_more.py, facing north): the glass on the tray at z 3 as on every machine that pours, the
 * plinth behind it, the handle on the plinth pulled back (south) while it pours; all of it inside its own block.
 */
public class BeerTapBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty POURING = BooleanProperty.create("pouring");
    /** A glass's worth, in mB: a bottle's, as Nookworks pours one bottle into one glass. */
    public static final int GLASS = CupStand.CUP;
    /** How long the handle is held and the stream runs, in ticks. */
    public static final int POUR_TICKS = CupStand.POUR;
    /** The tray, the plinth, the handle on it, the neck's riser and the neck with its spout, facing north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(Block.box(4, 0, 0, 12, 1, 8),
            Block.box(5, 0, 8, 11, 3.5, 15), Block.box(6.5, 3.5, 9.5, 9.5, 15.5, 12.5), Block.box(7, 3.5, 8, 9, 11, 9), Block.box(7, 8, 2, 9, 11, 8)));
    /** With a glass on the tray, found by a look at it and not only where the neck stands behind it. */
    private static final Map<Direction, VoxelShape> SERVING = Shapes.rotateHorizontal(Shapes.or(SHAPES.get(Direction.NORTH), Block.box(6, 1, 1, 10, 8, 5)));
    /** The handle, as a click finds it: from here back, facing north, in pixels; in front of it is the glass. */
    private static final double HANDLE_FROM = 9;

    public BeerTapBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POURING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POURING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof BeerTapBlockEntity tap && tap.glass().stands() ? SERVING.get(state.getValue(FACING))
                : SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (HandDrinks.in(stack) != null) {
            return InteractionResult.PASS; // a full glass in the hand is drunk, whatever is aimed at
        }
        if (!CupStand.vessel(stack) || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof BeerTapBlockEntity tap)) {
            return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        }
        if (!level.isClientSide() && !tap.glass().pouring()) {
            if (!tap.glass().isEmpty() && !tap.glass().full()) {
                this.pull(level, pos, state, player);
            } else {
                ItemStack full = tap.glass().take();
                tap.setGlass(stack.copyWithCount(1));
                stack.consume(1, player);
                if (!full.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(full, Prediction.SERVER_ONLY);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Whatever else is held, a click works it: its handle, or the glass under its spout. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !(level.getBlockEntity(pos) instanceof BeerTapBlockEntity tap)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || tap.glass().pouring()) {
            return InteractionResult.SUCCESS;
        }
        boolean back = player.isSecondaryUseActive() && !tap.glass().isEmpty();
        boolean handle = dev.nookcask.machine.Shapes.pixels(hit.getLocation(), pos, state.getValue(FACING)).z >= HANDLE_FROM;
        if (back || tap.glass().full() && !handle) {
            ItemStack glass = tap.glass().take();
            level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, glass);
            } else {
                player.getInventory().placeItemBackInInventory(glass, Prediction.SERVER_ONLY);
            }
            return InteractionResult.SUCCESS;
        }
        this.pull(level, pos, state, player);
        return InteractionResult.SUCCESS;
    }

    private void pull(Level level, BlockPos pos, BlockState state, Player player) {
        Component refused = pour(level, pos, state);
        if (refused != null) {
            player.sendOverlayMessage(refused);
            level.playSound(null, pos, DrinkSounds.BEER_TAP_PULL.get(), SoundSource.BLOCKS, 0.4F, 0.8F);
        } else {
            level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
        }
    }

    /**
     * Pours a glass's worth from what the tap at {@code pos} draws from into the empty glass under its spout, on the server
     * - as soon as it stands there, one still sliding in; null when it did, else why it did not.
     */
    public static @Nullable Component pour(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof BeerTapBlockEntity tap)
                || !CupStand.vessel(tap.glass().cup())) {
            return Component.translatable(level.getBlockEntity(pos) instanceof BeerTapBlockEntity tap && !tap.glass().isEmpty()
                    ? "message.nookcask.beer_tap.all_full" : "message.nookcask.beer_tap.no_glass");
        }
        ResourceHandler<FluidResource> source = BeerTapBlockEntity.source(level, pos);
        FluidResource kind = BeerTapBlockEntity.firstIn(source, GLASS);
        if (source == null || kind.isEmpty()) {
            return Component.translatable(source == null ? "message.nookcask.beer_tap.no_keg" : "message.nookcask.beer_tap.dry");
        }
        Fluid fluid = kind.getFluid();
        if (!TablewareDrinks.servable(fluid)) {
            return Component.translatable("message.nookcask.beer_tap.cannot_serve", fluid.getDescription());
        }
        if (!tap.glass().waits()) {
            tap.pullWhenThere();
            return null;
        }
        try (Transaction pouring = Transaction.openRoot()) {
            if (source.extract(kind, GLASS, pouring) < GLASS) {
                return Component.translatable("message.nookcask.beer_tap.dry");
            }
            pouring.commit();
        }
        tap.glass().pour(server, pos, fluid, (fluid.defaultFluidState().is(DrinkTags.BEER) ? DrinkSounds.BEER_POUR : DrinkSounds.POUR).get());
        level.setBlock(pos, state.setValue(POURING, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), POUR_TICKS);
        tap.lookAtSource();
        level.playSound(null, pos, DrinkSounds.BEER_TAP_PULL.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
        return null;
    }

    /** Set down as it pours (copied by a command or a blueprint), it stops too: it answers no hand while it pours. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (state.getValue(POURING) && !old.is(this)) {
            level.scheduleTick(pos, this, POUR_TICKS);
        }
    }

    /** The handle springs back and the stream stops. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POURING)) {
            level.setBlock(pos, state.setValue(POURING, false), Block.UPDATE_ALL);
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BeerTapBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != DrinkBar.BEER_TAP_ENTITY.get()) {
            return null;
        }
        return level.isClientSide() ? (l, p, s, tap) -> ((BeerTapBlockEntity) tap).glass().clientTick(l, p, s.getValue(FACING))
                : (l, p, s, tap) -> BeerTapBlockEntity.serverTick(l, p, s, (BeerTapBlockEntity) tap);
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
