package dev.nookcask.machine;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nookcask.NookCask;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.brewery.PotStillBlockEntity;
import dev.nookcask.winery.FermentationTankBlockEntity;
import dev.nookcask.winery.OakCaskBlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What the drink machines make of what, as data maps a datapack can add to (as Nookworks' own machines' tables are: its
 * {@code milling}, {@code pressing}, {@code drying}), synced to the client for a recipe viewer.
 * <ul>
 * <li>On items: {@code nookcask:crushing} (the Crusher-Destemmer) and {@code nookcask:pressing} (the Basket Press) - an
 * item made into a liquid by turns of a handle; {@code nookcask:malting} (the Malt Kiln) and {@code nookcask:roasting}
 * (the Coffee Roaster) - an item made into another with heat and time; {@code nookcask:rolling} (the Tea Roller, by turns
 * of its handle) and {@code nookcask:oxidizing} (the Tea Tray, by time alone); {@code nookcask:mashing} (the Brew Kettle) - grain
 * and water boiled into a liquid.</li>
 * <li>On liquids: {@code nookcask:fermenting} (the Fermentation Tank), {@code nookcask:aging} (the Oak Cask),
 * {@code nookcask:distilling} (the Pot Still), {@code nookcask:filtering} (the Charcoal Filter) - a liquid made into
 * another with time.</li>
 * </ul>
 */
public final class DrinkRecipes {
    private static final Codec<Holder<Fluid>> FLUID = FluidInstance.FLUID_HOLDER_CODEC;
    private static final Codec<Holder<Item>> ITEM = Item.CODEC;

    /**
     * One of the item gives {@code amount} mB of {@code liquid} after {@code turns} turns of the handle, and
     * {@code leftover} with the chance {@code chance} (the pomace a press leaves). What a press only shapes gives no liquid (curd
     * into a wheel of cheese): its leftover is all of it.
     */
    public record Pressing(Optional<Holder<Fluid>> liquid, int amount, int turns, Optional<Holder<Item>> leftover, float chance) {
        public static final Codec<Pressing> CODEC = RecordCodecBuilder.<Pressing>create(i -> i.group(
                FLUID.optionalFieldOf("liquid").forGetter(Pressing::liquid),
                Codec.intRange(0, 4_000).optionalFieldOf("amount", 0).forGetter(Pressing::amount),
                Codec.intRange(1, 64).optionalFieldOf("turns", 4).forGetter(Pressing::turns),
                ITEM.optionalFieldOf("leftover").forGetter(Pressing::leftover),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Pressing::chance)).apply(i, Pressing::new)).validate(Pressing::checked);

        private static DataResult<Pressing> checked(Pressing pressing) {
            if (pressing.liquid.isPresent() != pressing.amount > 0) {
                return DataResult.error(() -> "a liquid and its amount go together");
            }
            return pressing.liquid.isEmpty() && pressing.leftover.isEmpty() ? DataResult.error(() -> "pressed into nothing") : DataResult.success(pressing);
        }

