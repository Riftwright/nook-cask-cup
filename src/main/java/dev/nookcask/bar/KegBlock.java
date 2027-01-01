package dev.nookcask.bar;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nookcask.machine.Pouring;
import dev.nookcask.registry.DrinkBar;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Bottles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * A Keg: a cask of spruce staves and iron hoops lying on a cradle, its head to whoever set it down, holding eight
 * buckets of one drink (any that may be poured into a glass, or water). Pipes fill and draw it from any side; a bucket
 * or anything else that holds liquid fills and empties at it, as at a tank; a bottle of a drink pours in, a glass bottle
 * draws a bottle out; an empty hand reads what is in it. A Beer Tap set on the counter over it draws from it, a glass at
 * a time ({@link BeerTapBlock}); a comparator reads how full it is. Taken away, it keeps what is in it.
 * <p>
 * Geometry (tools/models/gen_bar_more.py, facing north): the cask along z from z 1 to 15, round in whole pixels
 * about x 8, y 8, fourteen across; a brass spigot low on its north head, a bung on top; two chocks under it.
 */
public class KegBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 0, 15, 16, 16));

    public KegBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(dev.nookworks.fluid.PipePorts.none(this.stateDefinition.any().setValue(FACING, Direction.NORTH)));
    }

    /** A Nookworks pipe joined to it shows its port there, on any side (the user, 2026-12-09: pipes to meet it cleanly). */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        dev.nookworks.fluid.PipePorts.add(builder, Direction.values());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return dev.nookworks.fluid.PipePorts.withPorts(this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()),
                context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
        return dev.nookworks.fluid.PipePorts.updated(super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random),
                direction, neighborState);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return dev.nookworks.fluid.PipePorts.rotate(state, rotation).setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return dev.nookworks.fluid.PipePorts.mirror(state, mirror).setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KegBlockEntity keg)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.is(DrinkBar.BEER_TAP.get().asItem())) { // on the cask it cannot stand, and on the floor before it it draws nothing (sneaking, it is set there)
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nookcask.beer_tap.on_a_counter"));
            }
            return InteractionResult.CONSUME;
        }
        Fluid poured = Bottles.fluidOf(stack);
        boolean bottle = stack.is(Items.GLASS_BOTTLE);
        boolean holder = ItemAccess.forPlayerInteraction(player, hand).getCapability(Capabilities.Fluid.ITEM) != null;
        if (poured == null && !bottle && !holder) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide() || Pouring.heldOn(player)) {
            return InteractionResult.SUCCESS; // what it holds is the server's to know
        }
        ItemStack before = stack.copy();
        if (poured != null) {
            if (KegBlockEntity.holds(poured) && Move.insertExactly(keg.tank(), FluidResource.of(poured), Bottles.AMOUNT)) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                Pouring.swapped(player, hand, before);
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.nookcask.keg.will_not_take"));
            return InteractionResult.CONSUME;
        }
        if (bottle) {
            ItemStack filled = keg.amount() >= Bottles.AMOUNT ? Bottles.filled(keg.liquid()) : ItemStack.EMPTY;
            if (!filled.isEmpty() && Move.extractExactly(keg.tank(), keg.tank().getResource(0), Bottles.AMOUNT)) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
                Pouring.swapped(player, hand, before);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 1.0F);
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.nookcask.keg.too_little"));
            return InteractionResult.CONSUME;
        }
        // a bucket, a teapot, anything that holds liquid: as at any tank
        if (FluidUtil.interactWithFluidHandler(player, hand, pos, keg.tank(), null)) {
            Pouring.swapped(player, hand, before);
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(stack.is(Items.BUCKET) && keg.amount() > 0 && keg.amount() < Pouring.BUCKET
                ? Pouring.tooLittle(keg.liquid(), keg.amount(), Pouring.BUCKET) : Component.translatable(FluidUtil.getFirstStackContained(stack).isEmpty()
                ? "message.nookcask.keg.too_little" : "message.nookcask.keg.will_not_take"));
        return InteractionResult.CONSUME; // nothing moved: not the bucket poured out beside it either
    }

    /** An empty hand reads what is in it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof KegBlockEntity keg) {
            player.sendOverlayMessage(keg.reads());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof KegBlockEntity keg ? keg.signal() : 0;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KegBlockEntity(pos, state);
    }
}
