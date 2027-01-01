package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nookcask.NookCask;
import dev.nookcask.bar.BeerTapBlock;
import dev.nookcask.bar.BeerTapBlockEntity;
import dev.nookcask.bar.KegBlockEntity;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.bar.TeapotItem;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.brewery.CharcoalFilterBlockEntity;
import dev.nookcask.brewery.MaltKilnBlockEntity;
import dev.nookcask.cafe.CocoaPotBlockEntity;
import dev.nookcask.cafe.CoffeeMachineBlockEntity;
import dev.nookcask.cafe.CoffeeRoasterBlockEntity;
import dev.nookcask.cafe.SamovarBlockEntity;
import dev.nookcask.crops.TallPerennialBlock;
import dev.nookcask.crops.TeaBushBlock;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.TallMachineBlock;
import dev.nookcask.registry.DrinkBar;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkCafe;
import dev.nookcask.registry.DrinkCrops;
import dev.nookcask.registry.DrinkKitchen;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMachines;
import dev.nookcask.registry.DrinkSounds;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The add-on's sounds: each event of ours has its sounds.json entry, every file it names, and its subtitle in the eight
 * languages, and nothing is listed that no event plays; what the user picked by ear (2026-12-26) is what is heard where a hand
 * or a machine does the thing, at the volume it was set for; and a machine is heard at its work only while it works.
 */
final class SoundTests {
    private SoundTests() {}

    static void register() {
        test("sounds_each_has_its_files_and_subtitle", SoundTests::whole);
        test("sounds_hands_and_handles_play_their_own", SoundTests::played);
        test("sounds_what_is_grown_is_picked_wired_and_cut_to_its_own", SoundTests::fieldAndLarder);
        test("sounds_a_drink_is_heard_as_it_is_poured", SoundTests::poured);
        test("sounds_a_brew_is_one_pump_from_end_to_end", SoundTests::brewed);
        test("sounds_a_teapot_comes_to_its_strength_in_silence", SoundTests::steeped);
        test("sounds_a_machine_is_heard_while_it_works", SoundTests::atWork);
    }

    private static final String[] LANGS = {"en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br"};

    private static void whole(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        JsonObject table = JsonParser.parseString(AssetTests.read("/assets/nookcask/sounds.json")).getAsJsonObject();
        List<JsonObject> langs = new ArrayList<>();
        for (String lang : LANGS) {
            langs.add(JsonParser.parseString(AssetTests.read("/assets/nookcask/lang/" + lang + ".json")).getAsJsonObject());
        }
        int ours = 0;
        for (SoundEvent event : BuiltInRegistries.SOUND_EVENT) {
            Identifier id = BuiltInRegistries.SOUND_EVENT.getKey(event);
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            ours++;
            if (!table.has(id.getPath())) {
                missing.add("sounds.json entry " + id);
                continue;
            }
            JsonObject entry = table.getAsJsonObject(id.getPath());
            for (var sound : entry.getAsJsonArray("sounds")) {
                String name = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
                String ns = name.substring(0, name.indexOf(':'));
                if (!AssetTests.exists("/assets/" + ns + "/sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg")) {
                    missing.add("file " + name + " of " + id);
                }
            }
            String subtitle = entry.has("subtitle") ? entry.get("subtitle").getAsString() : null;
            if (subtitle == null) {
                missing.add("subtitle of " + id);
                continue;
            }
            for (int i = 0; i < LANGS.length; i++) {
                if (!langs.get(i).has(subtitle)) {
                    missing.add(LANGS[i] + " " + subtitle);
                }
            }
        }
        for (String entry : table.keySet()) {
            if (!BuiltInRegistries.SOUND_EVENT.containsKey(NookCask.id(entry))) {
                missing.add("an event for " + entry);
            }
        }
        check(helper, ours >= 8, "the add-on's sound events are registered: " + ours);
        check(helper, missing.isEmpty(), "missing: " + missing);
        helper.succeed();
    }