        /** The liquid it gives, or none. */
        public Fluid fluid() {
            return this.liquid.map(Holder::value).orElse(Fluids.EMPTY);
        }
    }

    /** One of the item becomes {@code result} after {@code ticks} ticks of the work, using {@code water} mB of water. */
    public record Treatment(Holder<Item> result, int ticks, int water) {
        public static final Codec<Treatment> CODEC = RecordCodecBuilder.create(i -> i.group(
                ITEM.fieldOf("result").forGetter(Treatment::result),
                Codec.intRange(1, 72_000).optionalFieldOf("ticks", 200).forGetter(Treatment::ticks),
                Codec.intRange(0, 4_000).optionalFieldOf("water", 0).forGetter(Treatment::water)).apply(i, Treatment::new));

        public ItemStack output() {
            return new ItemStack(this.result);
        }
    }

    /** One of the item becomes {@code result} after {@code turns} turns of the handle. */
    public record Turning(Holder<Item> result, int turns) {
        public static final Codec<Turning> CODEC = RecordCodecBuilder.create(i -> i.group(
                ITEM.fieldOf("result").forGetter(Turning::result),
                Codec.intRange(1, 64).optionalFieldOf("turns", 6).forGetter(Turning::turns)).apply(i, Turning::new));

        public ItemStack output() {
            return new ItemStack(this.result);
        }
    }

    /**
     * One of the grain and {@code water} mB of water are mashed into {@code amount} mB of {@code result} in {@code ticks}
     * ticks - or, while the kettle has hops in it, mashed and then boiled with them {@code boil} ticks more, into
     * {@code hopped}. (No more of either than the kettle holds, or it would never start.)
     */
    public record Mashing(Holder<Fluid> result, Optional<Holder<Fluid>> hopped, int amount, int water, int ticks, int boil) {
        public static final Codec<Mashing> CODEC = RecordCodecBuilder.create(i -> i.group(
                FLUID.fieldOf("result").forGetter(Mashing::result),
                FLUID.optionalFieldOf("hopped").forGetter(Mashing::hopped),
                Codec.intRange(1, 2_000).optionalFieldOf("amount", 250).forGetter(Mashing::amount),
                Codec.intRange(0, 2_000).optionalFieldOf("water", 250).forGetter(Mashing::water),
                Codec.intRange(1, 72_000).optionalFieldOf("ticks", 160).forGetter(Mashing::ticks),
                Codec.intRange(0, 72_000).optionalFieldOf("boil", 0).forGetter(Mashing::boil)).apply(i, Mashing::new));

        /** Ticks a brew takes, mashed, and boiled after if it is hopped. */
        public int ticks(boolean hops) {
            return this.ticks + (hops && this.hopped.isPresent() ? this.boil : 0);
        }

        /** What it boils into, with hops in the kettle or without. */
        public Fluid fluid(boolean hops) {
            return (hops && this.hopped.isPresent() ? this.hopped.get() : this.result).value();
        }
    }

    /**
     * {@code in} mB of the liquid become {@code out} mB of {@code result} in {@code ticks} ticks; every {@code every} mB
     * taken in also leaves one {@code byproduct} (the skins of red must, left in the tank as pomace).
     * (No more in or out than its machine's tanks hold: {@link #within}.)
     */
    public record Process(Holder<Fluid> result, int in, int out, int ticks, Optional<Holder<Item>> byproduct, int every) {
        public static final Codec<Process> CODEC = RecordCodecBuilder.create(i -> i.group(
                FLUID.fieldOf("result").forGetter(Process::result),
                Codec.intRange(1, 4_000).optionalFieldOf("in", 250).forGetter(Process::in),
                Codec.intRange(1, 4_000).optionalFieldOf("out", 250).forGetter(Process::out),
                Codec.intRange(1, 1_000_000).optionalFieldOf("ticks", 600).forGetter(Process::ticks),
                ITEM.optionalFieldOf("byproduct").forGetter(Process::byproduct),
                Codec.intRange(1, 64_000).optionalFieldOf("every", 1_000).forGetter(Process::every)).apply(i, Process::new));

        public Fluid fluid() {
            return this.result.value();
        }
    }

    /** Entries that ask no more at a time, and give no more, than their machine's tanks hold: it would never start. */
    private static Codec<Process> within(int in, int out) {
        return Process.CODEC.validate(made -> made.in() > in || made.out() > out
                ? DataResult.error(() -> "its machine takes " + in + " mB at the most and gives " + out + ", not " + made.in() + " and " + made.out())
                : DataResult.success(made));
    }

    private static final Codec<Process> FERMENTED = within(FermentationTankBlockEntity.CAPACITY, FermentationTankBlockEntity.CAPACITY);
    private static final Codec<Process> AGED = within(OakCaskBlockEntity.CAPACITY, OakCaskBlockEntity.CAPACITY);
    private static final Codec<Process> DISTILLED = within(PotStillBlockEntity.WASH, PotStillBlockEntity.SPIRIT);
    private static final Codec<Process> FILTERED = within(CharcoalFilterBlockEntity.CAPACITY, CharcoalFilterBlockEntity.CAPACITY);
    private static final Codec<Treatment> MALTED = Treatment.CODEC.validate(made -> made.water() > MaltKilnBlockEntity.WATER
            ? DataResult.error(() -> "a Malt Kiln holds " + MaltKilnBlockEntity.WATER + " mB of water, not " + made.water()) : DataResult.success(made));

    /** The Crusher makes a liquid and has no place for a leftover; what a press only shapes is not for it. */
    private static final Codec<Pressing> CRUSHED = Pressing.CODEC.validate(made -> made.liquid().isEmpty()
            ? DataResult.error(() -> "what is crushed gives a liquid") : DataResult.success(made));
    public static final DataMapType<Item, Pressing> CRUSHING = DataMapType.builder(NookCask.id("crushing"), Registries.ITEM, CRUSHED)
            .synced(CRUSHED, false).build();
    public static final DataMapType<Item, Pressing> PRESSING = DataMapType.builder(NookCask.id("pressing"), Registries.ITEM, Pressing.CODEC)
            .synced(Pressing.CODEC, false).build();
    public static final DataMapType<Item, Treatment> MALTING = DataMapType.builder(NookCask.id("malting"), Registries.ITEM, MALTED)
            .synced(MALTED, false).build();
    public static final DataMapType<Item, Turning> ROASTING = DataMapType.builder(NookCask.id("roasting"), Registries.ITEM, Turning.CODEC)
            .synced(Turning.CODEC, false).build();
    public static final DataMapType<Item, Turning> ROLLING = DataMapType.builder(NookCask.id("rolling"), Registries.ITEM, Turning.CODEC)
            .synced(Turning.CODEC, false).build();
    public static final DataMapType<Item, Treatment> OXIDIZING = DataMapType.builder(NookCask.id("oxidizing"), Registries.ITEM, Treatment.CODEC)
            .synced(Treatment.CODEC, false).build();
    public static final DataMapType<Item, Mashing> MASHING = DataMapType.builder(NookCask.id("mashing"), Registries.ITEM, Mashing.CODEC)
            .synced(Mashing.CODEC, false).build();
    public static final DataMapType<Fluid, Process> FERMENTING = DataMapType.builder(NookCask.id("fermenting"), Registries.FLUID, FERMENTED)
            .synced(FERMENTED, false).build();
    public static final DataMapType<Fluid, Process> AGING = DataMapType.builder(NookCask.id("aging"), Registries.FLUID, AGED)
            .synced(AGED, false).build();
    public static final DataMapType<Fluid, Process> DISTILLING = DataMapType.builder(NookCask.id("distilling"), Registries.FLUID, DISTILLED)
            .synced(DISTILLED, false).build();
    public static final DataMapType<Fluid, Process> FILTERING = DataMapType.builder(NookCask.id("filtering"), Registries.FLUID, FILTERED)
            .synced(FILTERED, false).build();

    private DrinkRecipes() {}

    /** How {@code wort} is mashed, of what hops can still be boiled into; null when it is no plain wort. */
    public static @Nullable Mashing mashedInto(Fluid wort) {
        return BuiltInRegistries.ITEM.getDataMap(MASHING).values().stream()
                .filter(mashing -> mashing.hopped().isPresent() && mashing.fluid(false) == wort && mashing.fluid(true) != wort).findFirst().orElse(null);
    }

    /** What {@code type} makes of {@code stack}, or null. */
    public static <T> @Nullable T of(DataMapType<Item, T> type, ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(type);
    }

    /** What {@code type} makes of {@code fluid}, or null. */
    @SuppressWarnings("deprecation")
    public static <T> @Nullable T of(DataMapType<Fluid, T> type, @Nullable Fluid fluid) {
        if (fluid == null) {
            return null;
        }
        return fluid.builtInRegistryHolder().getData(type);
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void register(RegisterDataMapTypesEvent event) {
            event.register(CRUSHING);
            event.register(PRESSING);
            event.register(MALTING);
            event.register(ROASTING);
            event.register(ROLLING);
            event.register(OXIDIZING);
            event.register(MASHING);
            event.register(FERMENTING);
            event.register(AGING);
            event.register(DISTILLING);
            event.register(FILTERING);
        }
    }
}
