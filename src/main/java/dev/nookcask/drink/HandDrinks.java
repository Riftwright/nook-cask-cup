package dev.nookcask.drink;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.mixin.TablewareVesselsInvoker;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareBlockEntity;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * A glass, mug or cup drunk from the hand (the user, 2026-12-20: 「ちゃんと、手に持って、口に運んで、ぐびぐび飲んで、手元には空の
 * ジョッキやカップが残る、っていうのが自然だよね」, of a drink that had gone down from the table with a click; 「ワインが入った
 * ワイングラスも、せっかく持てるのにそのまま飲めないのはおかしい」): an empty hand on a filled vessel of any tableware takes it up
 * into the hand ({@link #take}); in the hand it is raised and drunk as a potion is, and the empty vessel is left in it.
 * Aimed at a table it is drunk all the same; sneaking sets it down, as every bottle of ours is set down
 * (dev.nookcask.mixin.TablewareMixin has it join others of its kind there).
 * <p>
 * Nookworks' Wine Glass and Mug too: its tableware names what a vessel in the hand holds
 * ({@code nookworks:poured}) and the drinks API what drinking it does ({@link TablewareDrinks#sip}).
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class HandDrinks {
    /** Ticks a glass takes to drink, as a potion. */
    public static final int TICKS = 32;

    private HandDrinks() {}

    /** Whether {@code fluid} can be drunk from a glass: one with a sip, or plain water (which does nothing, as a bottle of it). */
    public static boolean drinkable(@Nullable Fluid fluid) {
        return fluid != null && (fluid == Fluids.WATER || TablewareDrinks.sip(fluid) != null);
    }

    /** What a vessel in the hand holds to drink; null for an empty one, or anything else. */
    public static @Nullable Fluid in(ItemStack stack) {
        Holder<Fluid> poured = stack.get(ModDataComponents.POURED.get());
        return poured != null && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof TablewareBlock
                && drinkable(poured.value()) ? poured.value() : null;
    }

    /** {@code vessel} holding {@code fluid}. */
    public static ItemStack filled(ItemStack vessel, Fluid fluid) {
        ItemStack full = vessel.copyWithCount(1);
        full.set(ModDataComponents.POURED.get(), BuiltInRegistries.FLUID.wrapAsHolder(TablewareDrinks.source(fluid)));
        return full;
    }

    /** An empty one of {@code vessel}. */
    public static ItemStack emptied(ItemStack vessel) {
        ItemStack empty = vessel.copyWithCount(1);
        empty.remove(ModDataComponents.POURED.get());
        return empty;
    }

    /**
     * An empty hand on the vessel at {@code place}, holding something to drink: taken up into that hand, the last one set
     * down taking its place as when it is taken up sneaking - but for a cup on a saucer, which leaves that there ({@link Saucers}).
     * Null when there is nothing to drink in it.
     */
    public static @Nullable InteractionResult take(BlockState state, Level level, BlockPos pos, Player player, int place,
            TablewareBlockEntity vessels) {
        int count = state.getValue(TablewareBlock.COUNT);
        Fluid held = place < 0 || place >= count ? null : TablewareBlock.liquid(level, pos, place);
        if (!drinkable(held) || !player.getMainHandItem().isEmpty()) {
            return null;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ItemStack taken = filled(new ItemStack(state.getBlock()), held);
        ItemStack cup = Saucers.without(taken);
        int last = count - 1;
        if (!cup.isEmpty()) {
            Saucers.replace(level, pos, place, new ItemStack(DrinkVessels.SAUCER.get()));
            taken = cup;
        } else if (last == 0) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } else {
            BlockState now = state.setValue(TablewareBlock.COUNT, last)
                    .setValue(TablewareBlock.DRINK.get(place), TablewareBlock.drink(state, last))
                    .setValue(TablewareBlock.DRINK.get(last), TablewareBlock.Drink.EMPTY);
            ((TablewareVesselsInvoker) vessels).nookcask$closeUp(place, last);
            level.setBlock(pos, now, Block.UPDATE_ALL);
            vessels.setChanged();
            level.sendBlockUpdated(pos, now, now, Block.UPDATE_ALL);
        }
        inHand(level, pos, player, taken);
        return InteractionResult.SUCCESS;
    }

    /**
     * As {@link #take}, of a vessel standing among other small things on one block (Nookworks' mixed set): taken out of the set by
     * Nookworks, the rest close up. Null where there is nothing to drink, or no such set.
     */
    public static @Nullable InteractionResult takeFromSet(Level level, BlockPos pos, Player player, int place) {
        if (!(level.getBlockEntity(pos) instanceof SmallThingsBlockEntity set)) {
            return null;
        }
        Fluid held = TablewareBlock.liquid(level, pos, place);
        if (!drinkable(held) || !player.getMainHandItem().isEmpty()) {
            return null;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (set.vases().has(place)) {
            return null; // a flower in it: that comes out first
        }
        ItemStack taken = Saucers.without(set.thing(place));
        if (taken.isEmpty()) {
            taken = SmallThings.take(level, pos, place);
        } else {
            Saucers.replace(level, pos, place, new ItemStack(DrinkVessels.SAUCER.get()));
        }
        inHand(level, pos, player, taken);
        return InteractionResult.SUCCESS;
    }

    private static void inHand(Level level, BlockPos pos, Player player, ItemStack taken) {
        player.setItemInHand(InteractionHand.MAIN_HAND, taken);
        level.playSound(null, pos, ModSounds.PLACED_BOTTLES_CLINK.get(), SoundSource.BLOCKS, 0.4F, 1.2F);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
    }

    /** A full one in the hand, not sneaking: not set down where it is aimed, so that the click goes on to drinking it. */
    @SubscribeEvent
    static void onUseOnBlock(UseItemOnBlockEvent event) {
        Player player = event.getPlayer();
        if (event.getUsePhase() == UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK && player != null && !player.isSecondaryUseActive()
                && in(event.getItemStack()) != null) {
            event.cancelWithResult(InteractionResult.PASS);
        }
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (in(event.getItemStack()) != null && !event.getEntity().isSecondaryUseActive()) {
            event.getEntity().startUsingItem(event.getHand());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    /** The gulps, as a potion's: from a fifth of the way in, every four ticks. */
    @SubscribeEvent
    static void onDrinking(LivingEntityUseItemEvent.Tick event) {
        int left = event.getDuration();
        if (in(event.getItem()) != null && left > 0 && TICKS - left > TICKS / 5 && left % 4 == 0) {
            LivingEntity drinker = event.getEntity();
            drinker.playSound(SoundEvents.GENERIC_DRINK.value(), 0.5F, 0.9F + drinker.getRandom().nextFloat() * 0.1F);
        }
    }

    /** Drunk: what the drink does, and the empty vessel left in the hand (of a stack of full ones, beside them). */
    @SubscribeEvent
    static void onDrunk(LivingEntityUseItemEvent.Finish event) {
        ItemStack was = event.getItem();
        Fluid fluid = in(was);
        if (fluid == null) {
            return;
        }
        LivingEntity drinker = event.getEntity();
        ItemStack empty = emptied(was);
        if (drinker instanceof Player player) {
            TablewareDrinks.Sip sip = TablewareDrinks.sip(fluid);
            if (!player.level().isClientSide()) {
                if (sip != null && !sip.drink(player, fluid, ((BlockItem) was.getItem()).getBlock().defaultBlockState())) {
                    return; // refused: still full
                }
                player.level().gameEvent(player, GameEvent.DRINK, player.position());
            }
            player.awardStat(Stats.ITEM_USED.get(was.getItem()));
        }
        if (was.getCount() == 1) {
            event.setResultStack(empty); // in creative too: the glass in the hand is empty once drunk
            return;
        }
        ItemStack rest = was.copyWithCount(was.getCount() - 1);
        event.setResultStack(rest);
        if (drinker instanceof Player player && !player.level().isClientSide() && !player.getInventory().add(empty)) {
            player.drop(empty, false, Prediction.PREDICTED);
        }
    }
}
