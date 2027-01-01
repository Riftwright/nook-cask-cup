package dev.nookcask.bar;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nookcask.drink.HandDrinks;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.Heat;
import dev.nookcask.machine.Pouring;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A Teapot set down on a table (sneaking, from its item, {@link TeapotItem}): it keeps what was in it, and broken it
 * is taken back as it was. It stands in profile to whoever set it down, its spout to their right ({@link #FACING}, the
 * way the spout points). It stands on anything with a top to stand on, and over a campfire, on an iron stand as the machines do
 * (client/FireStand; the user, 2026-12-25).
 * <p>
 * A bucket or a bottle of what it holds is poured in and drawn out of it, as at a machine ({@link Pouring}); a water bucket had
 * gone out beside it (a newcomer, 2026-12-25). Black tea leaves used on one with water in it go in, and over heat steep into tea
 * ({@link TeapotBlockEntity#STEEP}); an empty cup used on one that holds a drink is filled from it.
 * <p>
 * Geometry (tools/models/gen_bar_more.py, facing north): a round cream porcelain body eight pixels across with a brass line,
 * its lid and knob, the spout rising north, the handle to the south.
 */
public class TeapotBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(4, 0, 1, 12, 7.5, 14.5));

    public TeapotBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return Heat.overCampfire(level, pos) || !level.getBlockState(below).getCollisionShape(level, below).getFaceShape(Direction.UP).isEmpty();
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbourState, random);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TeapotBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != DrinkBar.TEAPOT_ENTITY.get() ? null
                : (l, p, s, pot) -> TeapotBlockEntity.serverTick((ServerLevel) l, p, (TeapotBlockEntity) pot);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!takes(stack) || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof TeapotBlockEntity pot)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        boolean leaves = stack.is(DrinkCafe.BLACK_TEA_LEAVES.get());
        if (!leaves && !CupStand.vessel(stack)) {
            if (level instanceof ServerLevel server && !Pouring.heldOn(player)) {
                Component said = pot.leaves() > 0 ? pot.said() : this.pour(server, pos, pot, stack, player, hand);
                if (said != null) {
                    player.sendOverlayMessage(said);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server) {
            Component said = leaves ? this.addLeaves(server, pos, pot, stack, player) : this.fill(server, pos, pot, stack, player);
            if (said != null) {
                player.sendOverlayMessage(said);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether {@code stack} is for it: tea leaves, an empty cup, or a bucket or bottle, full or empty. */
    private static boolean takes(ItemStack stack) {
        return stack.is(DrinkCafe.BLACK_TEA_LEAVES.get()) || CupStand.vessel(stack) || Pouring.full(stack) != null || stack.is(Items.BUCKET)
                || stack.is(Items.GLASS_BOTTLE);
    }

    /** A bucket or a bottle poured into it, or filled from it; what is said when nothing goes. */
    private @Nullable Component pour(ServerLevel level, BlockPos pos, TeapotBlockEntity pot, ItemStack stack, Player player, InteractionHand hand) {
        FluidStack held = pot.contents();
        ItemStack before = stack.copy();
        if (Pouring.full(stack) instanceof Pouring.Full full) {
            FluidStack filled = TeapotItem.poured(held, full.fluid(), full.amount());
            if (filled == null) {
                return !TeapotItem.holds(full.fluid()) ? Component.translatable("nookcask.machine.not_this_liquid", stack.getHoverName())
                        : !held.isEmpty() && held.getFluid() != full.fluid() ? Component.translatable("nookcask.machine.tank_holds", held.getHoverName())
                        : Component.translatable("nookcask.machine.no_room");
            }
            pot.setContents(filled);
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, full.left(stack)));
            level.playSound(null, pos, full.sound(), SoundSource.BLOCKS, 0.8F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
        } else {
            boolean bucket = stack.is(Items.BUCKET);
            int amount = bucket ? Pouring.BUCKET : TeapotItem.CUP;
            if (held.getAmount() < amount) {
                return held.getAmount() < TeapotItem.CUP ? Component.translatable("message.nookcask.teapot.empty")
                        : Pouring.tooLittle(held.getFluid(), held.getAmount(), amount);
            }
            ItemStack filled = Pouring.filled(held.getFluid(), bucket);
            if (filled.isEmpty()) {
                return Component.translatable("nookcask.machine.no_bottle", held.getHoverName());
            }
            pot.setContents(held.getAmount() == amount ? FluidStack.EMPTY : held.copyWithAmount(held.getAmount() - amount));
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
            level.playSound(null, pos, bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        }
        Pouring.swapped(player, hand, before);
        return null;
    }

    private @Nullable Component addLeaves(ServerLevel level, BlockPos pos, TeapotBlockEntity pot, ItemStack stack, Player player) {
        if (pot.leaves() > 0) {
            return pot.said();
        }
        if (!pot.contents().is(Fluids.WATER)) {
            return Component.translatable("nookcask.machine.no_water");
        }
        int wants = pot.wants();
        if (stack.getCount() < wants && !player.hasInfiniteMaterials()) {
            return Component.translatable("nookcask.teapot.leaves", wants);
        }
        stack.consume(wants, player);
        pot.steep(wants);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6F, 1.0F);
        return Heat.coming(level, pos) ? null : Component.translatable("nookcask.machine.no_heat");
    }

    private @Nullable Component fill(ServerLevel level, BlockPos pos, TeapotBlockEntity pot, ItemStack cups, Player player) {
        if (pot.leaves() > 0) {
            return pot.said();
        }
        FluidStack held = pot.contents();
        if (held.getAmount() < TeapotItem.CUP) {
            return Component.translatable("message.nookcask.teapot.empty");
        }
        ItemStack cup = HandDrinks.filled(cups.copyWithCount(1), held.getFluid());
        pot.setContents(held.getAmount() == TeapotItem.CUP ? FluidStack.EMPTY : held.copyWithAmount(held.getAmount() - TeapotItem.CUP));
        cups.consume(1, player);
        player.getInventory().placeItemBackInInventory(cup, Prediction.SERVER_ONLY);
        level.playSound(null, pos, DrinkSounds.POUR.get(), SoundSource.BLOCKS, 0.8F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        return null;
    }

    /** An empty hand reads what is in it, as at the Keg, or how far the tea in it is; what the other hand holds for it has its turn first. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof TeapotBlockEntity pot
                && (pot.leaves() > 0 || player.getMainHandItem().isEmpty() && !takes(player.getOffhandItem()))) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(pot.said());
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
