package dev.nookcask.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nookcask.NookCask;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The colour of the head on a drink in one of our glasses or cups - beer's foam, coffee's crema, cocoa's froth
 * ({@link Liquid#head}) -, which their models draw over the drink (tools/models/gen_vessels.py): set down, by a tint index
 * after Nookworks' own; set down in a mixed set, by one after all of that block's ({@code mixin/SmallThingsHeadsMixin} gives
 * it to the head); carried, by a tint of its own for the item's model ({@code "type": "nookcask:head"}).
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class DrinkTints {
    /** The tint indices Nookworks gives a glass: the water's, and the drink's at each of the four places. The heads' follow. */
    public static final int HEADS = 1 + 4;
    /** Those it gives a mixed set: two for each thing in it. Its heads' follow. */
    public static final int MIXED_HEADS = 2 * SmallThings.MOST;

    private DrinkTints() {}

    /** The colour of the head on {@code drink} in a glass, opaque: the drink's own for one that has none. */
    static int head(Fluid drink) {
        Liquid ours = DrinkLiquids.liquidOf(drink);
        return ARGB.opaque(ours != null && ours.headed() ? ours.head() : TablewareDrinks.color(drink));
    }

    /** After Nookworks', which gives its tints to every glass there is, ours too: we add to them. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void blocks(RegisterColorHandlersEvent.BlockTintSources event) {
        for (DeferredBlock<TablewareBlock> vessel : DrinkVessels.all()) {
            addHeads(event, vessel.get(), HEADS);
        }
        addHeads(event, ModBlocks.SMALL_THINGS.get(), MIXED_HEADS);
    }

    /** The heads' colours at the four places after the {@code own} tints the block has. */
    private static void addHeads(RegisterColorHandlersEvent.BlockTintSources event, Block block, int own) {
        List<BlockTintSource> tints = new ArrayList<>(event.getBlockColors().getTintSources(block.defaultBlockState()));
        while (tints.size() < own) {
            tints.add(new Head(-1));
        }
        for (int place = 0; place < 4; place++) {
            tints.add(own + place, new Head(place));
        }
        event.register(tints, block);
    }

    /** The head of what is in the glass at a place of those on a block, by what the block entity there tells. */
    private record Head(int place) implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            return -1;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            Fluid drink = switch (level.getBlockEntity(pos)) {
                case dev.nookworks.decor.TablewareBlockEntity glasses -> glasses.liquid(this.place);
                case dev.nookworks.decor.SmallThingsBlockEntity set when this.place >= 0 -> set.liquid(this.place);
                case null, default -> null;
            };
            return drink == null ? -1 : head(drink);
        }

        @Override
        public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            return -1;
        }
    }

    @SubscribeEvent
    static void items(RegisterEvent event) {
        event.register(ClientRegistries.ITEM_TINT_SOURCE_TYPE, tints -> tints.register(NookCask.id("head"), Carried.CODEC));
    }

    /** The head of what a glass in the hand or on a tray holds. */
    public record Carried() implements ItemTintSource {
        private static final MapCodec<Carried> CODEC = MapCodec.unit(new Carried());

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            var poured = stack.get(ModDataComponents.POURED.get());
            return poured == null ? -1 : head(poured.value());
        }

        @Override
        public MapCodec<Carried> type() {
            return CODEC;
        }
    }
}
