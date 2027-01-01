package dev.nookcask.crops;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Wire for a vineyard's trellis, a length for each block it runs through. Used on a post it is strung to the next one in
 * line, up to {@link #REACH} blocks off: first the way of the face clicked, then the way the player looks, then any other
 * way a post stands. Used on a hop pole, or a bine on one, it is strung over the row's tops ({@link HopWire}).
 */
public class TrellisWireItem extends Item {
    /** Blocks between two posts at most. */
    public static final int REACH = 12;

    public TrellisWireItem(Properties properties) {
        super(properties);
    }

    /**
     * Where wire would run from the post at {@code post} (its foot) going {@code way}: the places still without it, in
     * order; null when no post stands that way, or something is in between.
     */
    private static @Nullable List<BlockPos> run(Level level, BlockPos post, Direction way) {
        List<BlockPos> bare = new ArrayList<>();
        for (int i = 1; i <= REACH + 1; i++) {
            BlockPos at = post.relative(way, i);
            BlockState lower = level.getBlockState(at);
            BlockState upper = level.getBlockState(at.above());
            if (lower.getBlock() instanceof TrellisPostBlock && upper.getBlock() instanceof TrellisPostBlock) {
                return lower.getValue(TrellisPostBlock.HALF) == DoubleBlockHalf.LOWER && i > 1 ? bare : null;
            }
            if (TrellisWiresBlock.runs(lower, way.getAxis(), DoubleBlockHalf.LOWER)
                    && TrellisWiresBlock.runs(upper, way.getAxis(), DoubleBlockHalf.UPPER)) {
                continue;
            }
            if (i > REACH || !free(lower) || !free(upper)) {
                return null;
            }
            bare.add(at);
        }
        return null;
    }

    private static boolean free(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockState clicked = level.getBlockState(context.getClickedPos());
        if (player == null || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (HopWire.frame(clicked)) {
            return HopWire.string(context, player);
        }
        if (!(clicked.getBlock() instanceof TrellisPostBlock)) {
            return say(level, player, Component.translatable("message.nookcask.trellis.use_on_post"));
        }
        BlockPos post = clicked.getValue(TrellisPostBlock.HALF) == DoubleBlockHalf.LOWER ? context.getClickedPos() : context.getClickedPos().below();
        Set<Direction> ways = new LinkedHashSet<>();
        if (context.getClickedFace().getAxis().isHorizontal()) {
            ways.add(context.getClickedFace());
        }
        ways.add(context.getHorizontalDirection());
        Direction.Plane.HORIZONTAL.forEach(ways::add);
        boolean strung = false;
        for (Direction way : ways) {
            List<BlockPos> run = run(level, post, way);
            if (run == null) {
                continue;
            }
            if (run.isEmpty()) {
                strung = true; // wired that way already: the next
                continue;
            }
            return this.string(context, level, player, way, run);
        }
        return say(level, player, strung ? Component.translatable("message.nookcask.trellis.strung")
                : Component.translatable("message.nookcask.trellis.no_post", REACH));
    }

    private InteractionResult string(UseOnContext context, Level level, Player player, Direction way, List<BlockPos> run) {
        if (!player.hasInfiniteMaterials() && context.getItemInHand().getCount() < run.size()) {
            return say(level, player, Component.translatable("message.nookcask.trellis.more_wire", run.size()));
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        for (BlockPos at : run) {
            if (!level.mayInteract(player, at)) {
                return InteractionResult.FAIL;
            }
        }
        // (the protections are asked by NeoForge once the use is over, with every cell; refused, it puts them all back, the posts too)
        for (BlockPos at : run) {
            DrinkCrops.TRELLIS_WIRES.get().string(level, at, way.getAxis());
        }
        context.getItemInHand().consume(run.size(), player);
        level.playSound(null, context.getClickedPos(), DrinkSounds.TRELLIS_WIRE_TIE.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    static InteractionResult say(Level level, Player player, Component line) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(line);
        }
        return InteractionResult.CONSUME;
    }
}
