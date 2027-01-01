package dev.nookcask.registry;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nookcask.NookCask;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.LiquidCauldronBlock;
import dev.nookworks.fluid.LiquidCauldrons;
import dev.nookworks.fluid.LiquidDispensing;
import dev.nookworks.experience.Move;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.fluids.CauldronFluidContent;
import net.neoforged.neoforge.fluids.RegisterCauldronFluidContentEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Milk as a liquid like the rest (the user, 2026-12-20: 「せっかくNWとTecを前提modにしているので、牛乳も液体として扱えるようにして
 * みては？」): NeoForge's own milk, which the milk bucket holds once a mod asks for it ({@link NookCask}), so any mod's milk is
 * this milk. Pipes, Copper Tanks, Kegs and the Cocoa Pot carry and hold it already; this gives it what our drinks have - a
 * bottle in Nookworks' bottle table (tanks, gauges and dispensers fill and pour it), a place in glasses, mugs and cups,
 * a cauldron, and the milk bucket its pouring from a dispenser. Drunk from a cup or a bottle it does what a bucket of it
 * does: clears every effect. It is not poured out on the ground: its bucket is for drinking there, as ever.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class DrinkMilk {
    /** As seen in a glass, opaque RGB. */
    public static final int COLOR = 0xF3EFE4;
    private static final int BUCKET = 1_000;

    public static final DeferredItem<Item> BOTTLE = DrinkRegistries.ITEMS.registerItem("milk_bottle", Item::new,
            p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE).usingConvertsTo(Items.GLASS_BOTTLE)
                    .component(DataComponents.CONSUMABLE, Consumables.MILK_BUCKET));
    private static final CauldronInteraction.Dispatcher IN_CAULDRON = new CauldronInteraction.Dispatcher();
    public static final DeferredBlock<LiquidCauldronBlock> CAULDRON = DrinkRegistries.BLOCKS.registerBlock("milk_cauldron",
            p -> new LiquidCauldronBlock(IN_CAULDRON, LiquidCauldronBlock.Touch.NONE, p),
            p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F).noOcclusion());

    /** The milk bucket in a dispenser: into what holds liquid in front, else thrown out as ever. */
    private static final ResourceKey<List<DispenseBehavior>> DISPENSED = ResourceKey.create(Registries.DISPENSE_BEHAVIOR,
            NookCask.id("milk_bucket"));

    private DrinkMilk() {}

    static void init() {}

    public static Fluid fluid() {
        return NeoForgeMod.MILK.get();
    }

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Bottles.register(fluid(), BOTTLE.get());
            TablewareDrinks.register(fluid(), (player, milk, vessels) -> drunk(player));
        });
    }

    /** A cup of it, as a bucket or bottle does: every effect gone, and what Nookworks' raw food has brewing. */
    private static boolean drunk(Player player) {
        player.removeAllEffects();
        dev.nookworks.feature.FoodPoisoning.ate(player, new ItemStack(BOTTLE.get()));
        return true;
    }

    // ---- its cauldron ----

    @SubscribeEvent
    static void dispatcher(RegisterCauldronInteractionEvent.Dispatcher event) {
        event.register(NookCask.id("milk"), IN_CAULDRON);
    }

    @SubscribeEvent
    static void interactions(RegisterCauldronInteractionEvent.Interaction event) {
        event.registerToAll(Items.MILK_BUCKET, (state, level, pos, player, hand, held) -> CauldronInteractions.emptyBucket(
                level, pos, player, hand, held, full(), SoundEvents.BUCKET_EMPTY));
        CauldronInteractions.addDefaultInteractions(IN_CAULDRON);
        IN_CAULDRON.put(Items.BUCKET, (state, level, pos, player, hand, held) -> CauldronInteractions.fillBucket(state, level,
                pos, player, hand, held, new ItemStack(Items.MILK_BUCKET), s -> s.getValue(LayeredCauldronBlock.LEVEL) == 3,
                SoundEvents.BUCKET_FILL));
    }

    /** A cauldron full of milk: another mod's, where one has it already ({@link #cauldronFluid}), so that there is one kind. */
    private static BlockState full() {
        CauldronFluidContent milk = CauldronFluidContent.getForFluid(fluid());
        if (milk == null || milk.block == CAULDRON.get()) {
            return LiquidCauldrons.full(CAULDRON.get());
        }
        BlockState theirs = milk.block.defaultBlockState();
        return milk.levelProperty == null ? theirs : theirs.setValue(milk.levelProperty, milk.maxLevel);
    }

    /** Last of all, and only where no other mod has a cauldron of milk: a second one stops the game as it starts. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void cauldronFluid(RegisterCauldronFluidContentEvent event) {
        if (CauldronFluidContent.getForFluid(fluid()) == null) {
            event.register(CAULDRON.get(), fluid(), BUCKET, LayeredCauldronBlock.LEVEL);
        }
    }

    // ---- its bucket in a dispenser (vanilla's milk bucket is no BucketItem, so Nookworks' pouring passes it by) ----

    @SubscribeEvent
    static void behaviour(RegisterEvent event) {
        event.register(Registries.DISPENSE_BEHAVIOR_TYPE, NookCask.id("milk_bucket"), () -> Pour.CODEC);
    }

    @SubscribeEvent
    static void components(ModifyDefaultComponentsEvent event) {
        event.modifyMatching((item, components) -> item == Items.MILK_BUCKET
                && LiquidDispensing.vanillas(components, DispenseBehaviorIds.DEFAULT),
                (components, context, item) -> components.set(DataComponents.DISPENSE_BEHAVIOR, context.getOrThrow(DISPENSED)));
    }

    /** Pours a milk bucket into what holds liquid in front of the dispenser, or an empty cauldron. */
    public record Pour() implements DispenseBehavior {
        public static final MapCodec<Pour> CODEC = MapCodec.unit(new Pour());

        @Override
        public DispenseResult execute(BlockSource source, ItemStack stack) {
            ServerLevel level = source.level();
            Direction facing = source.state().getValue(DispenserBlock.FACING);
            BlockPos front = source.pos().relative(facing);
            if (!stack.is(Items.MILK_BUCKET) || !level.isLoaded(front) || !dev.nookworks.feature.Features.enabled("dispenser_liquids")) {
                return DispenseResult.failure();
            }
            @Nullable ResourceHandler<FluidResource> there = level.getCapability(Capabilities.Fluid.BLOCK, front, facing.getOpposite());
            if (there == null) {
                return DispenseResult.failure();
            }
            boolean cauldron = level.getBlockState(front).is(Blocks.CAULDRON);
            if (!DrawRights.mayReach(level, source.pos(), source.blockEntity(), front, level.getBlockEntity(front))
                    || !Move.insertExactly(there, FluidResource.of(fluid()), BUCKET)) {
                return DispenseResult.stoppingFailure();
            }
            level.playSound(null, front, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(null, cauldron ? GameEvent.BLOCK_CHANGE : GameEvent.FLUID_PLACE, front);
            return DispenseBehavior.consumeWithRemainder(source, stack, new ItemStack(Items.BUCKET));
        }

        @Override
        public MapCodec<Pour> codec() {
            return CODEC;
        }
    }
}
