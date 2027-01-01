package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlerBlockEntity;
import dev.nookcask.drink.Drinks;
import dev.nookcask.drink.Steaming;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.machine.CupStand;
import dev.nookcask.machine.DrinkMachineBlock;
import dev.nookcask.machine.DrinkMachineBlockEntity;
import dev.nookcask.machine.Eased;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkParticles;
import dev.nookcask.registry.DrinkVessels;
import dev.nookcask.winery.FermentationTankBlock;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Crankable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What is seen to move, as far as it is worked out where a test can ask: values that ease to where they should stand, how a
 * cup is poured, the Bottler's filler, the airlock's cap; the heads on the drinks; the particles' pictures and the moving
 * parts' models there. (How it all looks is seen in the client.)
 */
final class LooksTests {
    private LooksTests() {}

    static void register() {
        test("looks_a_value_eases_to_where_it_should_stand", LooksTests::eased);
        test("looks_a_pour_opens_falls_fills_and_shuts", LooksTests::pour);
        test("looks_the_bottlers_filler_is_down_between_its_turns", LooksTests::filler);
        test("looks_the_bottlers_filler_is_seen_down_at_any_speed", LooksTests::geared);
        test("looks_the_last_of_a_liquid_sinks_as_the_rest_did", LooksTests::last);
        test("looks_the_press_drips_outside_its_basket", LooksTests::drips);
        test("looks_the_airlocks_cap_hops_and_sits", LooksTests::airlock);
        test("looks_beer_coffee_and_cocoa_have_heads", LooksTests::heads);
        test("looks_particles_and_moving_parts_are_there", LooksTests::there);
        test("looks_steam_rises_from_the_glass_it_is_in", LooksTests::mouths);
        test("looks_a_drinks_effects_are_icons_and_no_swirls", LooksTests::quiet);
        test("looks_a_cup_in_the_hand_leaves_its_saucer", LooksTests::saucers);
    }

    /**
     * The user, 2026-12-25: 「コーヒーとか飲む時に、ソーサーごと持っちゃってる気がする」, and 2026-12-26: 「手に持った瞬間にソーサーが消えるのはおかしい」: in either hand,
     * full or empty, the cup alone while it is off its saucer (client/SaucerSeen says when) and else both, as everywhere else.
     */
    private static void saucers(GameTestHelper helper) {
        for (String cup : List.of("tea_cup", "coffee_cup")) {
            JsonObject item = JsonParser.parseString(AssetTests.read("/assets/nookcask/items/" + cup + ".json")).getAsJsonObject().getAsJsonObject("model");
            for (ItemDisplayContext shown : ItemDisplayContext.values()) {
                boolean hand = shown.firstPerson() || shown.getSerializedName().startsWith("thirdperson");
                for (boolean off : new boolean[] {false, true}) {
                    Set<String> models = new HashSet<>();
                    models(item, shown.getSerializedName(), off, models);
                    List<String> cups = models.stream().filter(model -> model.matches("nookcask:block/" + cup + "_(1|held)")).toList();
                    check(helper, cups.size() == 1, cup + " is drawn, " + shown.getSerializedName() + ": " + cups);
                    String model = cups.getFirst();
                    float wide = 0;
                    for (var element : JsonParser.parseString(AssetTests.read("/assets/nookcask/models/" + model.substring(9) + ".json")).getAsJsonObject().getAsJsonArray("elements")) {
                        JsonObject box = element.getAsJsonObject();
                        wide = Math.max(wide, box.getAsJsonArray("to").get(2).getAsFloat() - box.getAsJsonArray("from").get(2).getAsFloat());
                    }
                    check(helper, hand && off ? wide < 5 : wide > 5, model + ", " + shown.getSerializedName() + (off ? ", off its saucer" : "") + ": " + wide + " wide");
                }
            }
        }
        helper.succeed();
    }

    /** Every model {@code item} may be drawn with, shown so, a cup {@code off} its saucer or not. */
    private static void models(JsonObject item, String shown, boolean off, Set<String> into) {
        if (item.has("property") && item.get("property").getAsString().equals("nookcask:off_its_saucer")) {
            models(item.getAsJsonObject(off ? "on_true" : "on_false"), shown, off, into);
            return;
        }
        if (item.has("property") && item.get("property").getAsString().equals("minecraft:display_context")) {
            for (var one : item.getAsJsonArray("cases")) {
                var when = one.getAsJsonObject().get("when");
                if (when.isJsonArray() ? when.getAsJsonArray().contains(new JsonPrimitive(shown)) : when.getAsString().equals(shown)) {
                    models(one.getAsJsonObject().getAsJsonObject("model"), shown, off, into);
                    return;
                }
            }
            models(item.getAsJsonObject("fallback"), shown, off, into);
        } else if (item.has("model") && item.get("model").isJsonPrimitive()) {
            into.add(item.get("model").getAsString());
        } else {
            for (var part : item.entrySet()) {
                each(part.getValue(), shown, off, into);
            }
        }
    }