    private static void played(GameTestHelper helper) {
        ServerPlayer player = listener(helper);

        // a bottle slid into a Wine Rack, and drawn out again
        BlockPos rack = new BlockPos(3, 2, 3);
        helper.setBlock(rack, DrinkBar.WINE_RACKS.get("spruce").get().defaultBlockState());
        use(helper, player, rack, new ItemStack(DrinkLiquids.of(Liquid.RED_WINE).bottle().get()));
        check(helper, played(heard(player), DrinkSounds.WINE_RACK_SLIDE.get(), 1.0F), "a bottle slides into the rack");
        player.getInventory().clearContent();
        use(helper, player, rack, ItemStack.EMPTY);
        check(helper, played(heard(player), DrinkSounds.WINE_RACK_SLIDE.get(), 1.0F), "and slides out");

        // the Bottler corks a bottle of wine, and presses a crown cap onto a bottle of beer
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, DrinkBottling.BOTTLER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        BottlerBlockEntity bottler = helper.getBlockEntity(at, BottlerBlockEntity.class);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_WINE), 1_000);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_WINE_BOTTLE.get()));
        bottler.giveIn(new ItemStack(DrinkBottling.CORK.get()));
        turn(helper, bottler, BottlerBlockEntity.TURNS);
        List<ClientboundSoundPacket> corked = heard(player);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).is(DrinkBottling.BOTTLED_RED_WINE.get())
                && played(corked, DrinkSounds.BOTTLER_CORK.get(), 1.0F), "the cork is driven in: " + names(corked));
        bottler.removeItem(BottlerBlockEntity.OUTPUT, 1);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.BEER), 1_000);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()));
        bottler.giveIn(new ItemStack(DrinkBottling.CROWN_CAP.get()));
        turn(helper, bottler, BottlerBlockEntity.TURNS);
        List<ClientboundSoundPacket> capped = heard(player);
        check(helper, bottler.getItem(BottlerBlockEntity.OUTPUT).is(DrinkBottling.BOTTLED_BEER.get())
                && !played(capped, DrinkSounds.BOTTLER_CORK.get(), 1.0F) && played(capped, DrinkSounds.BOTTLER_CAP.get(), 1.0F),
                "a crown cap, not a cork: " + names(capped));

        // the Coffee Roaster's drum, at the volume it was heard at
        BlockPos roast = new BlockPos(5, 2, 3);
        helper.setBlock(roast.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(roast, DrinkCafe.COFFEE_ROASTER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        CoffeeRoasterBlockEntity roaster = helper.getBlockEntity(roast, CoffeeRoasterBlockEntity.class);
        roaster.setItem(CoffeeRoasterBlockEntity.INPUT, new ItemStack(DrinkCafe.GREEN_COFFEE_BEANS.get()));
        ((Crankable) roaster).turn(helper.getLevel());
        List<ClientboundSoundPacket> drum = heard(player);
        check(helper, played(drum, DrinkSounds.ROASTER_TURN.get(), 1.0F), "the drum turns, loud as heard: " + names(drum));
        helper.succeed();
    }

    /** Grapes, hops, coffee cherries and tea off their plants; the wire over a hop yard and between a vineyard's posts; a piece of a cheese. */
    private static void fieldAndLarder(GameTestHelper helper) {
        ServerPlayer player = listener(helper);
        ServerLevel level = helper.getLevel();
        List<TallPerennialBlock> tall = new ArrayList<>(List.of(DrinkCrops.HOP_BINE.get(), DrinkCrops.COFFEE_SHRUB.get()));
        DrinkCrops.varieties().forEach(variety -> tall.add(variety.vine().get()));
        BlockPos plant = new BlockPos(1, 2, 1);
        BlockPos abs = helper.absolutePos(plant);
        for (TallPerennialBlock block : tall) {
            BlockState ripe = block.defaultBlockState().setValue(TallPerennialBlock.AGE, TallPerennialBlock.RIPE);
            level.setBlock(abs, ripe, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(abs.above(), ripe.setValue(TallPerennialBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            heard(player);
            block.pick(level, abs, abs, player);
            check(helper, onlyAt(player, abs, DrinkSounds.CROP_PICK.get(), 1.0F), block + " is picked");
        }
        level.setBlock(abs.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(abs, DrinkCrops.TEA_BUSH.get().defaultBlockState().setValue(TeaBushBlock.AGE, TeaBushBlock.FLUSHING),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        heard(player);
        DrinkCrops.TEA_BUSH.get().pluck(level, abs, player);
        check(helper, onlyAt(player, abs, DrinkSounds.CROP_PICK.get(), 1.0F), "tea is plucked");

        for (int x = 1; x <= 3; x += 2) { // a post, a block between, a post
            onTop(helper, player, new BlockPos(x, 1, 4), Blocks.GRASS_BLOCK, new ItemStack(DrinkCrops.TRELLIS_POST_ITEM.get()));
        }
        for (int x = 5; x <= 6; x++) { // two hop poles side by side
            onTop(helper, player, new BlockPos(x, 1, 4), Blocks.FARMLAND, new ItemStack(DrinkCrops.HOP_POLE_ITEM.get()));
        }
        for (BlockPos strung : List.of(new BlockPos(1, 2, 4), new BlockPos(5, 3, 4))) {
            ItemStack wire = new ItemStack(DrinkCrops.TRELLIS_WIRE.get(), 1);
            heard(player);
            use(helper, player, strung, wire);
            check(helper, wire.isEmpty() && onlyAt(player, helper.absolutePos(strung), DrinkSounds.TRELLIS_WIRE_TIE.get(), 1.0F), "a wire is strung at " + strung);
        }

        BlockPos cheese = new BlockPos(5, 2, 1);
        helper.setBlock(cheese.below(), Blocks.OAK_PLANKS);
        helper.setBlock(cheese, DrinkKitchen.CHEESE_WHEEL.get());
        player.getInventory().clearContent();
        heard(player);
        use(helper, player, cheese, ItemStack.EMPTY);
        check(helper, !player.getMainHandItem().isEmpty() && onlyAt(player, helper.absolutePos(cheese), DrinkSounds.CHEESE_CUT.get(), 1.0F), "a piece is cut out of the cheese");
        helper.succeed();
    }

    /** Beer frothing out of the Beer Tap and another drink running out of it, its lever with both; a glass out of a bottle; tea out of a pot, in the hand and standing. */
    private static void poured(GameTestHelper helper) {
        ServerPlayer player = listener(helper);
        ServerLevel level = helper.getLevel();
        for (Liquid liquid : List.of(Liquid.BEER, Liquid.WHITE_WINE)) {
            BlockPos keg = new BlockPos(liquid == Liquid.BEER ? 1 : 3, 1, 1);
            BlockPos tapAt = helper.absolutePos(keg.above());
            helper.setBlock(keg, DrinkBar.KEG.get());
            helper.setBlock(keg.above(), DrinkBar.BEER_TAP.get().defaultBlockState().setValue(BeerTapBlock.FACING, Direction.NORTH));
            Move.insertExactly(helper.getBlockEntity(keg, KegBlockEntity.class).tank(), FluidResource.of(DrinkLiquids.fluid(liquid)), 250);
            BeerTapBlockEntity tap = helper.getBlockEntity(keg.above(), BeerTapBlockEntity.class);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DrinkVessels.BEER_MUG_ITEM.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(tapAt.getX() + 0.5, tapAt.getY() + 1 / 16.0, tapAt.getZ() + 3 / 16.0), Direction.UP, tapAt, false));
            for (int i = 0; i < CupStand.SLIDE + 2; i++) {
                BeerTapBlockEntity.serverTick(level, tapAt, level.getBlockState(tapAt), tap);
            }
            heard(player);
            Component why = BeerTapBlock.pour(level, tapAt, level.getBlockState(tapAt));
            List<ClientboundSoundPacket> drawn = at(heard(player), tapAt);
            SoundEvent runs = (liquid == Liquid.BEER ? DrinkSounds.BEER_POUR : DrinkSounds.POUR).get();
            check(helper, why == null && drawn.size() == 2 && played(drawn, runs, 0.8F) && played(drawn, DrinkSounds.BEER_TAP_PULL.get(), 0.5F),
                    liquid.id() + " out of the tap: " + why + ", " + names(drawn));
        }

        BlockPos table = new BlockPos(5, 1, 1);
        BlockPos set = helper.absolutePos(table.above());
        helper.setBlock(table, Blocks.OAK_PLANKS);
        ItemStack teapot = new ItemStack(DrinkBar.TEAPOT_ITEM.get());
        teapot.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(new FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), 500)));
        for (ItemStack from : List.of(new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get()), teapot)) {
            helper.setBlock(table.above(), Blocks.AIR);
            helper.setBlock(table.above(), ModBlocks.WINE_GLASS.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, from);
            heard(player);
            player.gameMode.useItemOn(player, level, from, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(set.getX() + 0.5, set.getY() + 0.1, set.getZ() + 0.5), Direction.NORTH, set, false));
            boolean tea = from == teapot;
            check(helper, TablewareBlock.liquid(level, set, 0) == DrinkLiquids.fluid(tea ? Liquid.BLACK_TEA : Liquid.RED_WINE)
                    && onlyAt(player, set, (tea ? DrinkSounds.POUR : DrinkSounds.BOTTLE_POUR).get(), tea ? 0.6F : 1.0F), "a glass out of " + from);
        }

        helper.setBlock(table.above(), DrinkBar.TEAPOT.get());
        helper.getBlockEntity(table.above(), TeapotBlockEntity.class).setContents(new FluidStack(DrinkLiquids.fluid(Liquid.BLACK_TEA), 500));
        heard(player);
        use(helper, player, table.above(), new ItemStack(DrinkVessels.TEA_CUP_ITEM.get()));
        check(helper, onlyAt(player, set, DrinkSounds.POUR.get(), 0.8F), "a cup out of the pot on the table");
        helper.succeed();
    }

    /** The Espresso Machine's pump: pieces that follow one another, all of one take and at the pitch they were recorded in, and none that runs on into the pour. */
    private static void brewed(GameTestHelper helper) {
        ServerPlayer player = listener(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        BlockPos abs = helper.absolutePos(at);
        helper.setBlock(at, DrinkCafe.COFFEE_MACHINE.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        CoffeeMachineBlockEntity machine = helper.getBlockEntity(at, CoffeeMachineBlockEntity.class);
        machine.setItem(CoffeeMachineBlockEntity.COFFEE, new ItemStack(DrinkCafe.GROUND_COFFEE.get(), 1));
        machine.setItem(CoffeeMachineBlockEntity.CUP, new ItemStack(DrinkVessels.COFFEE_CUP_ITEM.get()));
        Tanks.set(machine.tanks().get(0).handler(), Fluids.WATER, 1_000);
        machine.energy().set(CoffeeMachineBlockEntity.CAPACITY);
        run(helper, machine, CupStand.SLIDE + 2);
        heard(player);
        check(helper, machine.press(helper.getLevel()) == null, "it brews");
        List<ClientboundSoundPacket> all = at(heard(player), abs);
        check(helper, all.size() == 2 && played(all, DrinkSounds.COFFEE_MACHINE_BUTTON.get(), 0.7F) && played(all, DrinkSounds.COFFEE_MACHINE_BREW.get(), 0.5F),
                "the button and the pump: " + names(all));
        List<ClientboundSoundPacket> pump = new ArrayList<>(all.stream().filter(s -> s.getSound().value() == DrinkSounds.COFFEE_MACHINE_BREW.get()).toList());
        for (int tick = 1; tick < CoffeeMachineBlockEntity.BREW_TICKS; tick++) {
            run(helper, machine, 1);
            List<ClientboundSoundPacket> now = at(heard(player), abs);
            check(helper, now.isEmpty() || tick == 28 && now.size() == 1 && now.getFirst().getSound().value() == DrinkSounds.COFFEE_MACHINE_BREW.get(),
                    "at tick " + tick + ": " + names(now));
            pump.addAll(now);
        }
        check(helper, pump.size() == 2 && pump.stream().allMatch(s -> s.getPitch() == 1.0F && s.getSeed() == pump.getFirst().getSeed()), "one pump, all through: " + names(pump));
        run(helper, machine, 1);
        List<ClientboundSoundPacket> served = at(heard(player), abs);
        check(helper, served.size() == 1 && played(served, DrinkSounds.POUR.get(), 0.8F), "then the pour alone: " + names(served));
        helper.succeed();
    }

    /** The tea in a teapot over heat is done without a sound (the user, 2026-12-26). */
    private static void steeped(GameTestHelper helper) {
        ServerPlayer player = listener(helper);
        BlockPos at = new BlockPos(3, 2, 3);
        BlockPos abs = helper.absolutePos(at);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(at, DrinkBar.TEAPOT.get());
        TeapotBlockEntity pot = helper.getBlockEntity(at, TeapotBlockEntity.class);
        pot.setContents(new FluidStack(Fluids.WATER, TeapotItem.CAPACITY));
        pot.steep(4);
        heard(player);
        for (int i = 0; i < TeapotBlockEntity.STEEP; i++) {
            TeapotBlockEntity.serverTick(helper.getLevel(), abs, pot);
        }
        List<ClientboundSoundPacket> all = at(heard(player), abs);
        check(helper, pot.contents().is(DrinkLiquids.fluid(Liquid.BLACK_TEA)) && all.isEmpty(), "tea, and not a sound: " + pot.contents() + ", " + names(all));
        helper.succeed();
    }

    /**
     * What a machine is heard by now and then (DrinkMachineBlock.workSound, which the client asks): its own sound at work, nothing
     * idle; the Samovar's boil only with something in it to boil, the kiln's fire as long as it burns, a tall one at one half alone.
     */
    private static void atWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // the Samovar: lit, with water; emptied, its fire burns on and nothing boils
        BlockPos at = new BlockPos(1, 2, 1);
        DrinkMachineBlockEntity samovar = place(helper, at, DrinkCafe.SAMOVAR.get(), null);
        Tanks.set(samovar.tanks().get(0).handler(), Fluids.WATER, 1_000);
        silent(helper, at, "a cold Samovar");
        samovar.setItem(SamovarBlockEntity.LEAVES, new ItemStack(DrinkCafe.BLACK_TEA_LEAVES.get(), 2));
        samovar.setItem(SamovarBlockEntity.FUEL, new ItemStack(Items.CHARCOAL));
        run(helper, samovar, 2);
        sounds(helper, at, DrinkSounds.SAMOVAR_BOIL.get());
        samovar.tanks().forEach(tank -> Tanks.set(tank.handler(), Fluids.EMPTY, 0));
        silent(helper, at, "an empty Samovar over its fire");

        // the Cocoa Pot, over heat
        at = new BlockPos(3, 2, 1);
        DrinkMachineBlockEntity pot = place(helper, at, DrinkCafe.COCOA_POT.get(), null);
        Tanks.set(pot.tanks().get(0).handler(), NeoForgeMod.MILK.get(), 500);
        pot.setItem(CocoaPotBlockEntity.COCOA, new ItemStack(DrinkCafe.COCOA_POWDER.get(), 3));
        pot.setItem(CocoaPotBlockEntity.SUGAR, new ItemStack(Items.SUGAR, 3));
        run(helper, pot, 2);
        silent(helper, at, "a cold Cocoa Pot");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, pot, 2);
        sounds(helper, at, DrinkSounds.COCOA_POT_BUBBLE.get());

        // the Malt Kiln: its fire, and still its fire with the grain gone
        at = new BlockPos(5, 2, 1);
        DrinkMachineBlockEntity kiln = place(helper, at, DrinkMachines.MALT_KILN.get(), null);
        kiln.setItem(MaltKilnBlockEntity.INPUT, new ItemStack(DrinkCrops.BARLEY_GRAIN.get(), 4));
        Tanks.set(kiln.tanks().get(0).handler(), Fluids.WATER, MaltKilnBlockEntity.WATER);
        run(helper, kiln, 2);
        silent(helper, at, "a cold kiln");
        kiln.setItem(MaltKilnBlockEntity.FUEL, new ItemStack(Items.CHARCOAL));
        run(helper, kiln, 2);
        sounds(helper, at, DrinkSounds.MALT_KILN_BURN.get());
        kiln.setItem(MaltKilnBlockEntity.INPUT, ItemStack.EMPTY);
        sounds(helper, at, DrinkSounds.MALT_KILN_BURN.get());

        // the Pot Still, by its lower half
        at = new BlockPos(1, 2, 4);
        DrinkMachineBlockEntity still = place(helper, at, DrinkMachines.POT_STILL.get(), DoubleBlockHalf.LOWER);
        Tanks.set(still.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.WASH), 1_500);
        run(helper, still, 2);
        silent(helper, at, "a cold still");
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        run(helper, still, 2);
        sounds(helper, at, DrinkSounds.POT_STILL_RUN.get());
        silent(helper, at.above(), "its upper half");

        // the Charcoal Filter, while drops are on their way down
        at = new BlockPos(3, 2, 4);
        DrinkMachineBlockEntity filter = place(helper, at, DrinkMachines.CHARCOAL_FILTER.get(), null);
        Tanks.set(filter.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.NEW_MAKE), 1_000);
        run(helper, filter, 2);
        silent(helper, at, "a filter with no charcoal");
        filter.setItem(CharcoalFilterBlockEntity.CHARCOAL, new ItemStack(Items.CHARCOAL));
        run(helper, filter, 2);
        sounds(helper, at, DrinkSounds.CHARCOAL_FILTER_DRIP.get());

        // the Fermentation Tank is heard by its airlock (FermentationTankBlock.workingTick), not over that
        at = new BlockPos(5, 2, 4);
        DrinkMachineBlockEntity tank = place(helper, at, DrinkMachines.FERMENTATION_TANK.get(), DoubleBlockHalf.LOWER);
        Tanks.set(tank.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.RED_MUST), 1_500);
        run(helper, tank, 2);
        check(helper, level.getBlockState(helper.absolutePos(at)).getValue(DrinkMachineBlock.RUNNING), "the tank works");
        silent(helper, at, "a tank at work, but for its airlock");
        helper.succeed();
    }

    private static @Nullable SoundEvent workSound(GameTestHelper helper, BlockPos at) {
        BlockPos abs = helper.absolutePos(at);
        BlockState state = helper.getLevel().getBlockState(abs);
        return ((DrinkMachineBlock) state.getBlock()).workSound(helper.getLevel(), abs, state);
    }

    private static void silent(GameTestHelper helper, BlockPos at, String what) {
        SoundEvent sound = workSound(helper, at);
        check(helper, sound == null, what + " is not heard: " + (sound == null ? "" : sound.location()));
    }

    private static void sounds(GameTestHelper helper, BlockPos at, SoundEvent own) {
        SoundEvent sound = workSound(helper, at);
        check(helper, sound == own, own.location() + " at work: " + (sound == null ? "nothing" : sound.location()));
    }

    /** {@code block} at {@code at}, facing north; with {@code half}, both halves of a tall one. */
    private static DrinkMachineBlockEntity place(GameTestHelper helper, BlockPos at, Block block, @Nullable DoubleBlockHalf half) {
        BlockState state = block.defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH);
        helper.setBlock(at, state);
        if (half != null) {
            helper.setBlock(at.above(), state.setValue(TallMachineBlock.HALF, DoubleBlockHalf.UPPER));
        }
        return helper.getBlockEntity(at, DrinkMachineBlockEntity.class);
    }

    /** Ticks the machine {@code n} times, as the server would. */
    private static void run(GameTestHelper helper, DrinkMachineBlockEntity machine, int n) {
        for (int i = 0; i < n; i++) {
            DrinkMachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), helper.getLevel().getBlockState(machine.getBlockPos()), machine);
        }
    }

    /** A player in reach of the whole room, with an ear open: nothing heard yet. */
    private static ServerPlayer listener(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(4.5, 1, 6.5));
        player.snapTo(near.x, near.y, near.z);
        heard(player);
        return player;
    }

    /** {@code held} used on the top of {@code under}, set there first. */
    private static void onTop(GameTestHelper helper, ServerPlayer player, BlockPos at, Block under, ItemStack held) {
        helper.setBlock(at, under);
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5), Direction.UP, abs, false));
    }

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos abs = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ()), Direction.NORTH, abs, false));
    }

    private static void turn(GameTestHelper helper, BottlerBlockEntity bottler, int n) {
        for (int i = 0; i < n; i++) {
            ((Crankable) bottler).turn(helper.getLevel());
        }
    }

    /** The sounds {@code player} has been sent since last asked. */
    private static List<ClientboundSoundPacket> heard(ServerPlayer player) {
        var channel = (EmbeddedChannel) player.connection.getConnection().channel();
        channel.runPendingTasks();
        channel.flushOutbound();
        List<ClientboundSoundPacket> heard = new ArrayList<>();
        for (Object sent = channel.readOutbound(); sent != null; sent = channel.readOutbound()) {
            if (sent instanceof ClientboundSoundPacket sound) {
                heard.add(sound);
            }
        }
        return heard;
    }

    /**
     * What of it came from the block at {@code abs}: the rooms beside this one are heard too. Within a block of its middle, for a
     * packet tells the place in floats, and the tests may stand ten million blocks out, where a float has no halves.
     */
    private static List<ClientboundSoundPacket> at(List<ClientboundSoundPacket> heard, BlockPos abs) {
        Vec3 middle = Vec3.atCenterOf(abs);
        return heard.stream().filter(s -> Math.abs(s.getX() - middle.x) <= 1 && Math.abs(s.getY() - middle.y) <= 1 && Math.abs(s.getZ() - middle.z) <= 1).toList();
    }

    /** Whether {@code event} is what {@code player} has heard from the block at {@code abs} since last asked, and nothing else. */
    private static boolean onlyAt(ServerPlayer player, BlockPos abs, SoundEvent event, float volume) {
        List<ClientboundSoundPacket> there = at(heard(player), abs);
        return there.size() == 1 && played(there, event, volume);
    }

    private static boolean played(List<ClientboundSoundPacket> heard, SoundEvent event, float volume) {
        return heard.stream().anyMatch(s -> s.getSound().value() == event && Math.abs(s.getVolume() - volume) < 0.01F);
    }

    private static List<String> names(List<ClientboundSoundPacket> heard) {
        return heard.stream().map(s -> s.getSound().value().location() + "@" + s.getVolume()).toList();
    }
}
