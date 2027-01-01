package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import dev.nookcask.drink.Drinks;
import dev.nookcask.drink.Caffeine;
import dev.nookcask.drink.Tolerance;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.decor.TablewareDrinks;
import dev.nookworks.fluid.Bottles;
import dev.nookworks.fluid.CopperTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The liquids (the user, 2026-12-08: each its own liquid, in tanks, buckets and bottles, in a cauldron; a bucket in a
 * dispenser poured out and taken back as water is): every one has its fluid, block and bucket, every drink its bottle
 * and cauldron; Nookworks' bottle table, Copper Tank and pipes know them; a bucket fills a cauldron and takes it back; a
 * dispenser pours a bucket out and takes it back up; a bottle is drunk, its effects given and the glass bottle left.
 */
final class LiquidTests {
    /** Nookworks' liquids its Kitchen Tap pours a little lower (lava, mercury, and the thick ones of ours). */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> THICK = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.FLUID, dev.nookworks.Nookworks.id("thick"));

    private LiquidTests() {}

    static void register() {
        test("liquids_are_whole", LiquidTests::whole);
        test("liquids_a_bottle_is_drunk", LiquidTests::bottleDrunk);
        test("liquids_a_bucket_fills_a_cauldron_and_takes_it_back", LiquidTests::cauldron);
        test("liquids_a_dispenser_pours_and_takes_back", 60, LiquidTests::dispenser);
        test("liquids_a_dispenser_pours_a_bottle_and_a_bucket_into_a_tank", 60, LiquidTests::dispenserIntoTank);
        test("liquids_warmth_keeps_the_frost_off", LiquidTests::warmth);
        test("liquids_warmth_holds_off_the_freezing_effect", 200, LiquidTests::warmthAgainstFreezing);
        test("liquids_tipsy_stacks_and_tea_clears_it", LiquidTests::tipsy);
        test("liquids_tipsy_wears_off_a_level_at_a_time", 2 * Drinks.TIPSY_TICKS + 100, LiquidTests::tipsyWearsOff);
        test("liquids_tolerance_is_each_players_own", LiquidTests::tolerance);
        test("liquids_too_much_coffee_keeps_one_awake", LiquidTests::caffeine);
    }

    private static void whole(GameTestHelper helper) {
        for (Liquid liquid : Liquid.values()) {
            DrinkLiquids.Set set = DrinkLiquids.of(liquid);
            var fluid = (dev.nookworks.fluid.KeptFluid) set.source().get();
            check(helper, fluid.getDescriptionId().equals("block.nookcask." + liquid.id()), liquid + ": named as its block: "
                    + fluid.getDescriptionId());
            check(helper, fluid.defaultFluidState().is(net.minecraft.tags.FluidTags.SWIMMABLE)
                    && fluid.defaultFluidState().is(net.minecraft.tags.FluidTags.ENTITY_FLOATABLE), liquid + ": swum in, and a mob floats up in it");
            // as NeoForge's viscosity had it up to 26.3: the thick ones (red must, hot cocoa) slower, the rest as water
            boolean thick = liquid.viscosity() > 2_000;
            check(helper, fluid.getDrag() == (thick ? 0.7F : 0.8F) && fluid.getTickDelay(helper.getLevel()) == (thick ? 10 : 5)
                    && fluid.getFlowScale(helper.getLevel()) == (thick ? 0.007 : 0.010), liquid + ": its drag, spread and push: "
                    + fluid.getDrag() + ", " + fluid.getTickDelay(helper.getLevel()) + ", " + fluid.getFlowScale(helper.getLevel()));
            check(helper, fluid.defaultFluidState().is(THICK) == thick, liquid + (thick ? ": pours from a tap as a thick liquid"
                    : ": pours from a tap as water does"));
            check(helper, set.block().get().defaultBlockState().getFluidState().getType() == set.source().get(), liquid + ": its block");
            check(helper, set.bucket().get().getContent() == set.source().get(), liquid + ": its bucket");
            check(helper, DrinkLiquids.liquidOf(fluid) == liquid, liquid + ": known as ours");
            // as NeoForge's fluid type said up to 26.3, in its data map since 26.4 (water's 300 K where none is given)
            var temperature = fluid.builtInRegistryHolder().getData(net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps.FLUID_TEMPERATURES);
            check(helper, liquid.hot() ? temperature != null && temperature.kelvin() == 350 : temperature == null,
                    liquid + (liquid.hot() ? ": hot, 350 K: " : ": at the temperature of water: ") + temperature);
            check(helper, CopperTankBlockEntity.holds(set.source().get()), liquid + ": a Copper Tank holds it");
            check(helper, set.cauldron().get().defaultBlockState().is(net.minecraft.tags.BlockTags.CAULDRONS)
                    && net.neoforged.neoforge.fluids.CauldronFluidContent.getForFluid(set.source().get()) != null,
                    liquid + ": a cauldron of its own, which pipes fill and drain");
            check(helper, DrinkLiquids.colour(set.source().get()) == (liquid.color() | 0xFF000000), liquid + ": in its own colour on a machine's screen");
            if (liquid.drink()) {
                check(helper, set.bottle() != null, liquid + ": a drink has a bottle");
                check(helper, Bottles.fluidOf(new ItemStack(set.bottle().get())) == set.source().get()
                        && Bottles.filled(set.source().get()).is(set.bottle().get()), liquid + ": in Nookworks' bottle table, both ways");
                check(helper, TablewareDrinks.servable(set.source().get()) && TablewareDrinks.sip(set.source().get()) != null,
                        liquid + ": served in glasses and mugs, and drunk from them");
                check(helper, TablewareDrinks.color(set.source().get()) == (liquid.color() | 0xFF000000),
                        liquid + ": shown in its colour: " + Integer.toHexString(TablewareDrinks.color(set.source().get())));
            } else {
                check(helper, set.bottle() == null && !TablewareDrinks.servable(set.source().get()),
                        liquid + ": made on the way, it is neither bottled nor served");
            }
        }
        helper.succeed();
    }

    private static void bottleDrunk(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wine = new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bottle().get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wine);
        ItemStack left = wine.finishUsingItem(helper.getLevel(), player);
        check(helper, left.is(Items.GLASS_BOTTLE), "the glass bottle is left: " + left);
        check(helper, player.hasEffect(MobEffects.REGENERATION), "red wine mends a little");
        check(helper, player.hasEffect(DrinkEffects.TIPSY) && player.getEffect(DrinkEffects.TIPSY).getAmplifier() == 0, "and makes tipsy");
        ItemStack cocoa = new ItemStack(DrinkLiquids.of(Liquid.HOT_COCOA).bottle().get());
        int food = player.getFoodData().getFoodLevel();
        player.getFoodData().setFoodLevel(10);
        cocoa.finishUsingItem(helper.getLevel(), player);
        check(helper, player.hasEffect(DrinkEffects.WARMTH) && player.getFoodData().getFoodLevel() == 13,
                "hot cocoa warms and fills: " + player.getFoodData().getFoodLevel() + " (was " + food + ")");
        helper.succeed();
    }

    private static void cauldron(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.CAULDRON);
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        DrinkLiquids.Set coffee = DrinkLiquids.of(Liquid.COFFEE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(coffee.bucket().get()));
        BlockPos abs = helper.absolutePos(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        BlockState full = helper.getBlockState(at);
        check(helper, full.is(coffee.cauldron().get()) && full.getValue(LayeredCauldronBlock.LEVEL) == 3
                && player.getMainHandItem().is(Items.BUCKET), "a bucket of coffee fills a cauldron: " + full);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(helper, helper.getBlockState(at).is(Blocks.CAULDRON) && player.getMainHandItem().is(coffee.bucket().get()),
                "an empty bucket takes it back: " + helper.getBlockState(at));
        helper.succeed();
    }

    private static void dispenser(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = (DispenserBlockEntity) helper.getBlockEntity(at, DispenserBlockEntity.class);
        DrinkLiquids.Set beer = DrinkLiquids.of(Liquid.BEER);
        dispenser.setItem(0, new ItemStack(beer.bucket().get()));
        BlockPos front = at.east();
        helper.setBlock(at.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(6, () -> {
            check(helper, helper.getBlockState(front).getFluidState().isSourceOfType(beer.source().get()),
                    "the dispenser pours the beer out in front: " + helper.getBlockState(front));
            check(helper, dispenser.getItem(0).is(Items.BUCKET), "and keeps the empty bucket: " + dispenser.getItem(0));
            helper.setBlock(at.west(), Blocks.AIR);
            helper.runAfterDelay(4, () -> {
                helper.setBlock(at.west(), Blocks.REDSTONE_BLOCK);
                helper.runAfterDelay(6, () -> {
                    check(helper, helper.getBlockState(front).getFluidState().isEmpty(), "the next pulse takes it back up");
                    check(helper, dispenser.getItem(0).is(beer.bucket().get()), "into its bucket: " + dispenser.getItem(0));
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A dispenser in front of a Copper Tank pours a drink's bottle and a liquid's bucket into it, keeping the glass bottle
     * and the bucket, as it does Nookworks' own (26.4 gives an item's dispenser behaviour as a component: each item has to
     * be named to Nookworks' lists). A glass bottle in the same dispenser takes the drink back out.
     */
    private static void dispenserIntoTank(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos front = at.east();
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(front, dev.nookworks.registry.ModBlocks.COPPER_TANK.get());
        DispenserBlockEntity dispenser = (DispenserBlockEntity) helper.getBlockEntity(at, DispenserBlockEntity.class);
        CopperTankBlockEntity tank = (CopperTankBlockEntity) helper.getBlockEntity(front, CopperTankBlockEntity.class);
        DrinkLiquids.Set wine = DrinkLiquids.of(Liquid.RED_WINE);
        dispenser.setItem(0, new ItemStack(wine.bottle().get()));
        pulse(helper, at, () -> {
            check(helper, tank.amount() == Bottles.AMOUNT && tank.fluidHandler().getResource(0).getFluid() == wine.source().get()
                    && dispenser.getItem(0).is(Items.GLASS_BOTTLE), "the bottle is poured into the tank, the glass bottle kept: "
                    + tank.amount() + " mB, " + dispenser.getItem(0));
            dispenser.setItem(0, new ItemStack(wine.bucket().get()));
            pulse(helper, at, () -> {
                check(helper, tank.amount() == Bottles.AMOUNT + 1_000 && dispenser.getItem(0).is(Items.BUCKET),
                        "the bucket is poured in, the bucket kept: " + tank.amount() + " mB, " + dispenser.getItem(0));
                dispenser.setItem(0, new ItemStack(Items.GLASS_BOTTLE));
                pulse(helper, at, () -> {
                    check(helper, dispenser.getItem(0).is(wine.bottle().get()) && tank.amount() == 1_000,
                            "a glass bottle takes the wine back out: " + dispenser.getItem(0) + ", " + tank.amount() + " mB left");
                    helper.succeed();
                });
            });
        });
    }

    /** Powers the dispenser at {@code at} for a moment, then runs {@code then}. */
    private static void pulse(GameTestHelper helper, BlockPos at, Runnable then) {
        helper.setBlock(at.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(4, () -> {
            helper.setBlock(at.west(), Blocks.AIR);
            helper.runAfterDelay(4, then);
        });
    }

    private static void warmth(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.addEffect(new MobEffectInstance(MobEffects.FREEZING, 600));
        ItemStack vodka = new ItemStack(DrinkLiquids.of(Liquid.VODKA).bottle().get());
        vodka.finishUsingItem(helper.getLevel(), player);
        check(helper, player.hasEffect(DrinkEffects.WARMTH), "vodka warms");
        check(helper, !player.hasEffect(MobEffects.FREEZING), "and takes off 26.4's Freezing");
        // a mock player is not ticked: the effect's tick is run as the game runs it each tick
        player.setTicksFrozen(120);
        DrinkEffects.WARMTH.value().applyEffectTick(helper.getLevel(), player, 0);
        check(helper, player.getTicksFrozen() == 0, "the frost is thawed while warm: " + player.getTicksFrozen());
        check(helper, DrinkEffects.WARMTH.value().shouldApplyEffectTickThisTick(17, 0), "every tick");
        helper.succeed();
    }

    /**
     * 26.4's Freezing effect (a Frostbite's blow, a potion or arrow of Freezing) freezes a body a tick at a time and hurts
     * it once frozen through; Warmth thaws it every tick, so it never gets there. A pig with Freezing alone is the control.
     */
    private static void warmthAgainstFreezing(GameTestHelper helper) {
        var cold = helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
        var warm = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 1));
        warm.addEffect(new MobEffectInstance(DrinkEffects.WARMTH, 400));
        for (var pig : java.util.List.of(cold, warm)) {
            pig.setNoAi(true);
            pig.addEffect(new MobEffectInstance(MobEffects.FREEZING, 400));
        }
        check(helper, cold.hasEffect(MobEffects.FREEZING) && !warm.hasEffect(MobEffects.FREEZING),
                "Freezing takes on a pig, and is refused while it is warm");
        // a Freezing already there (given past the refusal, as by a pig warmed after it) is thawed all the same
        warm.forceAddEffect(new MobEffectInstance(MobEffects.FREEZING, 400), null);
        helper.runAfterDelay(160, () -> {
            check(helper, cold.isFullyFrozen(), "Freezing alone freezes a pig through: " + cold.getTicksFrozen());
            check(helper, warm.getTicksFrozen() <= 1, "with Warmth it stays thawed: " + warm.getTicksFrozen());
            helper.succeed();
        });
    }

    private static void tipsy(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (int i = 0; i < 4; i++) {
            new ItemStack(DrinkLiquids.of(Liquid.WHISKY).bottle().get()).finishUsingItem(helper.getLevel(), player);
        }
        check(helper, player.getEffect(DrinkEffects.TIPSY).getAmplifier() == 4, "spirits stack up to Tipsy V: "
                + player.getEffect(DrinkEffects.TIPSY));
        new ItemStack(DrinkLiquids.of(Liquid.BLACK_TEA).bottle().get()).finishUsingItem(helper.getLevel(), player);
        check(helper, player.getEffect(DrinkEffects.TIPSY).getAmplifier() == 3, "tea clears a level: " + player.getEffect(DrinkEffects.TIPSY));
        helper.succeed();
    }

    /**
     * Tipsy wears off a level at a time, by the game's own ticking (no tick of ours runs it): Tipsy II runs a level's
     * time, then Tipsy I a level's time afresh, then none. The levels under the top one are kept with it when saved.
     * (It once fell away whole: the next level, added in the event of the last one's running out, went with it.)
     */
    private static void tipsyWearsOff(GameTestHelper helper) {
        var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(1, 2, 1));
        Drinks.tipsy(pig, 2);
        var two = pig.getEffect(DrinkEffects.TIPSY);
        check(helper, two != null && two.getAmplifier() == 1, "two glasses: Tipsy II: " + two);
        var saved = net.minecraft.world.effect.MobEffectInstance.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, two).getOrThrow();
        check(helper, saved.toString().contains("hidden_effect"), "the level under it is saved with it: " + saved);
        int level = Drinks.TIPSY_TICKS;
        helper.runAfterDelay(level + 20, () -> {
            var one = pig.getEffect(DrinkEffects.TIPSY);
            check(helper, one != null && one.getAmplifier() == 0 && one.getDuration() > level - 40,
                    "a level's time on: Tipsy I, with a level's time of its own: " + one);
            helper.runAfterDelay(level, () -> {
                check(helper, !pig.hasEffect(DrinkEffects.TIPSY), "another level's time on: sober: " + pig.getEffect(DrinkEffects.TIPSY));
                helper.succeed();
            });
        });
    }

    /**
     * How well a player holds their drink is their own (drink/Tolerance): a weak drinker's glass counts twice, a strong
     * one's half (the part kept for the next glass, forgotten after a level's time), one who never gets drunk is not
     * tipsy at all but warmed all the same; an average one, as everyone was before, is the control. The client's word
     * and the player's save carry it whole.
     */
    private static void tolerance(GameTestHelper helper) {
        int average = tipsyAfter(helper, null, Liquid.RED_WINE, 1);
        check(helper, average == 1, "average: a glass of wine is Tipsy I, as before: " + average);
        int weak = tipsyAfter(helper, Tolerance.WEAK, Liquid.RED_WINE, 1);
        check(helper, weak == 2, "weak: a glass of wine counts twice: " + weak);
        int strongOne = tipsyAfter(helper, Tolerance.STRONG, Liquid.RED_WINE, 1);
        int strongTwo = tipsyAfter(helper, Tolerance.STRONG, Liquid.RED_WINE, 2);
        check(helper, strongOne == 0 && strongTwo == 1, "strong: two glasses for a level: " + strongOne + ", " + strongTwo);
        ServerPlayer never = DrinkGameTests.serverPlayer(helper);
        never.setGameMode(GameType.SURVIVAL);
        Tolerance.set(never, Tolerance.NEVER);
        for (int i = 0; i < 3; i++) {
            new ItemStack(DrinkLiquids.of(Liquid.VODKA).bottle().get()).finishUsingItem(helper.getLevel(), never);
        }
        check(helper, !never.hasEffect(DrinkEffects.TIPSY) && never.hasEffect(DrinkEffects.WARMTH),
                "never drunk: three vodkas, not tipsy but warm: " + never.getActiveEffects());

        // a strong drinker's half glass is forgotten once a level's time has gone by
        ServerPlayer late = DrinkGameTests.serverPlayer(helper);
        late.setGameMode(GameType.SURVIVAL);
        long now = helper.getLevel().getGameTime();
        late.setData(DrinkEffects.DRINKING, new Tolerance.Drinking(Tolerance.STRONG, 0.5F, now - 90 * 20 - 1));
        new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bottle().get()).finishUsingItem(helper.getLevel(), late);
        check(helper, !late.hasEffect(DrinkEffects.TIPSY), "a half glass long ago does not add up: " + late.getData(DrinkEffects.DRINKING));

        // the client's word, and the player's save
        var buffer = io.netty.buffer.Unpooled.buffer();
        Tolerance.Told.STREAM_CODEC.encode(buffer, new Tolerance.Told(Tolerance.STRONG));
        check(helper, Tolerance.Told.STREAM_CODEC.decode(buffer).tolerance() == Tolerance.STRONG, "the client's setting crosses whole");
        for (int odd : new int[] {99, -1}) {
            var bad = io.netty.buffer.Unpooled.buffer();
            net.minecraft.network.VarInt.write(bad, odd);
            Tolerance read = Tolerance.Told.STREAM_CODEC.decode(bad).tolerance();
            check(helper, read == (odd < 0 ? Tolerance.WEAK : Tolerance.NEVER), "a number out of range is read as the nearest: " + odd + " " + read);
        }
        Tolerance.Drinking kept = new Tolerance.Drinking(Tolerance.WEAK, 0.5F, 1234L);
        var saved = Tolerance.Drinking.CODEC.codec().encodeStart(com.mojang.serialization.JsonOps.INSTANCE, kept).getOrThrow();
        check(helper, saved.toString().contains("\"last_drink\"")
                && Tolerance.Drinking.CODEC.codec().parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow().equals(kept),
                "saved with the player, snake_case: " + saved);
        helper.succeed();
    }

    /**
     * Too much coffee or tea and a bed is refused (drink/Caffeine), for a player who has turned it on only: two coffees
     * are not too much, three are, five teas too, cocoa never; it wears off with time; another reason not to sleep is
     * still the one said. The client's word and the player's save carry it whole.
     */
    private static void caffeine(GameTestHelper helper) {
        ServerPlayer player = drinkerOf(helper, Liquid.COFFEE, 3);
        check(helper, !refused(helper, player), "off, as it is unless turned on: three coffees, and to bed");
        Caffeine.set(player, true);
        check(helper, refused(helper, player), "on: too much caffeine to sleep, the coffees drunk before counted: " + Caffeine.left(player));
        var monsters = net.neoforged.neoforge.event.EventHooks.canPlayerStartSleeping(player, player.blockPosition(),
                com.mojang.datafixers.util.Either.left(net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_SAFE));
        check(helper, monsters.left().orElse(null) == net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_SAFE, "monsters near are still what is said");
        long now = helper.getLevel().getGameTime();
        player.setData(DrinkEffects.CAFFEINE, new Caffeine.Drunk(true, 6, now - Caffeine.WEARS_TICKS * 3 / 2 + 40));
        check(helper, refused(helper, player), "three coffees, one and a half parts all but worn off: still awake");
        player.setData(DrinkEffects.CAFFEINE, new Caffeine.Drunk(true, 6, now - Caffeine.WEARS_TICKS * 3 / 2 - 40));
        check(helper, !refused(helper, player), "a little later, asleep: " + Caffeine.left(player));
        // drunk by the clock of an older world, which this one has not reached yet: long worn off
        player.setData(DrinkEffects.CAFFEINE, new Caffeine.Drunk(true, 6, now + 1_000_000));
        check(helper, !refused(helper, player), "a server's world begun anew, its players kept: " + Caffeine.left(player));
        for (var cup : java.util.List.of(java.util.Map.entry(Liquid.COFFEE, 2), java.util.Map.entry(Liquid.BLACK_TEA, 4), java.util.Map.entry(Liquid.HOT_COCOA, 8))) {
            ServerPlayer some = drinkerOf(helper, cup.getKey(), cup.getValue());
            Caffeine.set(some, true);
            check(helper, !refused(helper, some), cup.getValue() + " of " + cup.getKey().id() + " are not too much");
        }
        ServerPlayer teas = drinkerOf(helper, Liquid.BLACK_TEA, 5);
        Caffeine.set(teas, true);
        check(helper, refused(helper, teas), "five teas are");
        ServerPlayer slow = drinkerOf(helper, Liquid.BLACK_TEA, 0);
        Caffeine.set(slow, true);
        for (int cup = 0; cup < 5; cup++) {  // ten seconds from one to the next: the first wears off meanwhile
            Caffeine.Drunk before = slow.getData(DrinkEffects.CAFFEINE);
            slow.setData(DrinkEffects.CAFFEINE, new Caffeine.Drunk(true, before.parts(), before.since() - 200));
            Caffeine.drunk(slow, Liquid.BLACK_TEA);
        }
        check(helper, refused(helper, slow), "five teas one after another, as they are drunk: " + Caffeine.left(slow));
        ServerPlayer many = drinkerOf(helper, Liquid.COFFEE, 12);
        check(helper, Caffeine.left(many) <= Caffeine.MOST, "no more counted than a night's worth");

        var buffer = io.netty.buffer.Unpooled.buffer();
        Caffeine.Told.STREAM_CODEC.encode(buffer, new Caffeine.Told(true));
        check(helper, Caffeine.Told.STREAM_CODEC.decode(buffer).keepsAwake(), "the client's setting crosses whole");
        Caffeine.Drunk kept = new Caffeine.Drunk(true, 4.5F, 1234L);
        var saved = Caffeine.Drunk.CODEC.codec().encodeStart(com.mojang.serialization.JsonOps.INSTANCE, kept).getOrThrow();
        check(helper, saved.toString().contains("\"keeps_awake\"")
                && Caffeine.Drunk.CODEC.codec().parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow().equals(kept), "saved with the player: " + saved);
        helper.succeed();
    }

    /** A fresh player who has drunk {@code cups} bottles of {@code liquid}. */
    private static ServerPlayer drinkerOf(GameTestHelper helper, Liquid liquid, int cups) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (int i = 0; i < cups; i++) {
            new ItemStack(DrinkLiquids.of(liquid).bottle().get()).finishUsingItem(helper.getLevel(), player);
        }
        return player;
    }

    /** Whether a bed that would take {@code player} is refused them for their caffeine, asked as the game asks. */
    private static boolean refused(GameTestHelper helper, ServerPlayer player) {
        var answer = net.neoforged.neoforge.event.EventHooks.canPlayerStartSleeping(player, player.blockPosition(),
                com.mojang.datafixers.util.Either.right(net.minecraft.util.Unit.INSTANCE));
        answer.left().ifPresent(problem -> check(helper, problem.message() != null
                && problem.message().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                && said.getKey().equals("nookcask.caffeine.awake"), "says why: " + problem));
        return answer.left().isPresent();
    }

    /** The Tipsy level (0 for none) a fresh player of {@code tolerance} (null: never set) has after {@code glasses}. */
    private static int tipsyAfter(GameTestHelper helper, Tolerance tolerance, Liquid liquid, int glasses) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        if (tolerance != null) {
            Tolerance.set(player, tolerance);
        }
        for (int i = 0; i < glasses; i++) {
            new ItemStack(DrinkLiquids.of(liquid).bottle().get()).finishUsingItem(helper.getLevel(), player);
        }
        var tipsy = player.getEffect(DrinkEffects.TIPSY);
        return tipsy == null ? 0 : tipsy.getAmplifier() + 1;
    }
}