    private static void each(JsonElement part, String shown, boolean off, Set<String> into) {
        if (part.isJsonArray()) {
            part.getAsJsonArray().forEach(one -> each(one, shown, off, into));
        } else if (part.isJsonObject()) {
            models(part.getAsJsonObject(), shown, off, into);
        }
    }

    private static void eased(GameTestHelper helper) {
        Eased level = new Eased(0.2);
        check(helper, level.to(0.5, 1_000) == 0.5F, "first seen, it stands where it should");
        float once = level.to(1, 1_001);
        check(helper, once > 0.59F && once < 0.61F, "a fifth of the way in a tick: " + once);
        check(helper, level.to(1, 1_001) == once, "asked twice in a frame, it stands still");
        Eased frames = new Eased(0.2);
        frames.to(0.5, 1_000);
        float many = 0;
        for (int i = 1; i <= 16; i++) {
            many = frames.to(1, 1_000 + i / 16.0);
        }
        check(helper, Math.abs(many - once) < 0.001F, "as far in sixteen frames as in one: " + many + ", " + once);
        check(helper, level.to(0, 1_060) == 0, "out of sight for a while, it is where it should be at once");
        check(helper, Eased.smooth(-1) == 0 && Eased.smooth(0.5) == 0.5F && Eased.smooth(3) == 1, "a movement begins at 0 and ends at 1");
        helper.succeed();
    }

