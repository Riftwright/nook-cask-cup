package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.survivalPlayer;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.Cheers.Clicks;
import dev.nookcask.drink.Cheers.Clicks.Does;
import dev.nookcask.drink.CheersPose;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkVessels;
import dev.nookworks.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Who clinks with whom, and when ({@link Cheers}; the user, 2026-12-25: 「乾杯できるようにならないかな」). */
final class CheersTests {
    private CheersTests() {}

    static void register() {
        test("cheers_two_with_a_drink_clink", CheersTests::two);
        test("cheers_a_glass_waits_until_the_other_is_ready", CheersTests::waits);
        test("cheers_a_glass_nobody_comes_to_is_taken_back", CheersTests::takenBack);
        test("cheers_takes_a_drink_and_somebody_who_has_one", CheersTests::refused);
        test("cheers_whoever_looks_on_with_a_drink_joins_in", CheersTests::joinsIn);
        test("cheers_with_every_vessel_and_bottled_drink", CheersTests::everyDrink);
        test("cheers_the_button_held_down_goes_on_to_drinking", CheersTests::clicks);
        test("cheers_is_told_as_it_was_said", CheersTests::told);
    }

    private static ItemStack beer() {
        return HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), DrinkLiquids.fluid(Liquid.BEER));
    }

    /** {@code who} stood there, {@code turned} so, with {@code held} in the main hand. */
    private static <T extends Avatar> T stand(GameTestHelper helper, T who, double x, double z, float turned, ItemStack held) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, z));
        who.snapTo(at.x, at.y, at.z, turned, 0);
        who.setYHeadRot(turned);
        who.setYBodyRot(turned);
        who.setOnGround(true);
        who.setItemInHand(InteractionHand.MAIN_HAND, held);
        return who;
    }

    private static Mannequin mannequin(GameTestHelper helper) {
        Mannequin mannequin = EntityTypes.MANNEQUIN.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        mannequin.setNoGravity(true);
        helper.getLevel().addFreshEntity(mannequin);
        DrinkGameTests.afterTest(helper, mannequin::discard);
        return mannequin;
    }

    private static void floor(GameTestHelper helper) {
        for (int i = 0; i < 49; i++) {
            helper.setBlock(i % 7, 1, i / 7, Blocks.STONE);
        }
    }

    /** The last line {@code said}, by its key; empty for one taken away. */
    private static String last(List<Component> said) {
        return !said.isEmpty() && said.getLast().getContents() instanceof TranslatableContents line ? line.getKey().replace("message.nookcask.cheers.", "") : "";
    }

    private static void two(GameTestHelper helper) {
        floor(helper);
        List<Component> said = new ArrayList<>();
        ServerPlayer one = stand(helper, survivalPlayer(helper, said), 3.5, 2.5, 0, beer());
        ServerPlayer other = stand(helper, survivalPlayer(helper, said), 3.5, 4.5, 180, beer());
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, Cheers.clinks(one) && Cheers.clinks(other) && Cheers.offers(one) == null, "the two of them clink at once");
        check(helper, said.isEmpty(), "with not a word: " + said);
        check(helper, HandDrinks.in(one.getMainHandItem()) != null && HandDrinks.in(other.getMainHandItem()) != null, "and nothing is drunk by it");
        Mannequin mannequin = stand(helper, mannequin(helper), 5.5, 2.5, 90, beer());
        helper.runAfterDelay(CheersPose.LASTS + 1, () -> {
            check(helper, !Cheers.clinks(one), "it is over");
            stand(helper, other, 3.5, 6.5, 0, ItemStack.EMPTY);
            one.setYHeadRot(-90);
            one.setItemInHand(InteractionHand.OFF_HAND, one.getMainHandItem());
            one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE));
            Cheers.raise(one, mannequin, InteractionHand.OFF_HAND);
            check(helper, Cheers.clinks(one) && Cheers.clinks(mannequin) && !Cheers.clinks(other), "with a mannequin too, from the other hand");
            helper.succeed();
        });
    }

    /** {@code player} clinks with a mannequin. */
    static void clinked(GameTestHelper helper, ServerPlayer player) {
        floor(helper);
        stand(helper, player, 3.5, 2.5, 0, beer());
        Cheers.raise(player, stand(helper, mannequin(helper), 3.5, 4.5, 180, beer()), InteractionHand.MAIN_HAND);
        check(helper, Cheers.clinks(player), "the glasses are clinked");
    }

    private static void waits(GameTestHelper helper) {
        floor(helper);
        List<Component> said = new ArrayList<>(), heard = new ArrayList<>();
        ServerPlayer one = stand(helper, survivalPlayer(helper, said), 3.5, 0.5, 0, beer());
        ServerPlayer other = stand(helper, survivalPlayer(helper, heard), 3.5, 2.5, 0, beer());
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, Cheers.offers(one) == other && !Cheers.clinks(one), "one who looks away does not clink");
        check(helper, last(said).equals("away") && last(heard).equals("offered"), "both are told: " + said + ", " + heard);
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, heard.size() == 1, "the other only once: " + heard);

        other.setYHeadRot(180);
        other.startUsingItem(InteractionHand.MAIN_HAND);
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, Cheers.offers(one) == other && last(said).equals("busy"), "nor one who is drinking: " + said);
        other.stopUsingItem();

        stand(helper, other, 3.5, 4.5, 180, beer());
        Cheers.tick(one);
        check(helper, Cheers.offers(one) == other && !Cheers.clinks(one), "nor one too far off");
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, last(said).equals("closer") || Cheers.offers(one) == null, "who is to be come closer to: " + said);

        stand(helper, other, 3.5, 2.5, 0, beer());
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        Cheers.tick(one);
        check(helper, Cheers.offers(one) == other && !Cheers.clinks(one), "it is still held out");
        other.setYHeadRot(150);
        Cheers.tick(one);
        check(helper, Cheers.clinks(one) && Cheers.clinks(other) && Cheers.offers(one) == null, "and rings as they turn round");
        check(helper, said.getLast().getString().isEmpty() && heard.getLast().getString().isEmpty(), "and nothing more is said of waiting: " + said + ", " + heard);
        helper.succeed();
    }

    private static void takenBack(GameTestHelper helper) {
        floor(helper);
        ServerPlayer one = stand(helper, survivalPlayer(helper, new ArrayList<>()), 3.5, 2.5, 0, beer());
        ServerPlayer other = stand(helper, survivalPlayer(helper, new ArrayList<>()), 3.5, 4.5, 0, beer());
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        for (int tick = 1; tick < Cheers.OFFER; tick++) {
            Cheers.tick(one);
            check(helper, Cheers.offers(one) == other, "it is held out for a while: " + tick);
        }
        Cheers.tick(one);
        check(helper, Cheers.offers(one) == null && !Cheers.clinks(one), "and then no longer");

        List<Runnable> ends = List.of(() -> one.setYHeadRot(120), () -> one.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY),
                () -> other.setItemInHand(InteractionHand.MAIN_HAND, HandDrinks.emptied(other.getMainHandItem())), () -> one.startUsingItem(InteractionHand.MAIN_HAND),
                () -> stand(helper, other, 3.5, 40, 0, beer()));
        for (int i = 0; i < ends.size(); i++) {
            stand(helper, one, 3.5, 2.5, 0, beer());
            stand(helper, other, 3.5, 4.5, 0, beer());
            one.stopUsingItem();
            Cheers.raise(one, other, InteractionHand.MAIN_HAND);
            check(helper, Cheers.offers(one) == other, "held out again: " + i);
            ends.get(i).run();
            Cheers.tick(one);
            check(helper, Cheers.offers(one) == null && !Cheers.clinks(one), "turned away, put away, drunk up, drunk from or left alone, it is taken back: " + i);
        }
        helper.succeed();
    }

    private static void refused(GameTestHelper helper) {
        floor(helper);
        ServerPlayer one = stand(helper, survivalPlayer(helper, new ArrayList<>()), 3.5, 2.5, 0, beer());
        ServerPlayer other = stand(helper, survivalPlayer(helper, new ArrayList<>()), 3.5, 4.5, 180, beer());
        List<Runnable> wrong = List.of(() -> one.setItemInHand(InteractionHand.MAIN_HAND, HandDrinks.emptied(beer())),
                () -> one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE)),
                () -> other.setItemInHand(InteractionHand.MAIN_HAND, HandDrinks.emptied(beer())), () -> other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY),
                () -> stand(helper, other, 3.5, 40, 180, beer()), () -> one.setPose(Pose.SLEEPING));
        for (int i = 0; i < wrong.size(); i++) {
            stand(helper, one, 3.5, 2.5, 0, beer());
            stand(helper, other, 3.5, 4.5, 180, beer());
            one.setPose(Pose.STANDING);
            wrong.get(i).run();
            Cheers.raise(one, other, InteractionHand.MAIN_HAND);
            check(helper, !Cheers.clinks(one) && !Cheers.clinks(other) && Cheers.offers(one) == null, "nothing to clink with, or nobody there: " + i);
        }
        one.setPose(Pose.STANDING);
        Cheers.raise(one, one, InteractionHand.MAIN_HAND);
        Cheers.raise(one, null, InteractionHand.MAIN_HAND);
        check(helper, !Cheers.clinks(one) && Cheers.offers(one) == null, "nor with oneself");
        helper.succeed();
    }

    private static void joinsIn(GameTestHelper helper) {
        floor(helper);
        ServerPlayer one = stand(helper, survivalPlayer(helper, new ArrayList<>()), 2.5, 3.5, -90, beer());
        ServerPlayer other = stand(helper, survivalPlayer(helper, new ArrayList<>()), 4.5, 3.5, 90, beer());
        Avatar looksOn = stand(helper, mannequin(helper), 3.5, 4.6, 180, beer());
        Avatar away = stand(helper, mannequin(helper), 3.5, 2.4, 180, beer());
        Avatar dry = stand(helper, mannequin(helper), 4.3, 4.5, 135, HandDrinks.emptied(beer()));
        Avatar far = stand(helper, mannequin(helper), 0.5, 5.9, -130, beer());
        Cheers.raise(one, other, InteractionHand.MAIN_HAND);
        check(helper, Cheers.clinks(one) && Cheers.clinks(other) && Cheers.clinks(looksOn), "one who looks on with a drink joins in");
        check(helper, !Cheers.clinks(away) && !Cheers.clinks(dry) && !Cheers.clinks(far), "one who looks away, has nothing to drink or is far off does not");
        helper.runAfterDelay(CheersPose.LASTS + 1, () -> {
            stand(helper, away, 3.5, 2.4, 0, beer());
            stand(helper, looksOn, 3.5, 5.4, 180, beer());
            for (int x = 2; x < 5; x++) {
                for (int y = 2; y < 5; y++) {
                    helper.setBlock(x, y, 4, Blocks.GLASS);
                }
            }
            Cheers.raise(one, other, InteractionHand.MAIN_HAND);
            check(helper, Cheers.clinks(one) && Cheers.clinks(away), "the one who has turned round is in it now");
            check(helper, !Cheers.clinks(looksOn), "nobody clinks through a pane");
            helper.succeed();
        });
    }

    private static void everyDrink(GameTestHelper helper) {
        List<ItemStack> all = new ArrayList<>();
        DrinkVessels.all().forEach(vessel -> all.add(HandDrinks.filled(new ItemStack(vessel.get()), DrinkLiquids.fluid(Liquid.RED_WINE))));
        all.add(HandDrinks.filled(new ItemStack(ModBlocks.WINE_GLASS.get()), DrinkLiquids.fluid(Liquid.RED_WINE)));
        all.add(HandDrinks.filled(new ItemStack(ModBlocks.MUG.get()), DrinkLiquids.fluid(Liquid.RED_WINE)));
        for (var bottle : List.of(DrinkBottling.BOTTLED_BEER, DrinkBottling.BOTTLED_RED_WINE, DrinkBottling.BOTTLED_WHISKY)) {
            all.add(new ItemStack(bottle.get()));
        }
        Set<Boolean> rings = new HashSet<>();
        Set<Float> pitches = new HashSet<>();
        for (ItemStack stack : all) {
            check(helper, Cheers.drink(stack) != null && Cheers.vessel(stack, 0.5F) != null, stack + " is a drink to clink with");
            check(helper, Cheers.pitch(stack) >= 0.7F && Cheers.pitch(stack) <= 1.6F, stack + " rings at " + Cheers.pitch(stack));
            rings.add(Cheers.rings(stack));
            pitches.add(Cheers.pitch(stack));
            if (stack.getItem() instanceof BlockItem) {
                check(helper, Cheers.drink(HandDrinks.emptied(stack)) == null, stack + ", empty, is not");
            }
        }
        check(helper, rings.size() == 2 && pitches.size() > 5, "glass and china, each in its own voice: " + pitches);
        check(helper, Cheers.drink(new ItemStack(Blocks.STONE)) == null && Cheers.drink(ItemStack.EMPTY) == null, "a stone is no drink");
        helper.succeed();
    }

    /** The clicks of one client, tick by tick. */
    private static void clicks(GameTestHelper helper) {
        Clicks held = new Clicks(); // the button down from tick 0, a click every four
        check(helper, held.click(0, 7) == Does.RAISE, "the first click holds the glass out");
        held.met(1, Set.of(3, 7));
        for (int now = 4; now < 1 + CheersPose.STAY; now += 4) {
            check(helper, held.click(now, 7) == Does.WAIT, "held on, nothing is drunk before the glasses part: " + now);
        }
        check(helper, held.held(CheersPose.STAY) && !held.held(30), "the button is down as they part, and not once it clicks no more");
        check(helper, held.click(12, 7) == Does.DRINK && held.click(16, 7) == Does.DRINK, "and then it is");

        // the button down still, but the hand changed: what it holds now is not used (a review, 2026-12-26)
        ItemStack beer = HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), DrinkLiquids.fluid(Liquid.BEER));
        check(helper, held.goesOn(16, beer) && !held.goesOn(30, beer), "a beer in the hand is drunk on, while the button is held");
        for (ItemStack other : List.of(ItemStack.EMPTY, new ItemStack(Items.BREAD), new ItemStack(Items.ENDER_PEARL), HandDrinks.emptied(beer))) {
            check(helper, !held.goesOn(16, other), "nothing else is used by it: " + other);
        }

        Clicks twice = new Clicks();
        twice.click(0, 7);
        twice.met(1, Set.of(3, 7));
        check(helper, twice.click(10, 7) == Does.WAIT, "a second click in the middle of it does nothing");
        check(helper, twice.click(40, 7) == Does.DRINK, "one soon after drinks");
        check(helper, twice.click(60, 8) == Does.RAISE, "but holds the glass out to somebody else");
        check(helper, twice.click(400, 7) == Does.RAISE, "and later to the same one again");

        Clicks alone = new Clicks(); // held out to one who does not come
        alone.click(0, 7);
        for (int now = 4; now < Cheers.PATIENCE; now += 4) {
            check(helper, alone.click(now, 7) == Does.WAIT, "it waits with the glass held out: " + now);
        }
        check(helper, alone.click(Cheers.PATIENCE, 7) == Does.DRINK, "the button still down, one drinks alone after a while");
        check(helper, alone.click(200, 7) == Does.RAISE, "a new click holds it out again");
        alone.takenBack();
        check(helper, alone.click(204, 7) == Does.DRINK, "refused, one drinks at once");

        Clicks asked = new Clicks(); // another's click
        asked.met(0, Set.of(3, 7));
        check(helper, asked.click(30, 3) == Does.DRINK, "whoever was clinked with drinks at the first click too");
        helper.succeed();
    }

    private static void told(GameTestHelper helper) {
        var raise = new Cheers.Raise(70_000, InteractionHand.OFF_HAND);
        var held = new Cheers.Held(5, InteractionHand.MAIN_HAND, -1);
        var met = new Cheers.Met(List.of(new Cheers.Met.Part(5, InteractionHand.MAIN_HAND, true), new Cheers.Met.Part(9, InteractionHand.OFF_HAND, false)));
        var buffer = Unpooled.buffer();
        Cheers.Raise.STREAM_CODEC.encode(buffer, raise);
        Cheers.Held.STREAM_CODEC.encode(buffer, held);
        Cheers.Met.STREAM_CODEC.encode(buffer, met);
        check(helper, Cheers.Raise.STREAM_CODEC.decode(buffer).equals(raise) && Cheers.Held.STREAM_CODEC.decode(buffer).equals(held)
                && Cheers.Met.STREAM_CODEC.decode(buffer).equals(met) && !buffer.isReadable(), "what is said over the line is heard as it was said");
        check(helper, met.all().equals(Set.of(5, 9)), "of all of them: " + met.all());
        buffer.release();
        helper.succeed();
    }
}
