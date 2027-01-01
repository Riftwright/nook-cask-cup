package dev.nookcask.drink;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.mixin.SmallThingsInvoker;
import dev.nookcask.mixin.SmallThingsStateInvoker;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.SetDown;
import dev.nookworks.decor.SmallThing;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.VaseSlots;
import dev.nookworks.feature.Permission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * A cup and its saucer (the user, 2026-12-26: 「カップ＋ソーサーであれば、飲むときはカップだけ持つ　ソーサーはテーブルの上に残る（手に持った瞬間に
 * ソーサーが消えるのはおかしい。）」). A drink taken up from a table ({@link HandDrinks}) comes in its cup alone, and the saucer stays
 * where it was; that cup used on a saucer goes back onto it, and a saucer used on a cup without one goes under it. Taken up
 * sneaking, a cup brings its saucer along, as it always did.
 * <p>
 * The cup alone is a vessel of its own ({@link DrinkVessels#SAUCERLESS_TEA_CUP}), and the saucer a block ({@link SaucerBlock}) that
 * stands mixed with others of Nookworks' small things. Nothing but cups and saucers on a block stand there as cups do
 * (dev.nookcask.mixin.SmallThingsSpotsMixin): none of them moves as a cup is taken from its saucer or put back.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class Saucers {
    /** A saucer among Nookworks' small things. */
    public static final SmallThing KIND = new Kind();

    private Saucers() {}

    /** {@code whole} without its saucer, with all that is in it and on it; nothing for a vessel that has no saucer. */
    public static ItemStack without(ItemStack whole) {
        Item cup = whole.is(DrinkVessels.TEA_CUP_ITEM.get()) ? DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()
                : whole.is(DrinkVessels.COFFEE_CUP_ITEM.get()) ? DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get() : null;
        return cup == null ? ItemStack.EMPTY : whole.transmuteCopy(cup, 1);
    }

    /** {@code cup} on a saucer, with all that is in it and on it; nothing for one that goes on none. */
    public static ItemStack with(ItemStack cup) {
        Item whole = cup.is(DrinkVessels.SAUCERLESS_TEA_CUP_ITEM.get()) ? DrinkVessels.TEA_CUP_ITEM.get()
                : cup.is(DrinkVessels.SAUCERLESS_COFFEE_CUP_ITEM.get()) ? DrinkVessels.COFFEE_CUP_ITEM.get() : null;
        return whole == null ? ItemStack.EMPTY : cup.transmuteCopy(whole, 1);
    }

    /** What the two make, a cup and a saucer for it, whichever is which; nothing if they do not. */
    private static ItemStack together(ItemStack one, ItemStack other) {
        return KIND.is(one) ? with(other) : KIND.is(other) ? with(one) : ItemStack.EMPTY;
    }

    /** Where {@code count} cups stand on a block that faces {@code facing}, and their saucers: {x, z} in pixels. */
    static double[][] spots(int count, Direction facing) {
        return TablewareBlock.spots(DrinkVessels.TEA_CUP.get().defaultBlockState().setValue(TablewareBlock.COUNT, count).setValue(TablewareBlock.FACING, facing));
    }

    /** The same for {@code things} mixed on a block; null when there is anything but cups and saucers among them. */
    public static double @Nullable [][] spots(List<ItemStack> things, Direction facing) {
        return things.isEmpty() || !things.stream().allMatch(thing -> KIND.is(thing) || !with(thing).isEmpty() || !without(thing).isEmpty()) ? null
                : spots(things.size(), facing);
    }

    /**
     * The thing at {@code place} of the small ones standing at {@code pos} becomes {@code other}, on the server: the rest stay as and
     * where they are, with the flowers in them.
     */
    static void replace(Level level, BlockPos pos, int place, ItemStack other) {
        BlockState state = level.getBlockState(pos);
        VaseSlots vases = new VaseSlots(SmallThings.MOST);
        List<ItemStack> things = new ArrayList<>(SetDownWords.standing(level, pos));
        if (level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set) {
            ((SmallThingsInvoker) set).nookcask$clearInto(vases);
        } else {
            SmallThings.of(things.getFirst()).lift(level, pos, vases);
        }
        things.set(place, other);
        BlockState becomes = block(level, pos, things, state);
        level.setBlock(pos, becomes, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set) {
            ((SmallThingsInvoker) set).nookcask$set(things, vases);
        } else {
            SmallThings.of(things.getFirst()).settle(level, pos, things, vases);
        }
    }

    /** The block {@code things} stand in, facing as {@code state} does: their own where they are all alike, else Nookworks' mixed one. */
    private static BlockState block(LevelReader level, BlockPos pos, List<ItemStack> things, BlockState state) {
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        boolean lit = state.getValueOrElse(BlockStateProperties.LIT, false);
        SmallThing kind = SmallThings.of(things.getFirst());
        BlockState alone = kind != null && things.stream().allMatch(kind::is) ? kind.alone(things, facing, lit) : null;
        return alone != null && alone.canSurvive(level, pos) ? alone : SmallThingsStateInvoker.nookcask$state(things, facing, lit);
    }

    /** After the block clicked has had its say, and before Nookworks sets the thing down beside those there. */
    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        InteractionResult result = event.getUsePhase() == UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK ? join(event.getUseOnContext()) : null;
        if (result != null) {
            event.cancelWithResult(result);
        }
    }

    /**
     * A cup without its saucer used where a saucer is free goes onto it, and a saucer where a cup has none under it: the nearest to
     * where one aims, on the block clicked or, as Nookworks' small things, on the cell the click would place it in. A full cup
     * sneaking, as it is set down anywhere: a plain use drinks from it. Null where the click is for something else.
     */
    private static @Nullable InteractionResult join(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack held = context.getItemInHand();
        boolean sneaking = context.isSecondaryUseActive();
        if (player == null || player.isSpectator() || !(KIND.is(held) || !with(held).isEmpty()) || !SmallThings.of(held).joins(held, sneaking)
                || !sneaking && HandDrinks.in(held) != null) {
            return null;
        }
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos at = at(level, context.getClickedPos(), face);
        int place = nearest(level, at, held, context.getClickLocation());
        if (place < 0 || !player.mayUseItemAt(at, face, held)) {
            return null;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        List<ItemStack> things = new ArrayList<>(SetDownWords.standing(level, at));
        ItemStack whole = together(things.get(place), held);
        things.set(place, whole);
        // (asked first: being asked puts the block back with a block entity of its own)
        if (level instanceof ServerLevel server && !Permission.mayPlace(server, at, face, player, block(level, at, things, level.getBlockState(at)))) {
            return InteractionResult.FAIL;
        }
        replace(level, at, place, whole);
        SetDown.placed(player, at, held);
        held.consume(1, player);
        SmallThings.VESSEL.sound(level, at, whole);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, at);
        return InteractionResult.SUCCESS;
    }

    /** Whose small things a click on the {@code side} of the block at {@code clicked} is for: its own, or those standing at that side. */
    static BlockPos at(Level level, BlockPos clicked, Direction side) {
        return SetDownWords.standing(level, clicked).isEmpty() ? clicked.relative(side) : clicked;
    }

    /** Which of the things at {@code pos} makes a cup on its saucer with {@code held}, the nearest to {@code click}; -1 for none. */
    static int nearest(Level level, BlockPos pos, ItemStack held, Vec3 click) {
        List<ItemStack> things = SetDownWords.standing(level, pos);
        if (things.stream().allMatch(thing -> together(thing, held).isEmpty())) {
            return -1;
        }
        double[][] spots = level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set ? set.spots()
                : spots(things.size(), level.getBlockState(pos).getValue(HorizontalDirectionalBlock.FACING));
        int nearest = -1;
        double least = Double.MAX_VALUE;
        for (int place = 0; place < things.size(); place++) {
            double away = click.subtract(pos.getX() + spots[place][0] / 16, click.y, pos.getZ() + spots[place][1] / 16).lengthSqr();
            if (away < least && !together(things.get(place), held).isEmpty()) {
                least = away;
                nearest = place;
            }
        }
        return nearest;
    }

    private static final class Kind implements SmallThing {
        @Override
        public boolean is(ItemStack stack) {
            return stack.is(DrinkVessels.SAUCER_ITEM.get());
        }

        @Override
        public double half(ItemStack stack) {
            return SaucerBlock.HALF;
        }

        @Override
        public double top(ItemStack stack) {
            return SaucerBlock.TOP;
        }

        @Override
        public @Nullable List<ItemStack> standing(LevelReader level, BlockPos pos, BlockState state) {
            if (!(state.getBlock() instanceof SaucerBlock)) {
                return null;
            }
            List<ItemStack> things = new ArrayList<>();
            for (int i = 0; i < state.getValue(SaucerBlock.COUNT); i++) {
                things.add(new ItemStack(state.getBlock()));
            }
            return things;
        }

        @Override
        public BlockState alone(List<ItemStack> things, Direction facing, boolean lit) {
            return DrinkVessels.SAUCER.get().defaultBlockState().setValue(SaucerBlock.FACING, facing).setValue(SaucerBlock.COUNT, things.size());
        }

        @Override
        public BlockState look(ItemStack stack, Direction facing, boolean lit, boolean flower) {
            return this.alone(List.of(stack), facing, lit);
        }

        @Override
        public double[] foot(ItemStack stack) {
            return new double[] {8, 8};
        }
    }
}
