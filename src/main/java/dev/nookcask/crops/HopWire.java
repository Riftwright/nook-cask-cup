package dev.nookcask.crops;

import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The wire over a hop yard: strung by hand with {@link TrellisWireItem} over the tops of a row of poles ({@link HopPoleBlock})
 * and the bines on them ({@link HopBineBlock}), a length for each gap between two. Each tie is kept on both halves of what it
 * joins ({@link Ties}), so a bine planted on a pole takes the pole's ties and gives them back with it. When the pole or bine
 * at one end of a tie is gone for good, the tie is let go and its length of wire falls; so it does when both are.
 */
public final class HopWire {
    /** Ticks: more than the server may put off setting a broken bine's pole back (MinecraftServer.shouldRun: four). */
    private static final int LET_GO = 5;

    /** So far on a pole set too far off is looked for: another row is no part of this one. */
    private static final int FURTHER = 4;

    private HopWire() {}

    /** A hop pole or a bine on one. */
    public static boolean frame(BlockState state) {
        return state.getBlock() instanceof HopPoleBlock || state.getBlock() instanceof HopBineBlock;
    }

    private static boolean top(BlockState state) {
        return frame(state) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    private static BooleanProperty tie(Direction side) {
        return Ties.BY_DIRECTION.get(side);
    }

    /** {@code to} with the ties of {@code from}. */
    public static BlockState copy(BlockState from, BlockState to) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            to = to.setValue(tie(side), from.getValue(tie(side)));
        }
        return to;
    }

    /** {@code state} without the ties that lead from {@code top} to no pole or bine any more: their wire falls as the pole it is planted on goes ({@link #gone}). */
    static BlockState held(BlockState state, Level level, BlockPos top) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(tie(side)) && !top(level.getBlockState(top.relative(side)))) {
                state = state.setValue(tie(side), false);
            }
        }
        return state;
    }

    /** An upper half tied toward {@code side}, the block there changed: whether it still holds is looked at a moment later. */
    static void watch(BlockState state, ScheduledTickAccess ticks, BlockPos pos, Direction side, Block block) {
        if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER && state.getValue(tie(side))) {
            ticks.scheduleTick(pos, block, LET_GO);
        }
    }

    /** The pole or bine at {@code pos} (its upper half) is there again with its ties: whether they hold is looked at a moment later. */
    static void lookSoon(ServerLevel level, BlockPos pos, BlockState state) {
        level.scheduleTick(pos, state.getBlock(), LET_GO);
    }

    /** The upper halves of bines just broken, whose poles stand there again in a moment ({@link HopBineBlock}). */
    private static final Map<ServerLevel, Set<BlockPos>> COMING_BACK = new WeakHashMap<>();

    static void comingBack(ServerLevel level, BlockPos top, boolean coming) {
        Set<BlockPos> tops = COMING_BACK.computeIfAbsent(level, l -> new HashSet<>());
        if (coming) {
            tops.add(top.immutable());
        } else {
            tops.remove(top);
        }
    }

    /**
     * A pole or a bine gone for good with the ties of {@code state}, its upper half at {@code top}. The end that still stands
     * lets a tie go ({@link #check}); of two gone within a moment of each other, the last to go drops their length of wire.
     */
    static void gone(BlockState state, ServerLevel level, BlockPos top) {
        Set<BlockPos> coming = COMING_BACK.getOrDefault(level, Set.of());
        int fallen = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos other = top.relative(side);
            if (state.getValue(tie(side)) && !coming.contains(other) && !top(level.getBlockState(other))) {
                fallen++;
            }
        }
        if (fallen > 0) {
            Block.popResource(level, top, new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), fallen));
        }
    }

    /** The ties of the upper half at {@code pos} that lead to no pole or bine let go, a length of wire falling for each. */
    static void check(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.UPPER) {
            return;
        }
        BlockState held = held(state, level, pos);
        int fallen = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            fallen += state.getValue(tie(side)) == held.getValue(tie(side)) ? 0 : 1;
        }
        if (fallen > 0) {
            set(level, pos, held);
            Block.popResource(level, pos, new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), fallen));
        }
    }

    /** The upper half at {@code top} as {@code state}, its lower half given the same ties. */
    private static void set(Level level, BlockPos top, BlockState state) {
        level.setBlock(top, state, Block.UPDATE_CLIENTS);
        BlockState lower = level.getBlockState(top.below());
        if (frame(lower)) {
            level.setBlock(top.below(), copy(state, lower), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Wire used on a pole or a bine: strung from it along its row, over every gap still bare up to the row's last pole, a
     * length a gap - first the way of the face clicked, then the way the player looks, then any other.
     */
    static InteractionResult string(UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockState state = level.getBlockState(clicked);
        BlockPos start = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? clicked : clicked.above();
        if (!top(level.getBlockState(start))) {
            return InteractionResult.PASS;
        }
        Set<Direction> ways = new LinkedHashSet<>();
        if (context.getClickedFace().getAxis().isHorizontal()) {
            ways.add(context.getClickedFace());
        }
        ways.add(context.getHorizontalDirection());
        Direction.Plane.HORIZONTAL.forEach(ways::add);
        boolean strung = false, gap = false;
        for (Direction way : ways) {
            List<BlockPos> bare = new ArrayList<>();
            boolean row = false;
            BlockPos at = start;
            for (int i = 0; i < TrellisWireItem.REACH; i++) {
                BlockPos next = at.relative(way);
                if (!top(level.getBlockState(next))) {
                    break;
                }
                row = true;
                if (!level.getBlockState(at).getValue(tie(way)) || !level.getBlockState(next).getValue(tie(way.getOpposite()))) {
                    bare.add(at);
                }
                at = next;
            }
            if (!row) {
                gap |= top(level.getBlockState(start.relative(way.getOpposite()))) && further(level, start, way);
                continue;
            }
            if (bare.isEmpty()) {
                strung = true;
                continue;
            }
            return tie(context, level, player, way, bare);
        }
        return TrellisWireItem.say(level, player, strung && !gap ? Component.translatable("message.nookcask.trellis.strung")
                : Component.translatable("message.nookcask.hops.no_pole"));
    }

    /** Whether past a gap at the end of its row there stands another pole: the wire goes from one to the very next only, and that is what to say. */
    private static boolean further(Level level, BlockPos end, Direction way) {
        for (int i = 2; i <= FURTHER; i++) {
            if (top(level.getBlockState(end.relative(way, i)))) {
                return true;
            }
        }
        return false;
    }

    private static InteractionResult tie(UseOnContext context, Level level, Player player, Direction way, List<BlockPos> bare) {
        if (!player.hasInfiniteMaterials() && context.getItemInHand().getCount() < bare.size()) {
            return TrellisWireItem.say(level, player, Component.translatable("message.nookcask.hops.more_wire", bare.size()));
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        for (BlockPos at : bare) {
            if (!level.mayInteract(player, at) || !level.mayInteract(player, at.relative(way))) {
                return InteractionResult.FAIL;
            }
        }
        for (BlockPos at : bare) {
            set(level, at, level.getBlockState(at).setValue(tie(way), true));
            BlockPos next = at.relative(way);
            set(level, next, level.getBlockState(next).setValue(tie(way.getOpposite()), true));
        }
        context.getItemInHand().consume(bare.size(), player);
        level.playSound(null, context.getClickedPos(), DrinkSounds.TRELLIS_WIRE_TIE.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }
}
