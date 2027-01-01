package dev.nookcask.drink;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlesTogether;
import dev.nookcask.bottling.StandingBottleItem;
import dev.nookworks.decor.SmallThing;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * A full glass or a bottle clicked on a table: a drink begun and let go at once, and nothing of it drunk. What the hand wanted was most
 * likely to set it down, which is done sneaking, as with every bottle - and it had done nothing at all and said nothing (a newcomer's
 * play, 2026-12-25). So that is said; an empty bottle, which nothing can be done with there, is told at the click itself.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class SetDownWords {
    /** Let go within so many ticks it was a click; held longer it was a drink, and one thought better of needs no telling. */
    private static final int CLICK = 7;

    private SetDownWords() {}

    @SubscribeEvent
    static void onLetGo(LivingEntityUseItemEvent.Stop event) {
        ItemStack stack = event.getItem();
        if (event.getEntity() instanceof ServerPlayer player && stack.getUseDuration(player) - event.getDuration() < CLICK && ours(stack)
                && player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            clicked(player, hit.getBlockPos(), hit.getDirection(), stack);
        }
    }

    /** A drink of ours in a vessel of any tableware or in a bottle, all of them set down sneaking. */
    private static boolean ours(ItemStack stack) {
        return HandDrinks.in(stack) != null || stack.getItem() instanceof StandingBottleItem
                || stack.getItem() instanceof DrinkBottleItem && StandingBottleItem.shelved(stack);
    }

    /** {@code player}'s {@code stack}, clicked on the {@code side} of the block at {@code pos}: how it is set down, where it can be. */
    public static void clicked(@Nullable Player player, BlockPos pos, Direction side, ItemStack stack) {
        if (player instanceof ServerPlayer && player.mayBuild() && side == Direction.UP && (stands(player.level(), pos, stack)
                || Saucers.nearest(player.level(), Saucers.at(player.level(), pos, side), stack, Vec3.atCenterOf(pos)) >= 0)) {
            player.sendOverlayMessage(Component.translatable("message.nookcask.set_down"));
        }
    }

    /** Whether {@code stack}, used sneaking on top of the block at {@code pos}, would stand there: alone, or beside the small things on it. */
    private static boolean stands(Level level, BlockPos pos, ItemStack stack) {
        BlockPos at = pos.above();
        SmallThing kind = SmallThings.of(stack);
        if (kind == null || !kind.allowed()) {
            return false;
        }
        List<ItemStack> beside = standing(level, at);
        if (!beside.isEmpty()) {
            // (nothing is mixed with a thing whose part of Nookworks is switched off, nor under water)
            SmallThing there = level.getBlockEntity(at) instanceof SmallThingsBlockEntity ? null : SmallThings.of(beside.getFirst());
            return (there == null || there.allowed()) && level.getFluidState(at).isEmpty()
                    && beside.size() < SmallThings.MOST && beside.stream().filter(kind::is).count() < kind.most();
        }
        return level.getBlockState(at).canBeReplaced() && (kind == SmallThings.BOTTLE // (a glass bottle: on a whole top)
                ? ModBlocks.PLACED_BOTTLES.get().defaultBlockState().canSurvive(level, at) : Block.canSupportCenter(level, pos, Direction.UP));
    }

    /** The small things at {@code at}, of one kind or mixed: none where nothing stands, or something else. */
    static List<ItemStack> standing(Level level, BlockPos at) {
        if (level.getBlockEntity(at) instanceof SmallThingsBlockEntity mixed) {
            return mixed.things();
        }
        for (SmallThing kind : List.of(SmallThings.VESSEL, SmallThings.BOTTLE, SmallThings.CANDLE, SmallThings.SEA_PICKLE, SmallThings.TURTLE_EGG,
                SmallThings.BOWL, BottlesTogether.KIND, Saucers.KIND)) {
            List<ItemStack> things = kind.standing(level, at, level.getBlockState(at));
            if (things != null && !things.isEmpty()) {
                return things;
            }
        }
        return List.of();
    }
}
