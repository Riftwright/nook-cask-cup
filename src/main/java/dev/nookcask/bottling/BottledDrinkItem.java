package dev.nookcask.bottling;

import java.util.function.Consumer;
import java.util.function.Supplier;


import dev.nookcask.drink.Drinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkSounds;
import dev.nookworks.Clamp;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.decor.TablewareBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A drink bottled ({@link Bottling}): a corked bottle of wine or spirits holds three glasses, a capped bottle of beer
 * one. Used on a Wine Glass, a Mug or any vessel of ours it pours a glass into the one aimed at
 * ({@link TablewareBlock#fill}); drunk from, it is a glass of it, from the neck. The glasses left in it are its
 * {@link DrinkBottling#SERVINGS} (a bar under it shows them); the last poured or drunk, the empty bottle is left, to be
 * bottled again. Set down standing, as every bottle of ours.
 */
public class BottledDrinkItem extends StandingBottleItem {
    /** A glass, in mB: what one serving is, and the bottling's amount over the servings. */
    public static final int GLASS = 250;

    private final Liquid liquid;
    private final int servings;
    private final Supplier<? extends Item> empty;

    public BottledDrinkItem(Liquid liquid, int servings, Supplier<? extends Item> empty, Properties properties) {
        super(properties);
        this.liquid = liquid;
        this.servings = servings;
        this.empty = empty;
    }

    /** Sixteen to a stack, full, drunk as a bottle is drunk. */
    public static Properties properties(Properties properties, int servings) {
        return properties.stacksTo(16).component(DrinkBottling.SERVINGS.get(), servings)
                .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK);
    }

    public Liquid liquid() {
        return this.liquid;
    }

    /** How many glasses a full one holds. */
    public int servings() {
        return this.servings;
    }

    /** The bottle it leaves. */
    public Item empty() {
        return this.empty.get();
    }

    /** How many glasses are left in {@code stack}. */
    public int left(ItemStack stack) {
        return Clamp.clamp(stack.getOrDefault(DrinkBottling.SERVINGS.get(), this.servings), 1, this.servings);
    }

    /** One of {@code stack} with a glass less: one with fewer left, or the empty bottle. */
    public ItemStack lessOne(ItemStack stack) {
        int left = this.left(stack) - 1;
        if (left <= 0) {
            return new ItemStack(this.empty.get());
        }
        ItemStack less = stack.copyWithCount(1);
        less.set(DrinkBottling.SERVINGS.get(), left);
        return less;
    }

    /** Not sneaking, on a vessel: a glass poured into the one aimed at; sneaking, it is set down. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // a vessel of a set of its own, or one aimed at among other small things on a block (a candle, a bottle)
        int place = TablewareBlock.placeAt(level, pos, new BlockHitResult(context.getClickLocation(), context.getClickedFace(), pos,
                context.isInside()));
        if (context.isSecondaryUseActive() || place < 0 && !(level.getBlockState(pos).getBlock() instanceof TablewareBlock)) {
            return super.useOn(context);
        }
        Player player = context.getPlayer();
        if (player != null && !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (place < 0 || TablewareBlock.liquid(level, pos, place) != null) {
            return InteractionResult.CONSUME; // full: the end of the click, not a drink begun
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!pourInto(level, pos, place, DrinkLiquids.fluid(this.liquid))) {
            return InteractionResult.CONSUME;
        }
        ItemStack held = context.getItemInHand();
        ItemStack after = this.lessOne(held);
        if (player != null) {
            player.setItemInHand(context.getHand(), ItemUtils.createFilledResult(held, player, after)); // (NeoForge counts the use)
        } else {
            held.shrink(1);
        }
        level.playSound(null, pos, DrinkSounds.BOTTLE_POUR.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
        return InteractionResult.SUCCESS;
    }

    /**
     * Fills the empty vessel at {@code place} from a hand, as Nookworks' own bottle does: a use of what stands there, like a
     * cauldron filled, not something placed. NeoForge takes note of what an item's use sets, asks the protections about it once
     * the use is over, and puts back the block and the count in the hand - not a bottle opened from a stack, nor a pot's tea.
     */
    public static boolean pourInto(Level level, BlockPos pos, int place, Fluid fluid) {
        boolean noted = level.captureBlockSnapshots;
        level.captureBlockSnapshots = false;
        try {
            boolean filled = TablewareBlock.fill(level, pos, place, fluid);
            if (filled && level instanceof ServerLevel server) {
                DrinkParticles.splash(server, pos, place, fluid);
            }
            return filled;
        } finally {
            level.captureBlockSnapshots = noted;
        }
    }

    /** A glass of it drunk from the bottle: its food and what it does; a glass less in the bottle. */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            if (entity instanceof Player player) {
                Drinks.sip(player, this.liquid);
            } else {
                Drinks.drink(entity, this.liquid);
            }
        }
        level.gameEvent(entity, GameEvent.DRINK, entity.position());
        ItemStack after = this.lessOne(stack);
        if (entity instanceof Player player) {
            player.awardStat(Stats.ITEM_USED.get(this));
            return ItemUtils.createFilledResult(stack, player, after);
        }
        stack.shrink(1);
        return stack.isEmpty() ? after : stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return this.servings > 1 && this.left(stack) < this.servings;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * this.left(stack) / this.servings);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return ARGB.opaque(this.liquid.color()) & 0xFFFFFF;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
            TooltipFlag flag) {
        if (this.servings > 1) {
            lines.accept(Component.translatable("nookcask.bottled.servings", this.left(stack), this.servings).withStyle(ChatFormatting.GRAY));
        }
    }
}