    /** The tap opens before the stream falls, the drink rises once it has landed, and is full as the stream's end is down; then the tap is shut. */
    private static void pour(GameTestHelper helper) {
        ItemStack[] slot = {new ItemStack(DrinkVessels.BEER_MUG_ITEM.get())};
        CupStand stand = new CupStand(() -> slot[0], cup -> slot[0] = cup);
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        for (int i = 0; i <= CupStand.SLIDE; i++) {
            stand.tick(helper.getLevel(), at);
        }
        check(helper, stand.waits(), "slid in, it waits");
        stand.pour(helper.getLevel(), at, DrinkLiquids.fluid(Liquid.BEER));
        CompoundTag tag = new CompoundTag();
        stand.tell(tag);
        CupStand seen = new CupStand(() -> ItemStack.EMPTY, cup -> {});
        long begun = 5_000;
        seen.told(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag), begun);
        check(helper, seen.shownDrink() == DrinkLiquids.fluid(Liquid.BEER) && seen.open(begun) == 0 && !seen.streams(begun) && seen.level(begun) == 0,
                "at first the tap is shut, and the mug empty");
        float level = 0;
        boolean streamed = false;
        for (double now = begun; now <= begun + CupStand.POUR + 2; now += 0.25) {
            check(helper, !seen.streams(now) || seen.open(now) > 0, "no stream from a shut tap: " + (now - begun));
            check(helper, seen.level(now) == 0 || seen.foot(now) == 1, "the drink rises once the stream is down: " + (now - begun));
            check(helper, seen.level(now) >= level && seen.tail(now) <= seen.foot(now), "it only rises: " + (now - begun));
            check(helper, seen.streams(now) || seen.level(now) == 0 || seen.level(now) == 1, "it stops when full: " + (now - begun));
            level = seen.level(now);
            streamed |= seen.streams(now);
        }
        double after = begun + CupStand.POUR;
        check(helper, seen.run(begun) == 0 && seen.run(begun + CupStand.POUR / 2.0) == 0.5F && seen.run(after) == 1
                && new CupStand(() -> ItemStack.EMPTY, cup -> {}).run(begun) == 1, "how far it has run, by which the espresso's lever rises");
        check(helper, streamed && seen.level(after) == 1 && seen.open(after) == 0 && !seen.streams(after) && seen.tail(after) == 1,
                "poured: full, the tap shut, the stream's end down");
        check(helper, Steaming.hot(DrinkLiquids.fluid(Liquid.COFFEE)) && !Steaming.hot(DrinkLiquids.fluid(Liquid.BEER)) && !Steaming.hot((net.minecraft.world.level.material.Fluid) null),
                "coffee steams, beer does not");
        helper.succeed();
    }

    /** Whoever has had a drink, or cheese, has its icons on the screen and no potion's swirls about the head. */
    private static void quiet(GameTestHelper helper) {
        ServerPlayer player = DrinkGameTests.serverPlayer(helper);
        for (Liquid liquid : Liquid.values()) {
            player.removeAllEffects();
            Drinks.drink(player, liquid);
            Drinks.snack(player, 100);
            check(helper, player.hasEffect(DrinkEffects.LINED_STOMACH), "cheese lines the stomach");
            for (MobEffectInstance effect : player.getActiveEffects()) {
                check(helper, !effect.isVisible() && effect.showIcon(), liquid + " gives " + effect);
            }
        }
        player.removeAllEffects();
        helper.succeed();
    }

    private static void filler(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, DrinkBottling.BOTTLER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        BottlerBlockEntity bottler = helper.getBlockEntity(at, BottlerBlockEntity.class);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.BEER), 1_000);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get(), 1));
        bottler.giveIn(new ItemStack(DrinkBottling.CROWN_CAP.get(), 1));
        check(helper, bottler.seenLook() == 0, "not turned, its filler is up");
        for (int i = 1; i < BottlerBlockEntity.TURNS; i++) {
            ((Crankable) bottler).turn(helper.getLevel());
            check(helper, bottler.seenLook() == i, "turned " + i + " times, it is down: " + bottler.seenLook());
        }
        ((Crankable) bottler).turn(helper.getLevel());
        check(helper, bottler.seenLook() == 0 && !bottler.getItem(BottlerBlockEntity.OUTPUT).isEmpty(), "the bottle full, it is up again");
        helper.succeed();
    }

    /** All of a bottle's turns within one tick, as a Motor with a big gear gives them: whoever looks on sees the filler come down all the same. */
    private static void geared(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, DrinkBottling.BOTTLER.get().defaultBlockState().setValue(DrinkMachineBlock.FACING, Direction.NORTH));
        BottlerBlockEntity bottler = helper.getBlockEntity(at, BottlerBlockEntity.class);
        Tanks.set(bottler.tanks().get(0).handler(), DrinkLiquids.fluid(Liquid.BEER), 2_000);
        bottler.giveIn(new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get(), 4));
        bottler.giveIn(new ItemStack(DrinkBottling.CROWN_CAP.get(), 4));
        BottlerBlockEntity seen = new BottlerBlockEntity(helper.absolutePos(at), helper.getBlockState(at));
        seen.setLevel(helper.getLevel());
        tell(helper, bottler, seen);
        check(helper, !seen.fillerDown(), "first seen, it is up");
        for (int i = 0; i < BottlerBlockEntity.TURNS; i++) {
            ((Crankable) bottler).turn(helper.getLevel());
        }
        check(helper, bottler.seenLook() == 0 && bottler.getItem(BottlerBlockEntity.OUTPUT).getCount() == 1, "a bottle filled within the tick");
        tell(helper, bottler, seen);
        check(helper, seen.fillerDown(), "it comes down on it");
        helper.runAfterDelay(10, () -> {
            tell(helper, bottler, seen);
            check(helper, !seen.fillerDown(), "and is up again, nothing filled since");
            helper.succeed();
        });
    }

    /** What a client is told of {@code machine}, read by {@code seen}, another of its kind. */
    private static void tell(GameTestHelper helper, DrinkMachineBlockEntity machine, DrinkMachineBlockEntity seen) {
        seen.handleUpdateTag(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(),
                machine.getUpdateTag(helper.getLevel().registryAccess())));
    }

    /** A tank drawn empty: its last liquid is still known to what draws it, until there is another. */
    private static void last(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, DrinkBottling.BOTTLER.get());
        BottlerBlockEntity machine = helper.getBlockEntity(at, BottlerBlockEntity.class);
        FluidStack wine = new FluidStack(DrinkLiquids.fluid(Liquid.RED_WINE), 250);
        FluidStack beer = new FluidStack(DrinkLiquids.fluid(Liquid.BEER), 250);
        check(helper, machine.lastSeen("one", FluidStack.EMPTY).isEmpty(), "nothing seen yet");
        check(helper, machine.lastSeen("one", wine).is(wine.getFluid()) && machine.lastSeen("one", FluidStack.EMPTY).is(wine.getFluid()), "the wine, gone, is what sinks");
        check(helper, machine.lastSeen("two", FluidStack.EMPTY).isEmpty(), "another view has its own");
        machine.lastSeen("one", beer);
        check(helper, machine.lastSeen("one", FluidStack.EMPTY).is(beer.getFluid()), "then the beer");
        helper.succeed();
    }

    /** The basket is square: a drop falls before one of its sides, clear of its slats and posts, over the tray. */
    private static void drips(GameTestHelper helper) {
        RandomSource random = RandomSource.create(1225);
        boolean[] sides = new boolean[4];
        for (int i = 0; i < 1_000; i++) {
            Vec3 at = DrinkParticles.before(random, 6.6, 5).scale(16);
            double off = Math.max(Math.abs(at.x), Math.abs(at.z));
            double by = Math.min(Math.abs(at.x), Math.abs(at.z));
            check(helper, Math.abs(off - 6.6) < 1.0E-6 && by <= 5, "clear of the basket: " + at);
            sides[Math.abs(at.x) > Math.abs(at.z) ? at.x > 0 ? 0 : 1 : at.z > 0 ? 2 : 3] = true;
        }
        check(helper, sides[0] && sides[1] && sides[2] && sides[3], "on all four sides");
        helper.succeed();
    }

    private static void airlock(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        float high = 0;
        int sits = 0;
        for (int i = 0; i < 400; i++) {
            float up = FermentationTankBlock.hop(at, 10_000 + i / 4.0);
            check(helper, up >= 0 && up <= 1, "between its seat and its stop: " + up);
            high = Math.max(high, up);
            sits += up == 0 ? 1 : 0;
        }
        check(helper, high > 0.9F && sits > 200, "it hops, and sits most of the time: " + high + ", " + sits + " of 400");
        helper.succeed();
    }

    private static void heads(GameTestHelper helper) {
        for (Liquid liquid : Liquid.values()) {
            boolean headed = liquid == Liquid.BEER || liquid == Liquid.COFFEE || liquid == Liquid.HOT_COCOA;
            check(helper, liquid.headed() == headed, liquid + ": a head on it: " + liquid.headed());
            check(helper, !headed || light(liquid.head()) > light(liquid.color()), liquid + ": its head is lighter than it is");
        }
        helper.succeed();
    }

    private static int light(int rgb) {
        return (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255);
    }

    /** Each particle of ours has its file and its pictures: one without them stops the game. And each part that is drawn moving, its model. */
    private static void there(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        int particles = 0;
        for (Identifier id : BuiltInRegistries.PARTICLE_TYPE.keySet()) {
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            particles++;
            String file = AssetTests.read("/assets/nookcask/particles/" + id.getPath() + ".json");
            JsonArray pictures = file == null ? new JsonArray() : JsonParser.parseString(file).getAsJsonObject().getAsJsonArray("textures");
            if (pictures.isEmpty()) {
                missing.add("particle " + id);
            }
            pictures.forEach(picture -> {
                String name = picture.getAsString();
                if (name.startsWith("nookcask:") && !AssetTests.exists("/assets/nookcask/textures/particle/" + name.substring(9) + ".png")) {
                    missing.add("particle picture " + name);
                }
            });
        }
        check(helper, particles == 3, "steam, vapour and drops: " + particles);
        for (String part : new String[] {"tap_key", "coffee_machine_lever", "coffee_machine_needle", "fermentation_tank_cap", "fermentation_tank_lever",
                "fermentation_tank_needle", "beer_tap_handle", "bottler_filler"}) {
            String file = AssetTests.read("/assets/nookcask/models/block/" + part + ".json");
            if (file == null) {
                missing.add("part " + part);
                continue;
            }
            JsonObject model = JsonParser.parseString(file).getAsJsonObject();
            model.getAsJsonObject("textures").entrySet().forEach(texture -> {
                String name = texture.getValue().getAsString();
                if (name.startsWith("nookcask:") && !AssetTests.exists("/assets/nookcask/textures/" + name.substring(9) + ".png")) {
                    missing.add("texture " + name + " of " + part);
                }
            });
        }
        check(helper, missing.isEmpty(), "missing: " + missing);
        helper.succeed();
    }

    private static void mouths(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, DrinkVessels.TEA_CUP.get().defaultBlockState().setValue(TablewareBlock.COUNT, 2));
        BlockPos abs = helper.absolutePos(at);
        double[][] spots = TablewareBlock.spots(helper.getBlockState(at));
        for (int place = 0; place < 2; place++) {
            Vec3 mouth = DrinkParticles.mouth(helper.getLevel(), abs, place);
            check(helper, mouth != null && Math.abs(mouth.x - abs.getX() - spots[place][0] / 16) < 1.0E-6 && Math.abs(mouth.z - abs.getZ() - spots[place][1] / 16) < 1.0E-6
                    && Math.abs(mouth.y - abs.getY() - DrinkVessels.TEA_CUP_SHAPE.rim() / 16) < 1.0E-6, "the cup at " + place + ": its rim: " + mouth);
        }
        check(helper, DrinkParticles.mouth(helper.getLevel(), abs, 2) == null && DrinkParticles.mouth(helper.getLevel(), abs.below(), 0) == null,
                "no third cup, and none in the stone");
        helper.succeed();
    }
}
